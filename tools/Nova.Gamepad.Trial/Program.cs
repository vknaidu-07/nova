using System.Diagnostics;
using System.Runtime.CompilerServices;
using System.Runtime.InteropServices;
using System.Security.Principal;
using HIDMaestro;
using Nova.Core;
using Nova.Gamepad.Trial;

// Default mode is pure explanation. Only the named trial flags can enter SDK code.
if (args.Length == 0 || args is ["--review"])
{
    Console.WriteLine("NOVA private gamepad trial — not part of the public installer");
    Console.WriteLine("Pinned HIDMaestro v2.4.2; UMDF2 Xbox 360 profile; no network listener.");
    Console.WriteLine("This isolated trial targets Windows 11 x64 build 26100 or later.");
    Console.WriteLine("--install-and-check: administrator-only. Installs the SDK's drivers and machine-local signing certificate, creates a temporary controller, sends test states, checks XInput and removes that controller.");
    Console.WriteLine("--check-installed: administrator-only. Requires the driver to be installed already. The SDK may stage/repair its own driver package when creating a device.");
    Console.WriteLine("Close games before either trial. No trial or installation has run in --review mode.");
    return 0;
}
if (args is not ["--install-and-check"] && args is not ["--check-installed"]) {Console.Error.WriteLine("Use --review first.");return 2;}
var sdkPath=Path.Combine(AppContext.BaseDirectory,"HIDMaestro.Core.dll");
if(!File.Exists(sdkPath) || Convert.ToHexString(System.Security.Cryptography.SHA256.HashData(File.ReadAllBytes(sdkPath)))!="AD4CA788F37A29CC4EF23E4D43E71F7352712CF7593AFEEE69580C2EAD6072B0")
{Console.Error.WriteLine("Pinned SDK hash check failed before trial activation.");return 7;}
try {return RunTrial(args[0] == "--install-and-check");}
catch(Exception error){Console.Error.WriteLine("Trial stopped: "+error.GetType().Name+" — "+error.Message);return 1;}

[MethodImpl(MethodImplOptions.NoInlining)]
static int RunTrial(bool install)
{
    if(RuntimeInformation.OSArchitecture!=Architecture.X64 || Environment.OSVersion.Version.Build<26100){Console.Error.WriteLine("The reviewed trial requires Windows 11 x64 build 26100 or later.");return 6;}
    using var identity=WindowsIdentity.GetCurrent();
    if(!new WindowsPrincipal(identity).IsInRole(WindowsBuiltInRole.Administrator)) {Console.Error.WriteLine("The private trial requires a deliberate elevated launch. NOVA will not elevate itself.");return 3;}
    // Refuse existing XInput devices: never mistake the user's controller for ours.
    if(Enumerable.Range(0,4).Any(i=>Native.Read((uint)i,out _)==0)) {Console.Error.WriteLine("Disconnect physical/other virtual XInput controllers before this isolated trial.");return 4;}
    using var context=new HMContext(HMBackend.Umdf2);
    if(install)context.InstallDriver();
    if(!context.IsDriverInstalled) {Console.Error.WriteLine("Reviewed driver is not installed. No controller was created.");return 5;}
    var backend=new HidMaestroBackend(context);
    var results=new List<string>();
    int slot=-1;
    try
    {
        backend.Connect();
        Wait(()=> {var found=Enumerable.Range(0,4).Where(i=>Native.Read((uint)i,out _)==0).ToArray();if(found.Length==1){slot=found[0];return true;}return false;},"one new XInput controller");
        void Check(GamepadState expected,string name)
        {
            backend.Submit(expected);
            Wait(()=>Native.Read((uint)slot,out var actual)==0 && actual.Pad.Buttons==expected.Buttons
                && Math.Abs(actual.Pad.Lx-expected.Lx)<=160 && Math.Abs(actual.Pad.Ly-expected.Ly)<=160
                && Math.Abs(actual.Pad.Rx-expected.Rx)<=160 && Math.Abs(actual.Pad.Ry-expected.Ry)<=160
                && Math.Abs(actual.Pad.Lt-expected.Lt)<=2 && Math.Abs(actual.Pad.Rt-expected.Rt)<=2,name);
            results.Add(name);Console.WriteLine("PASS "+name);
        }
        Check(default,"neutral state");
        Check(new(Lx:16000,Ly:-8000,Rx:-12000,Ry:24000,Lt:60,Rt:200),"independent sticks and triggers");
        Check(new(Buttons:4097,Lx:-32768,Rx:32767),"face button, D-pad and full stick range");
        Check(default,"reset releases every button and axis");
    }
    catch(Exception error) {Console.Error.WriteLine("Trial failed: "+error.GetType().Name+" — "+error.Message);return 1;}
    finally {backend.Disconnect();}
    Wait(()=>Native.Read((uint)slot,out _)!=0,"controller removal");
    results.Add("controller removal");
    Directory.CreateDirectory("artifacts/gamepad-trial");
    File.WriteAllText("artifacts/gamepad-trial/trial-report.json",System.Text.Json.JsonSerializer.Serialize(new {provider="HIDMaestro",version="2.4.2",results},new System.Text.Json.JsonSerializerOptions{WriteIndented=true}));
    Console.WriteLine("PASS controller removed. Driver/certificate remain installed; use the reviewed removal guide if you want to undo that installation.");
    return 0;
}
static void Wait(Func<bool> condition,string name)
{
    var watch=Stopwatch.StartNew();
    while(watch.Elapsed<TimeSpan.FromSeconds(10)){if(condition())return;Thread.Sleep(20);}
    throw new TimeoutException("XInput did not confirm "+name);
}
static class Native
{
    [StructLayout(LayoutKind.Sequential)] internal struct PadState {public ushort Buttons;public byte Lt,Rt;public short Lx,Ly,Rx,Ry;}
    [StructLayout(LayoutKind.Sequential)] internal struct State {public uint Packet;public PadState Pad;}
    [DllImport("xinput1_4.dll",EntryPoint="XInputGetState")] internal static extern uint Read(uint index,out State state);
}
