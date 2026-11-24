using System.Buffers.Binary;
using System.Net;
using System.Net.Security;
using System.Net.Sockets;
using System.Security.Authentication;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text.Json;

// Isolated transport-floor experiments, not alternative production listeners.
// Neither endpoint accepts NOVA events or has access to an input backend.
internal static class TransportProbes
{
    internal static async Task Run(string invitePath,int seconds)
    {
        using var rsa=RSA.Create(2048);
        var request=new CertificateRequest("CN=NOVA benchmark only",rsa,HashAlgorithmName.SHA256,RSASignaturePadding.Pkcs1);
        using var generated=request.CreateSelfSigned(DateTimeOffset.UtcNow.AddMinutes(-1),DateTimeOffset.UtcNow.AddDays(1));
        using var cert=X509CertificateLoader.LoadPkcs12(generated.Export(X509ContentType.Pfx),null,X509KeyStorageFlags.DefaultKeySet);
        var key=RandomNumberGenerator.GetBytes(32);
        using var cancel=new CancellationTokenSource(TimeSpan.FromSeconds(seconds));
        var tcp=new TcpListener(IPAddress.Any,47779);tcp.Start();
        using var udp=new UdpClient(new IPEndPoint(IPAddress.Any,47780));
        File.WriteAllText(invitePath,JsonSerializer.Serialize(new {pin=cert.GetCertHashString(HashAlgorithmName.SHA256),udpKey=Convert.ToHexString(key),tcpPort=47779,udpPort=47780}));
        Console.WriteLine("PROBES_READY: authenticated echo only, no input backend");
        async Task Tcp()
        {
            try {
                while(!cancel.IsCancellationRequested){using var client=await tcp.AcceptTcpClientAsync(cancel.Token);client.NoDelay=true;
                    using var ssl=new SslStream(client.GetStream());
                    try {await ssl.AuthenticateAsServerAsync(new SslServerAuthenticationOptions{ServerCertificate=cert,EnabledSslProtocols=SslProtocols.Tls12|SslProtocols.Tls13},cancel.Token);
                        var packet=new byte[32];while(!cancel.IsCancellationRequested){await ssl.ReadExactlyAsync(packet,cancel.Token);await ssl.WriteAsync(packet,cancel.Token);}
                    }catch(Exception e)when(e is IOException or AuthenticationException or OperationCanceledException){}
                }
            }catch(OperationCanceledException){}finally{tcp.Stop();}
        }
        async Task Udp()
        {
            using var aes=new AesGcm(key,16);var plain=new byte[32];var last=new Dictionary<string,int>();
            try {while(!cancel.IsCancellationRequested){var packet=await udp.ReceiveAsync(cancel.Token);var bytes=packet.Buffer;
                    if(bytes.Length!=60)continue;
                    try {aes.Decrypt(bytes.AsSpan(0,12),bytes.AsSpan(12,32),bytes.AsSpan(44,16),plain);}catch(CryptographicException){continue;}
                    var seq=BinaryPrimitives.ReadInt32BigEndian(plain);var peer=packet.RemoteEndPoint.ToString();
                    if(last.TryGetValue(peer,out var previous)&&seq<=previous)continue;last[peer]=seq;
                    await udp.SendAsync(bytes,packet.RemoteEndPoint,cancel.Token);
                }
            }catch(OperationCanceledException){}
        }
        try{await Task.WhenAll(Tcp(),Udp());}finally{CryptographicOperations.ZeroMemory(key);}
    }
}
