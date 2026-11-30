using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using Nova.Host;

namespace Nova.Desktop;

internal sealed class ConnectionVault
{
    private readonly string directory;
    internal ConnectionVault(string? directory = null) => this.directory = directory ?? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "NOVA", "connection");
    internal X509Certificate2 LoadIdentity()
    {
        var path = Path.Combine(directory, "identity.bin");
        if (!File.Exists(path))
        {
            using var generated = ControllerHost.CreateCertificate();
            var exported = generated.Export(X509ContentType.Pfx);
            try { Write("identity.bin", exported); } finally { CryptographicOperations.ZeroMemory(exported); }
        }
        var pfx = Read("identity.bin")!;
        try
        {
            var certificate = X509CertificateLoader.LoadPkcs12(pfx, null, X509KeyStorageFlags.DefaultKeySet);
            if (!certificate.HasPrivateKey || certificate.NotAfter.ToUniversalTime() <= DateTime.UtcNow) { certificate.Dispose(); throw new CryptographicException("NOVA's saved PC identity expired. Reset saved connections to pair again."); }
            return certificate;
        }
        finally { CryptographicOperations.ZeroMemory(pfx); }
    }
    internal TrustedDevices LoadDevices() => new(Read("phones.bin"), data => Write("phones.bin", data));
    internal void Reset()
    {
        // Fixed, app-owned files only. Layout storage is separate.
        foreach (var name in new[] { "phones.bin", "identity.bin", "phones.bin.tmp", "identity.bin.tmp" })
            File.Delete(Path.Combine(directory, name));
    }
    private byte[]? Read(string name)
    {
        var path = Path.Combine(directory, name);
        if (!File.Exists(path)) return null;
        if (new FileInfo(path).Length > 131072) throw new FormatException("Saved connection file too large");
        return ProtectedData.Unprotect(File.ReadAllBytes(path), null, DataProtectionScope.CurrentUser);
    }
    private void Write(string name, byte[] bytes)
    {
        Directory.CreateDirectory(directory);
        var path = Path.Combine(directory, name);
        var temp = path + ".tmp";
        File.WriteAllBytes(temp, ProtectedData.Protect(bytes, null, DataProtectionScope.CurrentUser));
        File.Move(temp, path, true);
    }
}
