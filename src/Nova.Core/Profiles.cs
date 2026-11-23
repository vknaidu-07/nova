using System.Text;
using System.Text.Json;

namespace Nova.Core;

public sealed record Control(string Id, string Label, string Action, float X, float Y, float W = .12f, float H = .22f, float Opacity = .85f, string Shape = "rounded", string Kind = "button");
public sealed record Layer(string Id, string Name, IReadOnlyList<Control> Controls);
public sealed record Profile(int Version, string Id, string Name, string Executable, IReadOnlyList<Layer> Layers)
{
    public Profile Validate()
    {
        if (Version != 1 || string.IsNullOrWhiteSpace(Id) || Id.Length > 64 || string.IsNullOrWhiteSpace(Name) || Name.Length > 80 || Executable is null || Executable.Length > 1024 || Layers is null || Layers.Count is < 1 or > 16) throw new FormatException("Invalid profile header");
        if (Layers.Select(l => l?.Id).Distinct().Count() != Layers.Count) throw new FormatException("Duplicate layer IDs");
        foreach (var l in Layers)
        {
            if (l is null || string.IsNullOrWhiteSpace(l.Id) || l.Id.Length > 64 || string.IsNullOrWhiteSpace(l.Name) || l.Name.Length > 80 || l.Controls is null || l.Controls.Count is < 1 or > 64) throw new FormatException("Invalid layer");
            if (l.Controls.Select(c => c?.Id).Distinct().Count() != l.Controls.Count) throw new FormatException("Duplicate control IDs");
            foreach (var c in l.Controls)
            {
                if (c is null || string.IsNullOrWhiteSpace(c.Id) || c.Id.Length > 64 || c.Label is null || c.Label.Length > 40 || !Actions.Valid(c.Action)) throw new FormatException("Invalid control");
                if (c.Shape is not ("rounded" or "circle") || c.Kind is not ("button" or "moveStick" or "lookStick" or "trackpad")) throw new FormatException("Invalid control style");
                if (!new[] { c.X, c.Y, c.W, c.H, c.Opacity }.All(float.IsFinite) || c.X < 0 || c.Y < 0 || c.W is < .04f or > 1 || c.H is < .04f or > 1 || c.X + c.W > 1.0001f || c.Y + c.H > 1.0001f || c.Opacity is < .1f or > 1) throw new FormatException("Control outside bounds");
            }
        }
        return this;
    }
    public static Profile Default => new(1, "default", "Keyboard + mouse", "", [
        new Layer("combat","On foot",[
            new("forward","W","key:87",.12f,.08f),new("left","A","key:65",.01f,.34f),new("back","S","key:83",.12f,.60f),new("right","D","key:68",.23f,.34f),
            new("jump","JUMP","key:32",.70f,.64f,.15f),new("fire","FIRE","mouse:left",.83f,.20f,.15f,.30f),new("aim","AIM","mouse:right",.68f,.10f),new("use","USE","key:69",.83f,.60f)]),
        new Layer("drive","Driving",[new("forward","GAS","key:87",.12f,.08f),new("left","LEFT","key:65",.01f,.34f),new("back","BRAKE","key:83",.12f,.60f),new("right","RIGHT","key:68",.23f,.34f),new("handbrake","HANDBRAKE","key:32",.70f,.64f,.25f),new("exit","EXIT","key:70",.83f,.20f,.15f,.30f)])]);
}
public static class ProfileJson
{
    private static readonly JsonSerializerOptions Options = new() { PropertyNamingPolicy = JsonNamingPolicy.CamelCase, WriteIndented = true, MaxDepth = 12 };
    public static string Encode(Profile profile) => JsonSerializer.Serialize(profile.Validate(), Options);
    public static Profile Decode(string json)
    {
        if (Encoding.UTF8.GetByteCount(json) > 262144) throw new FormatException("Profile exceeds 256 KiB");
        try { return (JsonSerializer.Deserialize<Profile>(json, Options) ?? throw new FormatException("Empty profile")).Validate(); }
        catch (JsonException e) { throw new FormatException("Invalid profile JSON", e); }
    }
}
