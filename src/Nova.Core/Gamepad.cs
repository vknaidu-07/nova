namespace Nova.Core;

public enum OutputMode { KeyboardMouse, Gamepad }

/// <summary>Absolute Xbox-compatible state. Positive Y points up; triggers are independent.</summary>
public readonly record struct GamepadState(int Buttons = 0, int Lx = 0, int Ly = 0, int Rx = 0, int Ry = 0, int Lt = 0, int Rt = 0)
{
    public const int ButtonMask = 0xF3FF; // D-pad, menu/view, thumbs, shoulders, A/B/X/Y. No reserved/guide bits.
    public GamepadState Validate()
    {
        if (Buttons < 0 || (Buttons & ~ButtonMask) != 0 || Lx is < -32768 or > 32767 || Ly is < -32768 or > 32767
            || Rx is < -32768 or > 32767 || Ry is < -32768 or > 32767 || Lt is < 0 or > 255 || Rt is < 0 or > 255)
            throw new FormatException("Gamepad range");
        return this;
    }
}

/// <summary>A separately reviewed Windows provider. No implementation may install drivers implicitly.</summary>
public interface IGamepadBackend
{
    bool Available { get; }
    void Connect();
    void Submit(GamepadState state);
    void Disconnect();
}
