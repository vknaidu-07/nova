using System.Text.Json;

namespace Nova.Core;

/// <summary>Allowlisted support summary, with no arbitrary log strings or identifiers.</summary>
public sealed record DiagnosticSummary(string AppVersion, int ReleaseCode, bool Connected, bool InputEnabled, bool GamepadAvailable, OutputMode Output)
{
    public string ToJson()
    {
        if (string.IsNullOrWhiteSpace(AppVersion) || AppVersion.Length > 80 || AppVersion.Any(c => !char.IsAsciiLetterOrDigit(c) && c is not ('.' or '+' or '-')) || ReleaseCode <= 0 || !Enum.IsDefined(Output))
            throw new ArgumentException("Invalid diagnostic summary");
        return JsonSerializer.Serialize(new
        {
            schemaVersion = 1, platform = "windows", appVersion = AppVersion, releaseCode = ReleaseCode,
            windowsVersion = Environment.OSVersion.Version.ToString(), architecture = System.Runtime.InteropServices.RuntimeInformation.OSArchitecture.ToString(),
            connected = Connected, inputEnabled = InputEnabled, gamepadProviderAvailable = GamepadAvailable,
            output = Output == OutputMode.Gamepad ? "gamepad" : "keyboardMouse"
        }, new JsonSerializerOptions { WriteIndented = true });
    }
}
