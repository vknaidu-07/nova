namespace Nova.Core;

public interface IInputBackend
{
    void Set(string action, bool down);
    void Move(int dx, int dy);
    void Scroll(int amount);
}

public sealed class InputEngine
{
    private readonly IInputBackend backend;
    private readonly IGamepadBackend? gamepad;
    private bool padConnected;
    private readonly Dictionary<string, string> controls = [];
    private readonly Dictionary<string, int> owners = [];
    private readonly object gate = new();
    public InputEngine(IInputBackend backend, IGamepadBackend? gamepad = null) { this.backend = backend; this.gamepad = gamepad; }
    public bool GamepadAvailable => gamepad?.Available == true;
    public OutputMode Output { get; private set; }
    public void SelectOutput(OutputMode mode)
    {
        lock (gate)
        {
            if (!Enum.IsDefined(mode) || (mode == OutputMode.Gamepad && !GamepadAvailable)) throw new InvalidOperationException("Gamepad provider unavailable");
            Arm(false); Output = mode;
        }
    }
    public bool Armed { get; private set; }
    public int HeldCount { get { lock (gate) return controls.Count; } }
    public void Arm(bool armed)
    {
        lock (gate)
        {
            Armed = false;
            try { ReleaseAll(); }
            finally { if (padConnected) { gamepad!.Disconnect(); padConnected = false; } }
            if (armed && Output == OutputMode.Gamepad)
            {
                if (!GamepadAvailable) throw new InvalidOperationException("Gamepad provider unavailable");
                padConnected = true; // Cleanup even if Connect partially succeeds.
                try { gamepad!.Connect(); gamepad.Submit(default); }
                catch { try { gamepad!.Disconnect(); padConnected = false; } catch { } throw; }
            }
            Armed = armed;
        }
    }
    public void Press(string control, string action)
    {
        lock (gate)
        {
            if (!Armed || Output != OutputMode.KeyboardMouse) return;
            if (!Actions.Valid(action) || string.IsNullOrWhiteSpace(control) || control.Length > 64) throw new ArgumentException("Invalid binding");
            if (controls.TryGetValue(control, out var old)) { if (old == action) return; Release(control); }
            if (controls.Count >= 64) throw new InvalidOperationException("Too many held controls");
            // Track before calling the backend: a partially successful injection still needs cleanup.
            controls[control] = action;
            owners.TryGetValue(action, out var count); owners[action] = count + 1;
            try { if (count == 0) backend.Set(action, true); }
            catch { Armed = false; ReleaseAll(); throw; }
        }
    }
    public void Release(string control)
    {
        lock (gate)
        {
            if (!controls.TryGetValue(control, out var action)) return;
            if (owners[action] == 1) { backend.Set(action, false); owners.Remove(action); }
            else owners[action]--;
            controls.Remove(control);
        }
    }
    public void ReleaseAll()
    {
        lock (gate)
        {
            List<Exception> errors = [];
            if (padConnected) { try { gamepad!.Submit(default); } catch (Exception e) { errors.Add(e); } }
            foreach (var action in owners.Keys.ToArray())
            {
                try { backend.Set(action, false); owners.Remove(action); }
                catch (Exception e) { errors.Add(e); }
            }
            foreach (var control in controls.Where(x => !owners.ContainsKey(x.Value)).Select(x => x.Key).ToArray()) controls.Remove(control);
            if (errors.Count > 0) { Armed = false; throw new AggregateException("Input release failed; retry emergency stop", errors); }
        }
    }
    public void Move(int dx, int dy) { lock (gate) { if (Armed && Output == OutputMode.KeyboardMouse) backend.Move(dx, dy); } }
    public void Scroll(int amount) { lock (gate) { if (Armed && Output == OutputMode.KeyboardMouse) backend.Scroll(amount); } }
    public void Gamepad(GamepadState state)
    {
        lock (gate)
        {
            state.Validate();
            if (!Armed || Output != OutputMode.Gamepad || !padConnected) return;
            try { gamepad!.Submit(state); }
            catch { Arm(false); throw; }
        }
    }
}

public static class Actions
{
    public static bool Valid(string? action) => action is "mouse:left" or "mouse:right" or "mouse:middle"
        || (action?.StartsWith("key:", StringComparison.Ordinal) == true && int.TryParse(action.AsSpan(4), out var key) && key is >= 8 and <= 254);
}
