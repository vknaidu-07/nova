using System.Net;
using System.Net.Sockets;
using System.Text.Json;

namespace Nova.Host;

// Discovery locates a previously pinned identity. It never grants trust or input.
internal sealed class LanDiscovery : IDisposable
{
    private readonly UdpClient socket;
    private readonly CancellationTokenSource stop = new();
    private readonly Task worker;
    internal int Port => ((IPEndPoint)socket.Client.LocalEndPoint!).Port;
    internal LanDiscovery(string pin, int port, int discoveryPort = 47778)
    {
        socket = new UdpClient(new IPEndPoint(IPAddress.Any, discoveryPort));
        worker = Run(pin, port);
    }
    private async Task Run(string pin, int port)
    {
        long window = Environment.TickCount64; var count = 0;
        try
        {
            while (!stop.IsCancellationRequested)
            {
                var packet = await socket.ReceiveAsync(stop.Token);
                if (packet.Buffer.Length > 512 || !IsLocal(packet.RemoteEndPoint.Address)) continue;
                var now = Environment.TickCount64;
                if (now - window >= 1000) { window = now; count = 0; }
                if (++count > 10) continue;
                try
                {
                    using var doc = JsonDocument.Parse(packet.Buffer, new JsonDocumentOptions { MaxDepth = 2 });
                    var h = doc.RootElement;
                    var nonce = h.GetProperty("nonce").GetString();
                    if (h.GetProperty("v").GetInt32() != 1 || h.GetProperty("type").GetString() != "nova-discover" || h.GetProperty("pin").GetString() != pin || !TrustedDevices.IsId(nonce)) continue;
                    var response = JsonSerializer.SerializeToUtf8Bytes(new { v = 1, type = "nova-found", pin, port, nonce });
                    await socket.SendAsync(response, packet.RemoteEndPoint, stop.Token);
                }
                catch (Exception e) when (e is JsonException or KeyNotFoundException or InvalidOperationException or FormatException) { }
            }
        }
        catch (Exception e) when (e is OperationCanceledException or SocketException or ObjectDisposedException) { }
    }
    private static bool IsLocal(IPAddress address)
    {
        var b = address.GetAddressBytes();
        return b.Length == 4 && (b[0] == 10 || b[0] == 172 && b[1] is >= 16 and <= 31 || b[0] == 192 && b[1] == 168 || b[0] == 169 && b[1] == 254 || b[0] == 127);
    }
    public void Dispose() { stop.Cancel(); socket.Dispose(); /* worker observes cancellation; no UI blocking wait */ }
}
