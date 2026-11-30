using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace Nova.Host;

public sealed record TrustedDevice(string Id, string ClientId, string Name, string TokenHash);
public sealed record TrustGrant(string Id, string Token);

// The host stores only a digest. Persistence is supplied by the Windows app;
// the packet/input loop does not read disk or perform credential checks.
public sealed class TrustedDevices
{
    private readonly object gate = new();
    private readonly Action<byte[]> persist;
    private List<TrustedDevice> devices;
    public TrustedDevices(byte[]? saved = null, Action<byte[]>? persist = null)
    {
        this.persist = persist ?? (_ => { });
        if (saved is { Length: > 65536 }) throw new FormatException("Trusted device file too large");
        devices = saved is null ? [] : JsonSerializer.Deserialize<List<TrustedDevice>>(saved) ?? throw new FormatException("Trusted device file invalid");
        if (devices.Count > 32 || devices.Any(d => !IsId(d.Id) || !IsId(d.ClientId) || !IsToken(d.TokenHash) || !ValidName(d.Name)) || devices.Select(d => d.Id).Distinct().Count() != devices.Count)
            throw new FormatException("Trusted device file invalid");
    }
    public IReadOnlyList<TrustedDevice> List() { lock (gate) return devices.ToArray(); }
    public TrustGrant Grant(string clientId, string name)
    {
        if (!IsId(clientId) || !ValidName(name)) throw new FormatException("Invalid remembered phone");
        lock (gate)
        {
            var next = devices.Where(d => d.ClientId != clientId).ToList();
            if (next.Count >= 32) throw new FormatException("Forget a phone before remembering another");
            var token = Convert.ToHexString(RandomNumberGenerator.GetBytes(32));
            var id = Guid.NewGuid().ToString("N");
            next.Add(new(id, clientId, name, Hash(token)));
            Save(next);
            return new(id, token);
        }
    }
    public bool Validate(string? id, string? token, string? clientId)
    {
        if (!IsId(id) || !IsId(clientId) || !IsToken(token)) return false;
        lock (gate)
        {
            var device = devices.FirstOrDefault(d => d.Id == id && d.ClientId == clientId);
            return device is not null && CryptographicOperations.FixedTimeEquals(Convert.FromHexString(device.TokenHash), Convert.FromHexString(Hash(token!)));
        }
    }
    public void ForgetAll() { lock (gate) Save([]); }
    private void Save(List<TrustedDevice> next) { persist(JsonSerializer.SerializeToUtf8Bytes(next)); devices = next; }
    private static string Hash(string token) => Convert.ToHexString(SHA256.HashData(Encoding.ASCII.GetBytes(token.ToUpperInvariant())));
    public static bool IsId(string? value) => value is { Length: 32 } && value.All(c => c is >= '0' and <= '9' or >= 'a' and <= 'f');
    public static bool IsToken(string? value) => value is { Length: 64 } && value.All(Uri.IsHexDigit);
    public static bool ValidName(string? value) => !string.IsNullOrWhiteSpace(value) && value.Length <= 64 && !value.Any(char.IsControl);
}
