using System.Runtime.InteropServices;
using System.Diagnostics;
using Nova.Core;
using Nova.Gamepad.Windows;

internal static class GamepadQa
{
    public static async Task RunParentLossAsync()
    {
        var root=Path.GetFullPath(".");var marker=Path.Combine(root,"artifacts/gamepad-trial/loss-"+Guid.NewGuid().ToString("N")+".ready");
        var start=new ProcessStartInfo(Path.Combine(root,".tools/dotnet/dotnet.exe")){UseShellExecute=false,CreateNoWindow=true,WorkingDirectory=root};
        start.ArgumentList.Add(typeof(GamepadQa).Assembly.Location);start.ArgumentList.Add("--xbox-loss-child");start.ArgumentList.Add(marker);
        using var child=Process.Start(start)??throw new IOException("Parent-loss child did not start");
        var deadline=Environment.TickCount64+60000;
        try
        {
            while(!File.Exists(marker)&&!child.HasExited&&Environment.TickCount64<deadline)await Task.Delay(100);
            if(!File.Exists(marker))throw new TimeoutException("Parent-loss test helper did not become ready");
            var slot=int.Parse(File.ReadAllText(marker));
            if(Read((uint)slot,out var held)!=0||held.Pad.Buttons!=4096)throw new Exception("Held test state was not observed");
            child.Kill();await child.WaitForExitAsync();
            await Until(()=>Read((uint)slot,out _)!=0);
            Console.WriteLine("PASS abrupt unprivileged parent loss removes the real held XInput controller");
        }
        finally{if(!child.HasExited){child.Kill();await child.WaitForExitAsync();}if(File.Exists(marker))File.Delete(marker);}
    }
    public static async Task RunLossChildAsync(string marker)
    {
        if(Enumerable.Range(0,4).Any(i=>Read((uint)i,out _)==0))throw new InvalidOperationException("Another XInput controller is present");
        var root=Path.GetFullPath(".");await using var service=new GamepadService();
        await service.StartAsync(new(Path.Combine(root,".tools/dotnet/dotnet.exe"),Path.Combine(root,"tools/Nova.Gamepad.Helper/bin/Release/net10.0-windows/Nova.Gamepad.Helper.dll")));
        service.Connect();service.Submit(new(4096,Lx:16000));var slot=-1;
        await Until(()=>{for(var i=0;i<4;i++)if(Read((uint)i,out var state)==0&&state.Pad.Buttons==4096){slot=i;return true;}return false;});
        File.WriteAllText(marker,slot.ToString(System.Globalization.CultureInfo.InvariantCulture));await Task.Delay(Timeout.Infinite);
    }
    public static async Task RunRealAsync()
    {
        if(Enumerable.Range(0,4).Any(i=>Read((uint)i,out _)==0))throw new InvalidOperationException("Close other XInput controllers before this isolated check");
        var root=Path.GetFullPath(".");
        await using var service=new GamepadService();
        await service.StartAsync(new(Path.Combine(root,".tools/dotnet/dotnet.exe"),Path.Combine(root,"tools/Nova.Gamepad.Helper/bin/Release/net10.0-windows/Nova.Gamepad.Helper.dll")));
        var slot=-1;await Until(()=>{var slots=Enumerable.Range(0,4).Where(i=>Read((uint)i,out _)==0).ToArray();if(slots.Length==1){slot=slots[0];return true;}return false;});
        service.Connect();service.Submit(new(4097,16000,-8000,-12000,24000,60,200));
        await Until(()=>Read((uint)slot,out var state)==0 && state.Pad.Buttons==4097 && Math.Abs(state.Pad.Lx-16000)<160 && Math.Abs(state.Pad.Ry-24000)<160 && Math.Abs(state.Pad.Lt-60)<2 && Math.Abs(state.Pad.Rt-200)<2);
        service.Disconnect();await Until(()=>Read((uint)slot,out var state)==0 && state.Pad.Buttons==0 && state.Pad.Lx==0 && state.Pad.Ry==0 && state.Pad.Lt==0 && state.Pad.Rt==0);
        await service.StopAsync();await Until(()=>Read((uint)slot,out _)!=0);
        Console.WriteLine("PASS unprivileged caller → verified elevated helper → real XInput sticks/triggers/buttons, disarm neutral and stop removal");
    }
    private static async Task Until(Func<bool> condition){for(var i=0;i<200;i++){if(condition())return;await Task.Delay(25);}throw new TimeoutException("XInput helper check timed out");}
    [StructLayout(LayoutKind.Sequential)] private struct Pad {public ushort Buttons;public byte Lt,Rt;public short Lx,Ly,Rx,Ry;}
    [StructLayout(LayoutKind.Sequential)] private struct State {public uint Packet;public Pad Pad;}
    [DllImport("xinput1_4.dll",EntryPoint="XInputGetState")] private static extern uint Read(uint slot,out State state);
}
