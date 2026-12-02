using System.IO.Pipes;
using Nova.Core;
using Nova.Gamepad.Windows;

internal static class BridgeChecks
{
    public static async Task RunAsync()
    {
        var fixture=new PadFrame(PadOperation.State,3,Environment.TickCount64,new(4097,-32768,32767,12000,-16000,60,200));
        if(GamepadBridgeProtocol.Decode(GamepadBridgeProtocol.Encode(fixture))!=fixture)throw new Exception("Bridge state changed");
        foreach(var change in new Action<byte[]>[]{b=>b[0]=0,b=>b[5]=1,b=>b[4]=88,b=>b[25]=255,b=>b[36]=1}){
            var bytes=GamepadBridgeProtocol.Encode(fixture);change(bytes);var rejected=false;
            try{GamepadBridgeProtocol.Decode(bytes);}catch(FormatException){rejected=true;}if(!rejected)throw new Exception("Malformed bridge frame accepted");
        }
        Console.WriteLine("PASS bridge retains full analog state and rejects reserved/malformed frames");
        foreach(var fault in new[]{"replay","stale","silence","disconnect"})
        {
            await Scenario(fault);
        }
    }
    private static async Task Scenario(string fault)
    {
        var name="nova-gamepad-"+Guid.NewGuid().ToString("N");using var server=PipePeer.CreateServer(name);
        using var client=new NamedPipeClientStream(".",name,PipeDirection.InOut,PipeOptions.Asynchronous);
        var connecting=client.ConnectAsync();await server.WaitForConnectionAsync();await connecting;
        var mismatch=false;try{PipePeer.Verify(server,Environment.ProcessId+100000,true);}catch(UnauthorizedAccessException){mismatch=true;}
        if(!mismatch)throw new Exception("Wrong pipe peer accepted");
        var backend=new Pad();var session=HelperSession.RunAsync(server,()=>backend);
        async Task Write(PadOperation op,long seq,long? time=null){await client.WriteAsync(GamepadBridgeProtocol.Encode(new(op,seq,time??Environment.TickCount64,op==PadOperation.State?new(4096,Lx:16000,Lt:30):default)));}
        async Task Read(){var response=new byte[GamepadBridgeProtocol.Size];using var timeout=new CancellationTokenSource(2000);await client.ReadExactlyAsync(response,timeout.Token);_ =GamepadBridgeProtocol.Decode(response);}
        await Write(PadOperation.Initialize,1);await Read();await Write(PadOperation.Activate,2);await Read();await Write(PadOperation.State,3);await Read();
        if(backend.Last.Buttons!=4096||backend.Last.Lx!=16000)throw new Exception("Helper did not apply the live pad state");
        if(fault=="replay")await Write(PadOperation.Ping,3);
        else if(fault=="stale")await Write(PadOperation.State,4,Environment.TickCount64-1000);
        else if(fault=="disconnect")client.Dispose();
        try{await session.WaitAsync(TimeSpan.FromSeconds(4));throw new Exception("Fault did not terminate helper session");}
        catch(Exception error) when(error is IOException or FormatException or OperationCanceledException){}
        if(backend.Last!=default||backend.Connected)throw new Exception("Helper failed to neutralize/remove after "+fault);
        Console.WriteLine("PASS wrong-peer rejection and helper neutralization/removal after "+fault);
    }
    private sealed class Pad : IGamepadBackend
    {
        public bool Available=>true;public bool Connected;public GamepadState Last;
        public void Connect()=>Connected=true;public void Submit(GamepadState state)=>Last=state;public void Disconnect(){Last=default;Connected=false;}
    }
}
