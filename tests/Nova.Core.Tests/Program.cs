using Nova.Core;
using Nova.Host;
using Nova.Storage;
using System.Net.WebSockets;
using System.Security.Cryptography;
using System.Text.Json;

var failures = 0;
if (args.Contains("--write-fixture")) File.WriteAllText("contracts/profile-v1.sample.json", ProfileJson.Encode(Profile.Default));
var passed = 0;
void Test(string name, Action run)
{
    try { run(); passed++; Console.WriteLine($"PASS {name}"); }
    catch (Exception e) { failures++; Console.WriteLine($"FAIL {name}: {e.Message}"); }
}
void Equal<T>(T expected, T actual)
{
    if (!EqualityComparer<T>.Default.Equals(expected, actual)) throw new Exception($"Expected {expected}, got {actual}");
}
Test("disarmed presses produce no OS input", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Press("a", "key:87"); Equal(0, b.Events.Count);
});
Test("press and release reach backend", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Release("a");
    Equal("key:87:True,key:87:False", string.Join(',', b.Events));
});
Test("duplicate press is idempotent", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("a", "key:87"); Equal(1, b.Events.Count);
});
Test("two controls can own one action", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("b", "key:87"); e.Release("a");
    Equal(1, b.Events.Count); e.Release("b"); Equal(2, b.Events.Count);
});
Test("remapping held control releases previous action", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("a", "key:83");
    Equal("key:87:True,key:87:False,key:83:True", string.Join(',', b.Events));
});
Test("emergency stop releases everything and disarms", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("b", "mouse:left"); e.Arm(false);
    Equal(4, b.Events.Count); Equal(0, e.HeldCount); Equal(false, e.Armed); e.Press("a", "key:87"); Equal(4, b.Events.Count);
});
Test("unknown release is harmless", () =>
{
    var e = new InputEngine(new Recording()); e.Release("missing"); Equal(0, e.HeldCount);
});
Test("mouse is suppressed while disarmed", () =>
{
    var b = new Recording(); var e = new InputEngine(b); e.Move(4, 5); e.Scroll(120); Equal(0, b.Events.Count);
});
foreach (var json in new[] {
    "{}", "[]", "null", "{not-json}",
    "{\"v\":2,\"seq\":1,\"type\":\"reset\",\"session\":\"a\"}",
    "{\"v\":1,\"seq\":0,\"type\":\"reset\",\"session\":\"a\"}",
    "{\"v\":1,\"seq\":1,\"type\":\"execute\",\"session\":\"a\"}",
    "{\"v\":1,\"v\":1,\"seq\":1,\"type\":\"reset\",\"session\":\"a\"}",
    "{\"v\":1,\"seq\":1,\"type\":\"press\",\"session\":\"a\",\"control\":\"c\",\"action\":\"key:999\"}",
    "{\"v\":1,\"seq\":1,\"type\":\"move\",\"session\":\"a\",\"dx\":2001}",
    "{\"v\":1,\"seq\":1,\"type\":\"press\",\"session\":\"a\",\"control\":\"\",\"action\":\"key:87\"}",
    "{\"v\":1,\"seq\":1,\"type\":\"reset\",\"session\":\"\"}", new string('a',4097)
}) Test($"reject malformed packet {json[..Math.Min(json.Length, 55)]}", () =>
{
    try { Protocol.Parse(json); throw new Exception("Packet accepted"); } catch (FormatException) { }
    try { Protocol.Parse(System.Text.Encoding.UTF8.GetBytes(json).AsMemory()); throw new Exception("Memory packet accepted"); } catch (FormatException) { }
});
Test("memory decode owns message strings after receive buffer reuse", () =>
{
    var bytes=System.Text.Encoding.UTF8.GetBytes("{\"v\":1,\"seq\":1,\"type\":\"press\",\"session\":\"a\",\"control\":\"first\",\"action\":\"key:87\"}");
    var message=Protocol.Parse(bytes.AsMemory());Array.Fill(bytes,(byte)' ');
    Equal("first",message.Control);Equal("key:87",message.Action);
});
Test("valid movement decodes", () => Equal(-25, Protocol.Parse("{\"v\":1,\"seq\":1,\"type\":\"move\",\"session\":\"a\",\"dx\":-25}").Dx));
Test("pairing code expires and is single-use", () =>
{
    var g = new PairingGate(); var now = DateTimeOffset.UtcNow; var c = g.Open(now);
    Equal(false, g.Consume(c, now.AddMinutes(2))); c = g.Open(now);
    Equal(true, g.Consume(c, now)); Equal(false, g.Consume(c, now));
});
Test("five wrong codes invalidate invitation", () =>
{
    var g = new PairingGate(); var now = DateTimeOffset.UtcNow; var c = g.Open(now);
    for (var i = 0; i < 5; i++) Equal(false, g.Consume("00000000", now));
    Equal(false, g.Consume(c, now));
});
Test("all releases attempted even when one backend release fails", () =>
{
    var b = new FailingRelease(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("b", "key:83");
    try { e.Arm(false); throw new Exception("Expected failure"); } catch (AggregateException) { }
    Equal(false, e.Armed); Equal(1, e.HeldCount); b.Fail = false; e.ReleaseAll(); Equal(0, e.HeldCount);
});
Test("profile contract round-trips", () =>
{
    var p = ProfileJson.Decode(ProfileJson.Encode(Profile.Default)); Equal("key:87", p.Layers[0].Controls[0].Action); Equal(2, p.Layers.Count);
});
Test("DualSense preset preserves circular and stick metadata", () =>
{
    var p = ProfileJson.Decode(File.ReadAllText("contracts/dualsense-desktop.nova.json"));
    Equal(22, p.Layers[0].Controls.Count);
    Equal("moveStick", p.Layers[0].Controls.Single(c => c.Id == "left-stick").Kind);
    Equal("circle", p.Layers[0].Controls.Single(c => c.Id == "cross").Shape);
    var copy = ProfileJson.Decode(ProfileJson.Encode(p));
    Equal("lookStick", copy.Layers[0].Controls.Single(c => c.Id == "right-stick").Kind);
    try { (p with { Layers = [new Layer("a", "A", [new Nova.Core.Control("x", "X", "key:32", 0, 0, Shape: "invalid")])] }).Validate(); throw new Exception("Invalid shape accepted"); } catch (FormatException) { }
});
Test("pairing invitation closes after consume and expiry", () =>
{
    var gate = new PairingGate(); var now = DateTimeOffset.UtcNow; var invitation = gate.Open(now);
    Equal(true, gate.IsOpen(now)); Equal(false, gate.IsOpen(now.AddMinutes(2)));
    Equal(true, gate.Consume(invitation, now)); Equal(false, gate.IsOpen(now));
});
Test("shared sample matches desktop contract", () =>
{
    var p = ProfileJson.Decode(File.ReadAllText("contracts/profile-v1.sample.json")); Equal("default", p.Id); Equal(8, p.Layers[0].Controls.Count);
});
Test("profile rejects unknown versions, duplicates and off-screen controls", () =>
{
    var p = Profile.Default;
    foreach (var invalid in new[] { p with { Version = 2 }, p with { Layers = [p.Layers[0], p.Layers[0]] }, p with { Layers = [p.Layers[0] with { Controls = [p.Layers[0].Controls[0] with { X = float.NaN }] }] } })
    { try { invalid.Validate(); throw new Exception("Invalid profile accepted"); } catch (FormatException) { } }
});
Test("SQLite profiles survive reopen and duplicate IDs update atomically", () =>
{
    var folder = Path.Combine(Path.GetTempPath(), "nova-test-" + Guid.NewGuid().ToString("N")); Directory.CreateDirectory(folder); var path = Path.Combine(folder, "profiles.db");
    try
    {
        using (var db = new ProfileStore(path)) { db.Save(Profile.Default); db.Save(Profile.Default with { Name = "Updated" }); Equal(1, db.List().Count); }
        using (var db = new ProfileStore(path)) { Equal("Updated", db.List().Single().Name); db.Delete("default"); Equal(0, db.List().Count); }
    }
    finally { Microsoft.Data.Sqlite.SqliteConnection.ClearAllPools(); Directory.Delete(folder, true); }
});

async Task AsyncTest(string name, Func<Task> run)
{
    try { await run(); passed++; Console.WriteLine($"PASS {name}"); }
    catch (Exception e) { failures++; Console.WriteLine($"FAIL {name}: {e}"); }
}
async Task Until(Func<bool> condition, int timeout = 3000)
{
    var until = Environment.TickCount64 + timeout;
    while (!condition()) { if (Environment.TickCount64 > until) throw new TimeoutException("Condition not reached"); await Task.Delay(20); }
}
async Task Write(ClientWebSocket ws, object value) => await ws.SendAsync(JsonSerializer.SerializeToUtf8Bytes(value), WebSocketMessageType.Text, true, CancellationToken.None);
async Task<string> Pair(ClientWebSocket ws, string invitation)
{
    await Write(ws, new { v = 1, type = "pair", code = invitation, name = "Integration phone" });
    using var timeout = new CancellationTokenSource(3000);
    using var welcome = JsonDocument.Parse(await ControllerHost.Receive(ws, timeout.Token));
    return welcome.RootElement.GetProperty("session").GetString()!;
}
var backend = new Recording(); var engine = new InputEngine(backend);
await using (var host = new ControllerHost(engine, _ => Task.FromResult(true), _ => { }))
{
    await host.StartAsync(0, true);
    ClientWebSocket Socket(bool correctPin = true)
    {
        var ws = new ClientWebSocket();
        ws.Options.RemoteCertificateValidationCallback = (_, cert, _, _) => cert != null && cert.GetCertHashString(HashAlgorithmName.SHA256) == (correctPin ? host.Fingerprint : new string('0', 64));
        return ws;
    }
    var endpoint = new Uri(host.Address.Replace("https:", "wss:") + "/controller");
    await AsyncTest("TLS rejects a wrong certificate pin", async () =>
    {
        using var ws = Socket(false);
        try { await ws.ConnectAsync(endpoint, CancellationToken.None); throw new Exception("Wrong certificate trusted"); } catch (WebSocketException) { }
    });
    await AsyncTest("wrong pairing code never creates input session", async () =>
    {
        host.Pairing.Open(DateTimeOffset.UtcNow); using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None);
        try { await Pair(ws, "00000000"); throw new Exception("Wrong code accepted"); } catch (Exception e) when (e is WebSocketException or FormatException) { }
        await Until(() => !host.Connected); Equal(false, engine.Armed);
    });
    await AsyncTest("TLS paired session starts disarmed and enforces ordered input", async () =>
    {
        var invitation = host.Pairing.Open(DateTimeOffset.UtcNow); using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None);
        var id = await Pair(ws, invitation); Equal(false, engine.Armed);
        await Write(ws, new { v = 1, seq = 1, type = "heartbeat", session = id });
        using var timeout = new CancellationTokenSource(3000);
        using var pong = JsonDocument.Parse(await ControllerHost.Receive(ws, timeout.Token)); Equal("pong", pong.RootElement.GetProperty("type").GetString());
        host.Arm(true);
        await Write(ws, new { v = 1, seq = 2, type = "press", session = id, control = "a", action = "key:87" }); await Until(() => engine.HeldCount == 1);
        await Write(ws, new { v = 1, seq = 2, type = "press", session = id, control = "b", action = "key:83" });
        await Until(() => !host.Connected); Equal(0, engine.HeldCount); Equal(false, engine.Armed);
    });
    await AsyncTest("phone heartbeat reports actual arm and disarm state", async () =>
    {
        using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None);
        var id = await Pair(ws, host.Pairing.Open(DateTimeOffset.UtcNow));
        long sequence = 0;
        foreach (var live in new[] { false, true, false }) {
            host.Arm(live);
            await Write(ws, new { v = 1, seq = ++sequence, type = "heartbeat", session = id });
            using var timeout = new CancellationTokenSource(3000);
            using var reply = JsonDocument.Parse(await ControllerHost.Receive(ws, timeout.Token));
            Equal(live, reply.RootElement.GetProperty("armed").GetBoolean());
        }
        ws.Abort(); await Until(() => !host.Connected);
    });
    await AsyncTest("reused receive buffer preserves fragmented movement and button ordering", async () =>
    {
        using var ws=Socket();await ws.ConnectAsync(endpoint,CancellationToken.None);
        var id=await Pair(ws,host.Pairing.Open(DateTimeOffset.UtcNow));host.Arm(true);var first=backend.Events.Count;
        await Write(ws,new {v=1,seq=1,type="press",session=id,control="held",action="mouse:left"});
        var bytes=JsonSerializer.SerializeToUtf8Bytes(new {v=1,seq=2,type="move",session=id,dx=7,dy=-3});
        await ws.SendAsync(bytes.AsMemory(0,bytes.Length/2),WebSocketMessageType.Text,false,CancellationToken.None);
        await ws.SendAsync(bytes.AsMemory(bytes.Length/2),WebSocketMessageType.Text,true,CancellationToken.None);
        await Write(ws,new {v=1,seq=3,type="release",session=id,control="held"});
        await Write(ws,new {v=1,seq=4,type="heartbeat",session=id});
        using var timeout=new CancellationTokenSource(3000);await ControllerHost.Receive(ws,timeout.Token);
        Equal("mouse:left:True,move:7:-3,mouse:left:False",string.Join(',',backend.Events.Skip(first)));
        Equal(0,engine.HeldCount);ws.Abort();await Until(()=>!host.Connected);
    });
    await AsyncTest("network abort releases held keys", async () =>
    {
        using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None); var id = await Pair(ws, host.Pairing.Open(DateTimeOffset.UtcNow)); host.Arm(true);
        await Write(ws, new { v = 1, seq = 1, type = "press", session = id, control = "a", action = "key:87" }); await Until(() => engine.HeldCount == 1);
        ws.Abort(); await Until(() => !host.Connected); Equal(0, engine.HeldCount); Equal(false, engine.Armed);
    });
    await AsyncTest("watchdog expires a silent phone and releases keys", async () =>
    {
        using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None); var id = await Pair(ws, host.Pairing.Open(DateTimeOffset.UtcNow)); host.Arm(true);
        await Write(ws, new { v = 1, seq = 1, type = "press", session = id, control = "a", action = "key:87" }); await Until(() => engine.HeldCount == 1);
        await Until(() => !host.Connected, 7000); Equal(0, engine.HeldCount); Equal(false, engine.Armed);
    });
    await AsyncTest("emergency stop revokes active connection", async () =>
    {
        using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None); await Pair(ws, host.Pairing.Open(DateTimeOffset.UtcNow)); host.Arm(true);
        host.EmergencyStop(); await Until(() => !host.Connected); Equal(false, engine.Armed);
    });
    await AsyncTest("layout transfer disarms input and preserves profile contract", async () =>
    {
        using var ws = Socket(); await ws.ConnectAsync(endpoint, CancellationToken.None); var id = await Pair(ws, host.Pairing.Open(DateTimeOffset.UtcNow)); host.Arm(true);
        await host.PushProfileAsync(Profile.Default);
        using var timeout = new CancellationTokenSource(3000); using var packet = JsonDocument.Parse(await ControllerHost.Receive(ws, timeout.Token));
        Equal("profile", packet.RootElement.GetProperty("type").GetString()); Equal(id, packet.RootElement.GetProperty("session").GetString());
        Equal("default", ProfileJson.Decode(packet.RootElement.GetProperty("profile").GetRawText()).Id); Equal(false, engine.Armed);
        ws.Abort(); await Until(() => !host.Connected);
    });
}
await AsyncTest("emergency stop cancels a pending pairing approval", async () =>
{
    var requested = new TaskCompletionSource(TaskCreationOptions.RunContinuationsAsynchronously);
    var decision = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
    await using var h = new ControllerHost(new InputEngine(new Recording()), _ => { requested.TrySetResult(); return decision.Task; }, _ => { });
    await h.StartAsync(0, true); using var ws = new ClientWebSocket();
    ws.Options.RemoteCertificateValidationCallback = (_, cert, _, _) => cert?.GetCertHashString(HashAlgorithmName.SHA256) == h.Fingerprint;
    await ws.ConnectAsync(new Uri(h.Address.Replace("https:", "wss:") + "/controller"), CancellationToken.None);
    await Write(ws, new { v = 1, type = "pair", code = h.Pairing.Open(DateTimeOffset.UtcNow), name = "Pending phone" });
    await requested.Task.WaitAsync(TimeSpan.FromSeconds(3)); h.EmergencyStop(); decision.SetResult(true);
    using var timeout = new CancellationTokenSource(3000);
    try { await ControllerHost.Receive(ws, timeout.Token); throw new Exception("Revoked approval accepted"); } catch (Exception e) when (e is WebSocketException or FormatException) { }
    Equal(false, h.Connected);
});
Test("trusted credentials persist as hashes and can be revoked", () =>
{
    byte[]? saved=null;var registry=new TrustedDevices(persist:b=>saved=b);
    var client=Guid.NewGuid().ToString("N");var grant=registry.Grant(client,"My phone");
    Equal(false,System.Text.Encoding.UTF8.GetString(saved!).Contains(grant.Token,StringComparison.Ordinal));
    var restored=new TrustedDevices(saved);Equal(true,restored.Validate(grant.Id,grant.Token,client));
    Equal(false,restored.Validate(grant.Id,new string('0',64),client));
    Equal(false,restored.Validate(grant.Id,grant.Token,Guid.NewGuid().ToString("N")));
    var replacement=restored.Grant(client,"My phone");Equal(false,restored.Validate(grant.Id,grant.Token,client));
    Equal(true,restored.Validate(replacement.Id,replacement.Token,client));
    restored.ForgetAll();Equal(false,restored.Validate(replacement.Id,replacement.Token,client));
});
Test("failed trusted credential persistence never grants access", () =>
{
    var registry=new TrustedDevices(persist:_=>throw new IOException("disk full"));
    try {registry.Grant(Guid.NewGuid().ToString("N"),"Phone");throw new Exception("Accepted unsaved grant");}catch(IOException){}
    Equal(0,registry.List().Count);
});
await AsyncTest("remembered pairing survives host restart with fresh disarmed sessions",async ()=>
{
    byte[]? database=null;byte[] identity;
    using(var cert=ControllerHost.CreateCertificate())identity=cert.Export(System.Security.Cryptography.X509Certificates.X509ContentType.Pfx);
    var client=Guid.NewGuid().ToString("N");string credential="",token="",firstSession="",fingerprint="";
    var approvals=0;
    for(var launch=0;launch<2;launch++)
    {
        var e=new InputEngine(new Recording());
        var certificate=System.Security.Cryptography.X509Certificates.X509CertificateLoader.LoadPkcs12(identity,null);
        await using var h=new ControllerHost(e,_=>{approvals++;return Task.FromResult(true);},_=>{},certificate,new TrustedDevices(database,b=>database=b));
        await h.StartAsync(0,true);
        if(launch==0)fingerprint=h.Fingerprint;else Equal(fingerprint,h.Fingerprint);
        async Task<ClientWebSocket> Open()
        {
            var socket=new ClientWebSocket();socket.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==fingerprint;
            await socket.ConnectAsync(new Uri(h.Address.Replace("https:","wss:")+"/controller"),CancellationToken.None);return socket;
        }
        using(var socket=await Open())
        {
            if(launch==0)await Write(socket,new{v=1,type="pair",code=h.Pairing.Open(DateTimeOffset.UtcNow),name="Remembered phone",remember=true,clientId=client});
            else await Write(socket,new{v=1,type="resume",name="Remembered phone",clientId=client,credentialId=credential,token});
            using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
            var id=welcome.RootElement.GetProperty("session").GetString()!;
            Equal("welcome",welcome.RootElement.GetProperty("type").GetString());Equal(false,e.Armed);
            if(launch==0){credential=welcome.RootElement.GetProperty("credentialId").GetString()!;token=welcome.RootElement.GetProperty("token").GetString()!;firstSession=id;}
            else Equal(false,firstSession==id);
            h.Arm(true);await Write(socket,new{v=1,seq=1,type="press",session=id,control="hold",action="key:87"});await Until(()=>e.HeldCount==1);
            socket.Abort();await Until(()=>!h.Busy);Equal(false,e.Armed);Equal(0,e.HeldCount);
        }
        if(launch==1)
        {
            h.EmergencyStop();
            using(var socket=await Open())
            {
                await Write(socket,new{v=1,type="resume",name="Phone",clientId=client,credentialId=credential,token});
                using var timeout=new CancellationTokenSource(3000);using var denied=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
                Equal("paused",denied.RootElement.GetProperty("reason").GetString());await socket.CloseOutputAsync(WebSocketCloseStatus.NormalClosure,"",timeout.Token);await Until(()=>!h.Busy);
            }
            h.AllowReconnect();
            using(var socket=await Open())
            {
                await Write(socket,new{v=1,type="resume",name="Phone",clientId=client,credentialId=credential,token});
                using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
                Equal("welcome",welcome.RootElement.GetProperty("type").GetString());Equal(false,e.Armed);
                h.ForgetPhones();await Until(()=>!h.Busy);Equal(0,h.RememberedPhones);
            }
            h.AllowReconnect();
            using(var socket=await Open())
            {
                await Write(socket,new{v=1,type="resume",name="Phone",clientId=client,credentialId=credential,token});
                using var timeout=new CancellationTokenSource(3000);using var denied=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
                Equal("pair-again",denied.RootElement.GetProperty("reason").GetString());await socket.CloseOutputAsync(WebSocketCloseStatus.NormalClosure,"",timeout.Token);await Until(()=>!h.Busy);Equal(false,e.Armed);
            }
        }
    }
    Equal(1,approvals);CryptographicOperations.ZeroMemory(identity);
});
await AsyncTest("LAN discovery answers only a matching saved identity with a bounded reply",async ()=>
{
    await using var h=new ControllerHost(new InputEngine(new Recording()),_=>Task.FromResult(false),_=>{});
    await h.StartAsync(0,false,0);
    using var udp=new System.Net.Sockets.UdpClient(new System.Net.IPEndPoint(System.Net.IPAddress.Loopback,0));
    var destination=new System.Net.IPEndPoint(System.Net.IPAddress.Loopback,h.DiscoveryPort ?? throw new Exception("Discovery did not start"));var nonce=Guid.NewGuid().ToString("N");
    await udp.SendAsync(new byte[513],destination);
    await udp.SendAsync(JsonSerializer.SerializeToUtf8Bytes(new{v=1,type="nova-discover",pin=new string('0',64),nonce}),destination);
    await udp.SendAsync(JsonSerializer.SerializeToUtf8Bytes(new{v=1,type="nova-discover",pin=h.Fingerprint,nonce}),destination);
    using var timeout=new CancellationTokenSource(3000);var reply=await udp.ReceiveAsync(timeout.Token);
    Equal(true,reply.Buffer.Length<=512);using var json=JsonDocument.Parse(reply.Buffer);
    Equal(h.Fingerprint,json.RootElement.GetProperty("pin").GetString());Equal(nonce,json.RootElement.GetProperty("nonce").GetString());
    Equal(new Uri(h.Address).Port,json.RootElement.GetProperty("port").GetInt32());Equal(false,h.Connected);
});
byte[] UpdateManifest(string? url=null,int code=8,string? sha=null,long size=2048) => JsonSerializer.SerializeToUtf8Bytes(new{schemaVersion=1,packageId="io.nova.companion.windows",architecture="x64",releaseCode=code,versionName="0.3.0-beta.6",installerUrl=url??"https://novacontroller.vercel.app/downloads/NOVA-Windows-0.3.0-beta.6-x64-Setup.exe",bytes=size,sha256=sha??new string('a',64),notes="Update"});
Test("update manifest rejects untrusted URLs and malformed metadata",()=>
{
    foreach(var url in new[]{"http://novacontroller.vercel.app/downloads/NOVA-Windows-x-x64-Setup.exe","https://evil.example/downloads/NOVA-Windows-x-x64-Setup.exe","https://user@novacontroller.vercel.app/downloads/NOVA-Windows-x-x64-Setup.exe","https://novacontroller.vercel.app/downloads/NOVA-Windows-x-x64-Setup.exe#x"})
        try{DesktopUpdates.Parse(UpdateManifest(url));throw new Exception("Untrusted URL accepted");}catch(FormatException){}
    try{DesktopUpdates.Parse(UpdateManifest("https://nova-vknaidu-07s-projects.vercel.app/downloads/NOVA-Windows-0.3.0-beta.8-x64-Setup.exe"));throw new Exception("New clients accepted the legacy installer origin");}catch(FormatException){}
    Equal("novacontroller.vercel.app",DesktopUpdates.Feed.Host);Equal("novacontroller.vercel.app",PresetCatalogClient.Source.Host);
    foreach(var bytes in new[]{UpdateManifest(code:0),UpdateManifest(size:long.MaxValue),UpdateManifest(sha:"bad"),new byte[32769]})
        try{DesktopUpdates.Parse(bytes);throw new Exception("Invalid update accepted");}catch(FormatException){}
});
await AsyncTest("updater refuses redirects and downgrades",async ()=>
{
    using(var updater=new DesktopUpdates(new FakeHttp(_=>new(System.Net.HttpStatusCode.Found))))
        try{await updater.CheckAsync(7);throw new Exception("Redirect accepted");}catch(HttpRequestException){}
    using(var updater=new DesktopUpdates(new FakeHttp(_=>new(System.Net.HttpStatusCode.OK){Content=new ByteArrayContent(UpdateManifest(code:7))})))Equal<DesktopRelease?>(null,await updater.CheckAsync(7));
});
await AsyncTest("updater verifies downloaded size and hash and removes corrupt files",async ()=>
{
    var bytes=Enumerable.Range(0,2048).Select(x=>(byte)x).ToArray();var hash=Convert.ToHexString(SHA256.HashData(bytes));
    var release=DesktopUpdates.Parse(UpdateManifest(sha:hash));var folder=Path.Combine(Path.GetTempPath(),"nova-update-test-"+Guid.NewGuid().ToString("N"));
    try
    {
        using var updater=new DesktopUpdates(new FakeHttp(_=>new(System.Net.HttpStatusCode.OK){Content=new ByteArrayContent(bytes)}));
        var path=await updater.DownloadAsync(release,folder);Equal(hash,Convert.ToHexString(SHA256.HashData(File.ReadAllBytes(path))));File.Delete(path);
        var wrong=release with{Sha256=new string('0',64)};
        try{await updater.DownloadAsync(wrong,folder);throw new Exception("Wrong hash accepted");}catch(FormatException){}
        Equal(0,Directory.GetFiles(folder).Length);
    }
    finally {if(Directory.Exists(folder))Directory.Delete(folder,true);}
});

Test("editor snapping stays bounded and supports free placement",()=>{
    var control=new Nova.Core.Control("a","A","key:65",.1f,.1f,.2f,.2f);
    var free=EditorGeometry.Place(control,.133f,.177f,[],0,0,false);Equal(.133f,free.X);Equal(.177f,free.Y);
    var edge=EditorGeometry.Place(control,5,-5,[]);Equal(.8f,edge.X);Equal(0f,edge.Y);
    try{EditorGeometry.Place(control,float.NaN,0,[]);throw new Exception("Invalid drag accepted");}catch(ArgumentException){}
});
Test("editor guides align neighbor edges and alignment preserves control shape",()=>{
    var control=new Nova.Core.Control("a","A","key:65",.1f,.1f,.2f,.2f);
    var other=control with{Id="other",X=.63f,Y=.63f};var placement=EditorGeometry.Place(control,.427f,.428f,[control,other]);
    Equal(true,MathF.Abs(placement.X-.43f)<.0001f);Equal(2,placement.Guides.Count);
    var aligned=EditorGeometry.Align(control,0,1);Equal(.4f,aligned.X);Equal(.8f,aligned.Y);Equal(control.W,aligned.W);
});
Test("preset catalog verifies hashes and rejects modified downloads",()=>{
    var bytes=System.Text.Encoding.UTF8.GetBytes(ProfileJson.Encode(Profile.Default));var hash=Convert.ToHexString(SHA256.HashData(bytes)).ToLowerInvariant();
    var entry=new PresetEntry("fixture","Fixture","Optional controls",new Uri($"https://novacontroller.vercel.app/downloads/presets/fixture-{hash}.nova.json"),hash,bytes.Length,8);
    Equal(Profile.Default.Id,PresetCatalogClient.Verify(entry,bytes).Id);
    var changed=bytes.ToArray();changed[0]^=1;
    try{PresetCatalogClient.Verify(entry,changed);throw new Exception("Modified preset accepted");}catch(FormatException){}
    try{(entry with{Url=new Uri("https://evil.example/downloads/preset.json")}).Validate();throw new Exception("Foreign preset accepted");}catch(FormatException){}
    var json=JsonSerializer.SerializeToUtf8Bytes(new{schemaVersion=1,presets=new[]{new{id=entry.Id,title=entry.Title,description=entry.Description,url=entry.Url,sha256=hash,bytes=bytes.Length,minAppCode=8,output="keyboardMouse"}}});
    Equal(1,PresetCatalogClient.Parse(json).Count);
});
await AsyncTest("preset downloader rejects redirects before reading profiles",async ()=>{
    using var client=new PresetCatalogClient(handler:new FakeHttp(_=>new(System.Net.HttpStatusCode.Redirect)));
    try{await client.CatalogAsync();throw new Exception("Preset redirect accepted");}catch(HttpRequestException){}
});
Test("published preset catalog and immutable profiles match both app contracts",()=>{
    var directory=Path.Combine("website","public","downloads","presets");
    var entries=PresetCatalogClient.Parse(File.ReadAllBytes(Path.Combine(directory,"catalog.json")));
    Equal(2,entries.Count);
    foreach(var entry in entries){var bytes=File.ReadAllBytes(Path.Combine(directory,Path.GetFileName(entry.Url.AbsolutePath)));var profile=PresetCatalogClient.Verify(entry,bytes);Equal(1,profile.Version);}
});
Test("gamepad contract reads shared absolute snapshot and rejects malformed values",()=>{
    var json=File.ReadAllText("contracts/gamepad-v1.sample.json");
    var pad=Protocol.Parse(json).Pad!.Value;
    Equal(-32768,pad.Lx);Equal(32767,pad.Ly);Equal(64,pad.Lt);Equal(255,pad.Rt);
    foreach(var changed in new[]{json.Replace("4097","5121"),json.Replace("-32768","-32769"),json.Replace("\"lt\":64","\"lt\":256"),json.Replace(",\"lt\":64",""),json.Replace("\"type\":\"gamepad\"","\"type\":\"gamepad\",\"extra\":0")}){
        try{Protocol.Parse(changed);throw new Exception("Invalid pad accepted");}catch(FormatException){}
    }
});
Test("native output is explicit and unavailable providers fail closed",()=>{
    var keys=new Recording();var noProvider=new InputEngine(keys);
    try{noProvider.SelectOutput(OutputMode.Gamepad);throw new Exception("Unavailable provider selected");}catch(InvalidOperationException){}
    Equal(OutputMode.KeyboardMouse,noProvider.Output);Equal(false,noProvider.Armed);
    var pad=new RecordingPad();var engine=new InputEngine(keys,pad);
    engine.Gamepad(new(4096));Equal(0,pad.Events.Count);
    engine.Arm(true);engine.Press("hold","key:87");engine.SelectOutput(OutputMode.Gamepad);
    Equal(false,engine.Armed);Equal(0,engine.HeldCount);Equal("key:87:False",keys.Events.Last());
    engine.Arm(true);engine.Press("ignored","key:83");engine.Move(4,5);engine.Scroll(120);
    Equal(2,keys.Events.Count);engine.Gamepad(new(4096,32767,0,0,0,32,200));Equal(4096,pad.Events.Last().Buttons);
    engine.ReleaseAll();Equal(default(GamepadState),pad.Events.Last());Equal(true,engine.Armed);
    engine.Arm(false);Equal(false,pad.Connected);Equal(false,engine.Armed);
});
Test("native provider failure disarms and removes the device",()=>{
    var pad=new RecordingPad();var engine=new InputEngine(new Recording(),pad);engine.SelectOutput(OutputMode.Gamepad);engine.Arm(true);pad.Fail=true;
    try{engine.Gamepad(new(4096));throw new Exception("Expected provider failure");}catch(IOException){}catch(AggregateException){}
    Equal(false,engine.Armed);Equal(false,pad.Connected);
});
await AsyncTest("negotiated analog TLS session preserves mode safety and STOP neutralization",async ()=>{
    var pad=new RecordingPad();var e=new InputEngine(new Recording(),pad);
    await using var h=new ControllerHost(e,_=>Task.FromResult(true),_=>{});await h.StartAsync(0,true);
    using var socket=new ClientWebSocket();socket.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==h.Fingerprint;
    await socket.ConnectAsync(new Uri(h.Address.Replace("https:","wss:")+"/controller"),CancellationToken.None);
    await Write(socket,new{v=1,type="pair",code=h.Pairing.Open(DateTimeOffset.UtcNow),name="Analog QA",gamepadV1=true});
    using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
    Equal(true,welcome.RootElement.GetProperty("gamepadV1").GetBoolean());var id=welcome.RootElement.GetProperty("session").GetString()!;
    h.SelectOutput(OutputMode.Gamepad);Equal(false,e.Armed);h.Arm(true);
    await Write(socket,new{v=1,seq=1,type="gamepad",session=id,buttons=4096,lx=12000,ly=-1000,rx=0,ry=0,lt=50,rt=180});
    await Until(()=>pad.Events.Last().Buttons==4096);Equal(12000,pad.Events.Last().Lx);
    h.EmergencyStop();await Until(()=>!h.Busy);Equal(default(GamepadState),pad.Events.Last());Equal(false,pad.Connected);Equal(false,e.Armed);
});
Test("diagnostics export only allowlisted support fields",()=>{
    using var report=JsonDocument.Parse(new DiagnosticSummary("0.4.0-beta.1",9,true,false,false,OutputMode.KeyboardMouse).ToJson());
    var keys=report.RootElement.EnumerateObject().Select(p=>p.Name).Order().ToArray();
    Equal("appVersion,architecture,connected,gamepadProviderAvailable,inputEnabled,output,platform,releaseCode,schemaVersion,windowsVersion",string.Join(',',keys));
    Equal(false,report.RootElement.GetProperty("inputEnabled").GetBoolean());
});
await AsyncTest("old clients cannot select native output even with an available provider",async ()=>{
    var pad=new RecordingPad();var e=new InputEngine(new Recording(),pad);
    await using var h=new ControllerHost(e,_=>Task.FromResult(true),_=>{});await h.StartAsync(0,true);
    using var socket=new ClientWebSocket();socket.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==h.Fingerprint;
    await socket.ConnectAsync(new Uri(h.Address.Replace("https:","wss:")+"/controller"),CancellationToken.None);
    await Write(socket,new{v=1,type="pair",code=h.Pairing.Open(DateTimeOffset.UtcNow),name="Old phone"});
    using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
    Equal(false,welcome.RootElement.GetProperty("gamepadV1").GetBoolean());
    var rejected=false;try{h.SelectOutput(OutputMode.Gamepad);}catch(InvalidOperationException){rejected=true;}
    Equal(true,rejected);Equal(OutputMode.KeyboardMouse,e.Output);Equal(false,e.Armed);Equal(false,pad.Connected);
    socket.Abort();await Until(()=>!h.Busy);
});
await AsyncTest("connected phones discover a newly started Xbox provider without pairing again",async ()=>{
    var pad=new RecordingPad{Ready=false};var e=new InputEngine(new Recording(),pad);
    await using var h=new ControllerHost(e,_=>Task.FromResult(true),_=>{});await h.StartAsync(0,true);
    using var socket=new ClientWebSocket();socket.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==h.Fingerprint;
    await socket.ConnectAsync(new Uri(h.Address.Replace("https:","wss:")+"/controller"),CancellationToken.None);
    await Write(socket,new{v=1,type="pair",code=h.Pairing.Open(DateTimeOffset.UtcNow),name="Upgraded phone",gamepadV1=true});
    using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
    Equal(false,welcome.RootElement.GetProperty("gamepadV1").GetBoolean());var id=welcome.RootElement.GetProperty("session").GetString()!;
    pad.Ready=true;await Write(socket,new{v=1,seq=1,type="heartbeat",session=id});
    using var pong=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));Equal(true,pong.RootElement.GetProperty("gamepadV1").GetBoolean());
    h.SelectOutput(OutputMode.Gamepad);Equal(false,e.Armed);socket.Abort();await Until(()=>!h.Busy);
});
await AsyncTest("same trusted phone retains Xbox selection across reconnect without restoring input",async ()=>{
    var pad=new RecordingPad();var e=new InputEngine(new Recording(),pad);var devices=new TrustedDevices();
    var client=Guid.NewGuid().ToString("N");var grant=devices.Grant(client,"Xbox phone");
    await using var h=new ControllerHost(e,_=>Task.FromResult(true),_=>{},trustedDevices:devices);await h.StartAsync(0,true);
    async Task<ClientWebSocket> Resume(){
        var socket=new ClientWebSocket();socket.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==h.Fingerprint;
        await socket.ConnectAsync(new Uri(h.Address.Replace("https:","wss:")+"/controller"),CancellationToken.None);
        await Write(socket,new{v=1,type="resume",name="Xbox phone",clientId=client,credentialId=grant.Id,token=grant.Token,gamepadV1=true});return socket;
    }
    using(var first=await Resume()){
        using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(first,timeout.Token));
        Equal("keyboardMouse",welcome.RootElement.GetProperty("output").GetString());h.SelectOutput(OutputMode.Gamepad);h.Arm(true);
        await Write(first,new{v=1,seq=1,type="gamepad",session=welcome.RootElement.GetProperty("session").GetString(),buttons=4096,lx=16000,ly=0,rx=0,ry=0,lt=0,rt=0});
        await Until(()=>pad.Events.Any(p=>p.Buttons==4096));first.Abort();await Until(()=>!h.Busy);Equal(false,e.Armed);Equal(default(GamepadState),pad.Events.Last());
    }
    pad.Ready=false;
    using(var resumed=await Resume()){
        using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(resumed,timeout.Token));
        Equal("gamepad",welcome.RootElement.GetProperty("output").GetString());Equal(false,welcome.RootElement.GetProperty("gamepadV1").GetBoolean());Equal(false,e.Armed);
        var rejected=false;try{h.Arm(true);}catch(InvalidOperationException){rejected=true;}Equal(true,rejected);Equal(false,e.Armed);
        pad.Ready=true;h.Arm(true);Equal(true,e.Armed);h.SelectOutput(OutputMode.KeyboardMouse);Equal(false,e.Armed);
        resumed.Abort();await Until(()=>!h.Busy);
    }
    using(var last=await Resume()){
        using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(last,timeout.Token));
        Equal("keyboardMouse",welcome.RootElement.GetProperty("output").GetString());Equal(false,e.Armed);last.Abort();await Until(()=>!h.Busy);
    }
});
await AsyncTest("another phone or an incompatible resumed client cannot inherit Xbox selection",async ()=>{
    var pad=new RecordingPad();var e=new InputEngine(new Recording(),pad);var devices=new TrustedDevices();
    var clientA=Guid.NewGuid().ToString("N");var grantA=devices.Grant(clientA,"A");var clientB=Guid.NewGuid().ToString("N");var grantB=devices.Grant(clientB,"B");
    await using var h=new ControllerHost(e,_=>Task.FromResult(true),_=>{},trustedDevices:devices);await h.StartAsync(0,true);
    foreach(var attempt in new[]{(Client:clientA,Grant:grantA,Capable:true),(Client:clientB,Grant:grantB,Capable:true),(Client:clientA,Grant:grantA,Capable:true),(Client:clientA,Grant:grantA,Capable:false)}){
        using var socket=new ClientWebSocket();socket.Options.RemoteCertificateValidationCallback=(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==h.Fingerprint;
        await socket.ConnectAsync(new Uri(h.Address.Replace("https:","wss:")+"/controller"),CancellationToken.None);
        await Write(socket,new{v=1,type="resume",name="Phone",clientId=attempt.Client,credentialId=attempt.Grant.Id,token=attempt.Grant.Token,gamepadV1=attempt.Capable});
        using var timeout=new CancellationTokenSource(3000);using var welcome=JsonDocument.Parse(await ControllerHost.Receive(socket,timeout.Token));
        Equal("keyboardMouse",welcome.RootElement.GetProperty("output").GetString());Equal(false,e.Armed);
        if(attempt.Capable)h.SelectOutput(OutputMode.Gamepad);
        else {var rejected=false;try{h.SelectOutput(OutputMode.Gamepad);}catch(InvalidOperationException){rejected=true;}Equal(true,rejected);}
        socket.Abort();await Until(()=>!h.Busy);
    }
});
Console.WriteLine($"RESULT {passed} passed; {failures} failed");
return failures == 0 ? 0 : 1;

sealed class Recording : IInputBackend
{
    public List<string> Events { get; } = [];
    public void Set(string action, bool down) => Events.Add($"{action}:{down}");
    public void Move(int dx, int dy) => Events.Add($"move:{dx}:{dy}");
    public void Scroll(int amount) => Events.Add($"scroll:{amount}");
}

sealed class FailingRelease : IInputBackend
{
    public bool Fail = true;
    public void Set(string action, bool down) { if (!down && action == "key:87" && Fail) throw new InvalidOperationException("Simulated failure"); }
    public void Move(int x, int y) { }
    public void Scroll(int x) { }
}

sealed class FakeHttp(Func<HttpRequestMessage,HttpResponseMessage> respond) : HttpMessageHandler
{
    protected override Task<HttpResponseMessage> SendAsync(HttpRequestMessage request,CancellationToken cancellationToken) => Task.FromResult(respond(request));
}

sealed class RecordingPad : IGamepadBackend
{
    public bool Ready=true;
    public bool Available => Ready;
    public bool Connected; public bool Fail;
    public readonly System.Collections.Concurrent.ConcurrentQueue<GamepadState> Events=[];
    public void Connect()=>Connected=true;
    public void Submit(GamepadState state){if(Fail)throw new IOException("Simulated pad failure");Events.Enqueue(state);}
    public void Disconnect()=>Connected=false;
}
