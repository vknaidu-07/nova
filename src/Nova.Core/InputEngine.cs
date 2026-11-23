namespace Nova.Core;

public interface IInputBackend
{
    void Set(string action, bool down);
    void Move(int dx, int dy);
    void Scroll(int amount);
}

public sealed class InputEngine
{
    public InputEngine(IInputBackend backend) => ArgumentNullException.ThrowIfNull(backend);
    public bool Armed { get; private set; }
    public int HeldCount => 0;
    public void Arm(bool armed) => Armed = armed;
    public void Press(string control, string action) => throw new NotImplementedException();
    public void Release(string control) => throw new NotImplementedException();
    public void ReleaseAll() => throw new NotImplementedException();
    public void Move(int dx, int dy) => throw new NotImplementedException();
    public void Scroll(int amount) => throw new NotImplementedException();
}
