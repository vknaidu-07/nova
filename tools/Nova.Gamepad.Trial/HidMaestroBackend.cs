using HIDMaestro;
using Nova.Core;

namespace Nova.Gamepad.Trial;

/// <summary>Private trial adapter, never loaded by the normal network receiver.</summary>
internal sealed class HidMaestroBackend(HMContext context) : IGamepadBackend
{
    private HMController? controller;
    private HMGamepadState report = new() { Axes = [] };
    private static readonly (int Bit, HMButton Button)[] ButtonMap = [(4096,HMButton.A),(8192,HMButton.B),(16384,HMButton.X),(32768,HMButton.Y),
        (256,HMButton.LeftBumper),(512,HMButton.RightBumper),(32,HMButton.Back),(16,HMButton.Start),(64,HMButton.LeftStick),(128,HMButton.RightStick)];
    public bool Available => context.IsDriverInstalled;
    public void Connect()
    {
        if (controller != null) throw new InvalidOperationException("Trial pad already connected");
        if (!Available) throw new InvalidOperationException("Install the reviewed trial driver explicitly first");
        context.LoadDefaultProfiles();
        var profile = context.GetProfile("xbox-360-wired") ?? throw new InvalidOperationException("Pinned Xbox profile is missing");
        controller = context.CreateController(profile, "nova-private-trial-pad", HMBackend.Umdf2);
        Submit(default);
    }
    public void Submit(GamepadState state)
    {
        state.Validate();
        if (controller == null) throw new InvalidOperationException("Trial pad is disconnected");
        static float Centered(int value) => value < 0 ? .5f + value / 65536f : .5f + value / 65534f;
        report.Axes![HMAxis.X] = Centered(state.Lx); report.Axes[HMAxis.Y] = 1 - Centered(state.Ly);
        report.Axes[HMAxis.Rx] = Centered(state.Rx); report.Axes[HMAxis.Ry] = 1 - Centered(state.Ry);
        report.Axes[HMAxis.Vx] = state.Lt / 255f; report.Axes[HMAxis.Vy] = state.Rt / 255f;
        report.Buttons = HMButton.None;
        foreach (var (bit,button) in ButtonMap) if ((state.Buttons & bit) != 0) report.Buttons |= button;
        var horizontal = ((state.Buttons & 8) != 0 ? 1 : 0) - ((state.Buttons & 4) != 0 ? 1 : 0);
        var vertical = ((state.Buttons & 2) != 0 ? 1 : 0) - ((state.Buttons & 1) != 0 ? 1 : 0);
        report.Hat = (horizontal,vertical) switch {
            (0,-1)=>HMHat.North,(1,-1)=>HMHat.NorthEast,(1,0)=>HMHat.East,(1,1)=>HMHat.SouthEast,
            (0,1)=>HMHat.South,(-1,1)=>HMHat.SouthWest,(-1,0)=>HMHat.West,(-1,-1)=>HMHat.NorthWest,_=>HMHat.None };
        controller.SubmitState(in report);
    }
    public void Disconnect()
    {
        var current=controller;
        if(current==null)return;
        try { Submit(default); }
        finally { try {current.Dispose();} finally {controller=null;} }
    }
}
