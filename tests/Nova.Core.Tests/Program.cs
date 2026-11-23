using Nova.Core;

var failures = 0;
var passed = 0;
void Test(string name, Action run)
{
    try { run(); passed++; Console.WriteLine($"PASS {name}"); }
    catch (Exception e) { failures++; Console.WriteLine($"FAIL {name}: {e.Message}"); }
}
void Equal<T>(T expected, T actual)
{
    if (!EqualityComparer<T>.Default.Equals(expected, actual)) throw new Exception($"Expected {expected}, got {actual}");
}
Test("disarmed presses produce no OS input", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Press("a", "key:87"); Equal(0, b.Events.Count);
});
Test("press and release reach backend", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Release("a");
    Equal("key:87:True,key:87:False", string.Join(',', b.Events));
});
Test("duplicate press is idempotent", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("a", "key:87"); Equal(1,b.Events.Count);
});
Test("two controls can own one action", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("b", "key:87"); e.Release("a");
    Equal(1,b.Events.Count); e.Release("b"); Equal(2,b.Events.Count);
});
Test("remapping held control releases previous action", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("a", "key:83");
    Equal("key:87:True,key:87:False,key:83:True",string.Join(',',b.Events));
});
Test("emergency stop releases everything and disarms", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Arm(true); e.Press("a", "key:87"); e.Press("b", "mouse:left"); e.Arm(false);
    Equal(4,b.Events.Count); Equal(0,e.HeldCount); Equal(false,e.Armed); e.Press("a","key:87"); Equal(4,b.Events.Count);
});
Test("unknown release is harmless", () => {
    var e = new InputEngine(new Recording()); e.Release("missing"); Equal(0,e.HeldCount);
});
Test("mouse is suppressed while disarmed", () => {
    var b = new Recording(); var e = new InputEngine(b); e.Move(4,5); e.Scroll(120); Equal(0,b.Events.Count);
});
Console.WriteLine($"RESULT {passed} passed; {failures} failed");
return failures == 0 ? 0 : 1;

sealed class Recording : IInputBackend
{
    public List<string> Events { get; } = [];
    public void Set(string action, bool down) => Events.Add($"{action}:{down}");
    public void Move(int dx,int dy) => Events.Add($"move:{dx}:{dy}");
    public void Scroll(int amount) => Events.Add($"scroll:{amount}");
}
