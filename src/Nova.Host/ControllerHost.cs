using System.Net;
using System.Net.WebSockets;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text.Json;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Hosting.Server;
using Microsoft.AspNetCore.Hosting.Server.Features;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;
using Nova.Core;

namespace Nova.Host;

public sealed class ControllerHost : IAsyncDisposable
{
    private readonly InputEngine engine;
    private readonly Func<string, Task<bool>> approve;
    private readonly Action<string> status;
    private readonly X509Certificate2 certificate;
    private readonly SemaphoreSlim handshakes = new(4, 4);
    private readonly SemaphoreSlim sends = new(1, 1);
    private readonly object sessionGate = new();
    private WebApplication? app;
    private CancellationTokenSource? sessionStop;
    private WebSocket? activeSocket;
    private string activeId = "";
    private int active;
    private int authorizationGeneration;
    private volatile bool connected;
    private volatile bool reconnectAllowed = true;
    private volatile bool gamepadCapable;
    private string? sessionClientId;
    private string? outputClientId;
    private readonly TrustedDevices trusted;
    private LanDiscovery? discovery;
    public PairingGate Pairing { get; } = new();
    public string Fingerprint { get; }
    public string Address { get; private set; } = "";
    public bool Connected => connected;
    public bool InputArmed => engine.Armed;
    public bool Busy => Volatile.Read(ref active) != 0;
    public bool ReconnectAllowed => reconnectAllowed;
    public bool GamepadCapable => gamepadCapable && engine.GamepadAvailable && Connected;
    public string Output => engine.Output == OutputMode.Gamepad ? "gamepad" : "keyboardMouse";
    public int RememberedPhones => trusted.List().Count;
    public int? DiscoveryPort => discovery?.Port;

    public ControllerHost(InputEngine engine, Func<string, Task<bool>> approve, Action<string> status,
        X509Certificate2? identity = null, TrustedDevices? trustedDevices = null)
    {
        this.engine = engine; this.approve = approve; this.status = status;
        certificate = identity ?? CreateCertificate();
        trusted = trustedDevices ?? new TrustedDevices();
        Fingerprint = certificate.GetCertHashString(HashAlgorithmName.SHA256);
    }

    public static X509Certificate2 CreateCertificate()
    {
        using var rsa = RSA.Create(2048);
        var request = new CertificateRequest("CN=NOVA Local Controller", rsa, HashAlgorithmName.SHA256, RSASignaturePadding.Pkcs1);
        var san = new SubjectAlternativeNameBuilder(); san.AddDnsName("localhost"); san.AddIpAddress(IPAddress.Loopback);
        request.CertificateExtensions.Add(san.Build());
        request.CertificateExtensions.Add(new X509BasicConstraintsExtension(false, false, 0, true));
        request.CertificateExtensions.Add(new X509KeyUsageExtension(X509KeyUsageFlags.DigitalSignature | X509KeyUsageFlags.KeyEncipherment, true));
        var usages = new OidCollection { new Oid("1.3.6.1.5.5.7.3.1") };
        request.CertificateExtensions.Add(new X509EnhancedKeyUsageExtension(usages, false));
        using var generated = request.CreateSelfSigned(DateTimeOffset.UtcNow.AddMinutes(-5), DateTimeOffset.UtcNow.AddYears(2));
        // Schannel on Windows requires an OS-backed key handle. DefaultKeySet is
        // temporary (not PersistKeySet); disposal removes the imported container.
        var pfx = generated.Export(X509ContentType.Pfx);
        try { return X509CertificateLoader.LoadPkcs12(pfx, null, X509KeyStorageFlags.DefaultKeySet | X509KeyStorageFlags.Exportable); }
        finally { CryptographicOperations.ZeroMemory(pfx); }
    }

    public async Task StartAsync(int port = 47777, bool loopback = false, int discoveryPort = 47778)
    {
        var builder = WebApplication.CreateSlimBuilder(new WebApplicationOptions { Args = [] });
        builder.Logging.ClearProviders();
        if (Environment.GetEnvironmentVariable("NOVA_DIAGNOSTICS") == "1") builder.Logging.AddConsole().SetMinimumLevel(LogLevel.Debug);
        builder.WebHost.ConfigureKestrel(o =>
        {
            o.Limits.MaxRequestBodySize = 4096;
            o.Limits.MaxConcurrentConnections = 16;
            o.Limits.RequestHeadersTimeout = TimeSpan.FromSeconds(5);
            o.Listen(loopback ? IPAddress.Loopback : IPAddress.Any, port, listen => listen.UseHttps(https =>
            {
                https.ServerCertificate = certificate;
                https.SslProtocols = System.Security.Authentication.SslProtocols.Tls12 | System.Security.Authentication.SslProtocols.Tls13;
            }));
        });
        app = builder.Build();
        app.UseWebSockets(new WebSocketOptions { KeepAliveInterval = TimeSpan.FromSeconds(2) });
        app.Map("/controller", Handle);
        await app.StartAsync();
        Address = app.Services.GetRequiredService<IServer>().Features.Get<IServerAddressesFeature>()!.Addresses.Single();
        if (!loopback)
        {
            try { discovery = new LanDiscovery(Fingerprint, new Uri(Address).Port, discoveryPort); }
            catch (System.Net.Sockets.SocketException) { status("LAN discovery unavailable. Saved PC address and QR still work."); }
        }
        status("Listening. Generate a pairing code to connect your phone.");
    }

    public void Arm(bool value)
    {
        lock (sessionGate) { engine.Arm(value && Connected); }
    }
    public void SelectOutput(OutputMode mode)
    {
        lock (sessionGate)
        {
            if (mode == OutputMode.Gamepad && (!Connected || !gamepadCapable)) throw new InvalidOperationException("Phone/provider does not support native gamepad output");
            engine.SelectOutput(mode);
            outputClientId = sessionClientId;
        }
    }
    public void EmergencyStop()
    {
        lock (sessionGate)
        {
            authorizationGeneration++;
            reconnectAllowed = false;
            Pairing.Close();
            sessionStop?.Cancel();
            engine.Arm(false);
        }
        status("Emergency stop. Session revoked; all inputs released.");
    }
    public void AllowReconnect() { lock (sessionGate) reconnectAllowed = true; }
    public void ForgetPhones()
    {
        lock (sessionGate) { trusted.ForgetAll(); EmergencyStop(); }
        status("Remembered phones forgotten. Scan a new QR to pair again.");
    }

    public async Task PushProfileAsync(Profile profile)
    {
        WebSocket socket; CancellationToken token; string id;
        var json = ProfileJson.Encode(profile);
        if (System.Text.Encoding.UTF8.GetByteCount(json) > 262144) throw new FormatException("Profile too large");
        lock (sessionGate)
        {
            if (!Connected || activeSocket is null || sessionStop is null) throw new InvalidOperationException("Connect and approve a phone first");
            engine.Arm(false); socket = activeSocket; token = sessionStop.Token; id = activeId;
        }
        await Send(socket, new { v = 1, type = "profile", session = id, profile = JsonSerializer.Deserialize<JsonElement>(json) }, token);
    }

    private async Task Handle(HttpContext context)
    {
        if (!context.WebSockets.IsWebSocketRequest) { context.Response.StatusCode = 400; return; }
        if (!await handshakes.WaitAsync(0)) { context.Response.StatusCode = 429; return; }
        var ownsSession = false;
        WebSocket? socket = null;
        CancellationTokenSource? stop = null;
        try
        {
            socket = await context.WebSockets.AcceptWebSocketAsync();
            using var helloTimeout = CancellationTokenSource.CreateLinkedTokenSource(context.RequestAborted);
            helloTimeout.CancelAfter(TimeSpan.FromSeconds(5));
            var helloBytes = await Receive(socket, helloTimeout.Token);
            using var hello = JsonDocument.Parse(helloBytes, new JsonDocumentOptions { MaxDepth = 4 });
            var h = hello.RootElement;
            var helloNames = new HashSet<string>(); foreach (var p in h.EnumerateObject()) if (!helloNames.Add(p.Name)) throw new FormatException("Duplicate pairing field");
            var kind = h.GetProperty("type").GetString();
            if (h.GetProperty("v").GetInt32() != 1 || kind is not ("pair" or "resume")) throw new FormatException("Pair first");
            var name = h.GetProperty("name").GetString();
            var supportsGamepad = h.TryGetProperty("gamepadV1", out var padVersion) && padVersion.GetBoolean();
            if (!TrustedDevices.ValidName(name)) throw new FormatException("Device name");
            if (Interlocked.CompareExchange(ref active, 1, 0) != 0) throw new FormatException("Companion already in use");
            ownsSession = true;
            int generation; lock (sessionGate) generation = authorizationGeneration;
            TrustGrant? grant = null;
            string? clientId = h.TryGetProperty("clientId", out var client) ? client.GetString() : null;
            if (kind == "resume")
            {
                var accepted = trusted.Validate(h.GetProperty("credentialId").GetString(), h.GetProperty("token").GetString(), clientId);
                if (!accepted || !reconnectAllowed)
                {
                    await Send(socket, new { v = 1, type = "reconnect-denied", reason = accepted ? "paused" : "pair-again" }, helloTimeout.Token);
                    // Flush a real close handshake. Aborting immediately after
                    // SendAsync can reset TCP before the denial reaches a phone.
                    helloTimeout.CancelAfter(TimeSpan.FromSeconds(1));
                    await socket.CloseAsync(WebSocketCloseStatus.PolicyViolation, "Reconnect denied", helloTimeout.Token);
                    return;
                }
            }
            else
            {
                if (!Pairing.Consume(h.GetProperty("code").GetString(), DateTimeOffset.UtcNow)) throw new FormatException("Pairing code invalid or expired");
                if (!await approve(name!).WaitAsync(TimeSpan.FromSeconds(30), context.RequestAborted)) throw new FormatException("Pairing declined");
            }
            stop = CancellationTokenSource.CreateLinkedTokenSource(context.RequestAborted);
            var id = Guid.NewGuid().ToString("N");
            lock (sessionGate)
            {
                if (generation != authorizationGeneration) throw new FormatException("Authorization revoked");
                if (kind == "resume" && !reconnectAllowed) throw new FormatException("Reconnect paused");
                if (kind == "pair" && h.TryGetProperty("remember", out var remember) && remember.GetBoolean()) grant = trusted.Grant(clientId!, name!);
                // A mode is a PC choice, not an input-arming grant. Keep it only
                // for the same authenticated phone resuming this receiver.
                // Retain a selected but unavailable pad as paused, never silently
                // replace it with keyboard/mouse or automatically re-enable input.
                if (kind == "resume" && supportsGamepad && clientId != null && clientId == outputClientId) engine.Arm(false);
                else { engine.SelectOutput(OutputMode.KeyboardMouse); outputClientId = null; }
                sessionClientId = clientId; gamepadCapable = supportsGamepad;
                sessionStop = stop; activeId = id; connected = true;
            }
            await Send(socket, new { v = 1, type = "welcome", session = id, pcName = Environment.MachineName, credentialId = grant?.Id, token = grant?.Token, gamepadV1 = GamepadCapable, output = Output }, stop.Token);
            lock (sessionGate)
            {
                if (stop.IsCancellationRequested) throw new OperationCanceledException();
                activeSocket = socket; connected = true;
            }
            status($"Connected: {name}. Diagnostic mode; arm on PC to enable real input.");
            long lastSeq = 0; long lastReport = 0;
            var window = Environment.TickCount64; var received = 0;
            var inputBuffer = new byte[Protocol.MaxBytes + 1];
            using var deadline = CancellationTokenSource.CreateLinkedTokenSource(stop.Token);
            while (!stop.IsCancellationRequested)
            {
                deadline.CancelAfter(TimeSpan.FromSeconds(5));
                var length = await ReceiveFrame(socket, inputBuffer, deadline.Token);
                var message = Protocol.Parse(inputBuffer.AsMemory(0, length));
                if (message.Session != id || message.Seq <= lastSeq) throw new FormatException("Stale session or sequence");
                lastSeq = message.Seq;
                var now = Environment.TickCount64;
                if (now - window >= 1000) { window = now; received = 0; }
                if (++received > 1000) throw new FormatException("Input rate exceeded");
                lock (sessionGate)
                {
                    if (stop.IsCancellationRequested) break;
                    switch (message.Type)
                    {
                        case "press": engine.Press(message.Control, message.Action); break;
                        case "release": engine.Release(message.Control); break;
                        case "reset": engine.ReleaseAll(); break;
                        case "move": engine.Move(message.Dx, message.Dy); break;
                        case "scroll": engine.Scroll(message.Amount); break;
                        case "gamepad":
                            if (!GamepadCapable) throw new FormatException("Gamepad not negotiated");
                            engine.Gamepad(message.Pad!.Value); break;
                    }
                }
                if (message.Type == "heartbeat") await Send(socket, new { v = 1, type = "pong", seq = message.Seq, armed = engine.Armed, output = Output, gamepadV1 = GamepadCapable }, stop.Token);
                else if (now - lastReport >= 50) { lastReport = now; status($"{(engine.Armed ? "LIVE" : "TEST")} · {message.Type} {message.Control} {message.Action} ({message.Dx}, {message.Dy}) · held {engine.HeldCount}"); }
            }
        }
        catch (Exception e) when (e is WebSocketException or OperationCanceledException or FormatException or JsonException or KeyNotFoundException or InvalidOperationException or TimeoutException or System.ComponentModel.Win32Exception or AggregateException or IOException or CryptographicException)
        { status($"Session ended: {e.GetType().Name}. Remembered phones can reconnect; new phones scan the QR."); }
        finally
        {
            if (ownsSession)
            {
                lock (sessionGate)
                {
                    connected = false; gamepadCapable = false; sessionClientId = null; sessionStop = null; activeSocket = null; activeId = "";
                    try { engine.Arm(false); } catch (Exception e) { status($"RELEASE FAILED: {e.Message}. Retry emergency stop."); }
                }
                Interlocked.Exchange(ref active, 0);
            }
            stop?.Dispose(); socket?.Abort(); socket?.Dispose(); handshakes.Release();
        }
    }

    public static async Task<byte[]> Receive(WebSocket socket, CancellationToken token)
    {
        var buffer = new byte[Protocol.MaxBytes + 1];
        var used = await ReceiveFrame(socket, buffer, token);
        return buffer[..used];
    }
    private static async ValueTask<int> ReceiveFrame(WebSocket socket, byte[] buffer, CancellationToken token)
    {
        var used = 0;
        while (true)
        {
            var result = await socket.ReceiveAsync(buffer.AsMemory(used), token);
            if (result.MessageType != WebSocketMessageType.Text) throw new FormatException("Text required");
            used += result.Count;
            if (used > Protocol.MaxBytes) throw new FormatException("Message too large");
            if (result.EndOfMessage) return used;
        }
    }
    private async Task Send(WebSocket socket, object value, CancellationToken token)
    {
        await sends.WaitAsync(token);
        try { await socket.SendAsync(JsonSerializer.SerializeToUtf8Bytes(value), WebSocketMessageType.Text, true, token); }
        finally { sends.Release(); }
    }

    public async ValueTask DisposeAsync()
    {
        try { EmergencyStop(); }
        finally
        {
            if (app != null) { await app.StopAsync(); await app.DisposeAsync(); }
            discovery?.Dispose(); certificate.Dispose(); handshakes.Dispose();
        }
    }
}
