using System.Security.Cryptography;
using System.Text;

namespace Nova.Host;

public sealed class PairingGate
{
    private readonly object gate = new();
    private string code = "";
    private DateTimeOffset expires;
    private int attempts;
    public bool IsOpen(DateTimeOffset now) { lock (gate) return code.Length > 0 && now < expires && attempts < 5; }
    public void Close() { lock (gate) code = ""; }
    public string Open(DateTimeOffset now)
    {
        lock (gate) { code = RandomNumberGenerator.GetInt32(10000000, 100000000).ToString(); expires = now.AddMinutes(2); attempts = 0; return code; }
    }
    public bool Consume(string? candidate, DateTimeOffset now)
    {
        lock (gate)
        {
            if (code.Length == 0 || now >= expires || attempts >= 5) return false;
            attempts++;
            if (candidate is null || candidate.Length != 8 || !CryptographicOperations.FixedTimeEquals(Encoding.ASCII.GetBytes(code), Encoding.ASCII.GetBytes(candidate))) return false;
            code = ""; return true;
        }
    }
}
