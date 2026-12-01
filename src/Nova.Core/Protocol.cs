using System.Text;
using System.Text.Json;

namespace Nova.Core;

public sealed record InputMessage(int V, long Seq, string Type, string Session = "", string Control = "", string Action = "", int Dx = 0, int Dy = 0, int Amount = 0, GamepadState? Pad = null);

public static class Protocol
{
    public const int MaxBytes = 4096;
    public static InputMessage Parse(ReadOnlySpan<byte> data)
    {
        if (data.Length == 0 || data.Length > MaxBytes) throw new FormatException("Message size");
        return Parse(data.ToArray().AsMemory());
    }
    public static InputMessage Parse(byte[] data) => Parse(data.AsMemory());
    public static InputMessage Parse(ReadOnlyMemory<byte> data)
    {
        if (data.Length == 0 || data.Length > MaxBytes) throw new FormatException("Message size");
        try
        {
            using var doc = JsonDocument.Parse(data, new JsonDocumentOptions { MaxDepth = 8 });
            var root = doc.RootElement;
            if (root.ValueKind != JsonValueKind.Object) throw new FormatException("Object required");
            var names = new HashSet<string>();
            foreach (var p in root.EnumerateObject()) if (!names.Add(p.Name)) throw new FormatException("Duplicate field");
            var v = root.GetProperty("v").GetInt32(); var seq = root.GetProperty("seq").GetInt64(); var type = root.GetProperty("type").GetString();
            if (v != 1 || seq < 1 || seq > 9_007_199_254_740_991) throw new FormatException("Version or sequence");
            string S(string key) => root.TryGetProperty(key, out var p) ? p.GetString() ?? "" : "";
            int N(string key) => root.TryGetProperty(key, out var p) ? p.GetInt32() : 0;
            var m = new InputMessage(v, seq, type ?? "", S("session"), S("control"), S("action"), N("dx"), N("dy"), N("amount"));
            if (m.Session.Length is < 1 or > 64 || m.Control.Length > 64) throw new FormatException("Field length");
            if (m.Type is "press" && (string.IsNullOrWhiteSpace(m.Control) || !Actions.Valid(m.Action))) throw new FormatException("Invalid press");
            if (m.Type is "release" && string.IsNullOrWhiteSpace(m.Control)) throw new FormatException("Invalid release");
            if (m.Type == "gamepad")
            {
                string[] fields = ["v", "seq", "type", "session", "buttons", "lx", "ly", "rx", "ry", "lt", "rt"];
                if (names.Count != fields.Length || fields.Any(f => !names.Contains(f))) throw new FormatException("Gamepad fields");
                m = m with { Pad = new GamepadState(N("buttons"), N("lx"), N("ly"), N("rx"), N("ry"), N("lt"), N("rt")).Validate() };
            }
            if (m.Type is not ("press" or "release" or "move" or "scroll" or "heartbeat" or "reset" or "gamepad")) throw new FormatException("Unknown type");
            if (m.Dx is < -2000 or > 2000 || m.Dy is < -2000 or > 2000 || m.Amount is < -1200 or > 1200) throw new FormatException("Range");
            return m;
        }
        catch (Exception e) when (e is JsonException or InvalidOperationException or KeyNotFoundException or OverflowException)
        { throw new FormatException("Invalid message", e); }
    }
    public static InputMessage Parse(string json) => Parse(Encoding.UTF8.GetBytes(json));
}
