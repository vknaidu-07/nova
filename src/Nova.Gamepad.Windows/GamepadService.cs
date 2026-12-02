using System.Diagnostics;
using System.IO.Pipes;
using System.Threading.Channels;
using System.Security.Principal;
using Nova.Core;

namespace Nova.Gamepad.Windows;

public sealed record GamepadHelperLaunch(string FileName,string? Dll=null,bool Elevate=true,bool InstallDriver=false);

/// <summary>The unprivileged receiver exchanges only bounded pad states with its own elevated child.</summary>
public sealed class GamepadService : IGamepadBackend,IAsyncDisposable
{
    private sealed record Command(PadOperation Operation,GamepadState State,long Generation,TaskCompletionSource<bool>? Completion=null);
    private readonly Channel<Command> controls=Channel.CreateBounded<Command>(new BoundedChannelOptions(8){SingleReader=true});
    private readonly Channel<Command> states=Channel.CreateBounded<Command>(new BoundedChannelOptions(4){SingleReader=true});
    private readonly SemaphoreSlim signal=new(0,1);
    private readonly SemaphoreSlim lifecycle=new(1,1);
    private NamedPipeServerStream? pipe;private Process? process;private CancellationTokenSource? stop;private Task? worker;
    private volatile bool available;private volatile bool active;private long generation;private long sequence;
    public bool Available=>available;
    public string? LastFailure {get;private set;}
    public event Action<string>? Changed;
    public async Task StartAsync(GamepadHelperLaunch launch,CancellationToken cancellation=default)
    {
        await lifecycle.WaitAsync(cancellation);
        try
        {
            if(available)return;
            using(var identity=WindowsIdentity.GetCurrent())if(new WindowsPrincipal(identity).IsInRole(WindowsBuiltInRole.Administrator))throw new InvalidOperationException("Run NOVA normally; only its gamepad helper should be elevated");
            await StopCoreAsync();
            LastFailure=null;
            var name="nova-gamepad-"+Guid.NewGuid().ToString("N");pipe=PipePeer.CreateServer(name);
            var start=new ProcessStartInfo(launch.FileName){UseShellExecute=launch.Elevate,WindowStyle=ProcessWindowStyle.Hidden,CreateNoWindow=!launch.Elevate,WorkingDirectory=Path.GetDirectoryName(Path.GetFullPath(launch.Dll??launch.FileName))!};
            if(launch.Elevate)start.Verb="runas";
            if(launch.Dll!=null)start.ArgumentList.Add(launch.Dll);
            start.ArgumentList.Add("--pipe");start.ArgumentList.Add(name);start.ArgumentList.Add("--parent");start.ArgumentList.Add(Environment.ProcessId.ToString(System.Globalization.CultureInfo.InvariantCulture));
            if(launch.InstallDriver)start.ArgumentList.Add("--install-driver");
            process=Process.Start(start)??throw new IOException("Helper launch failed");
            using var timeout=CancellationTokenSource.CreateLinkedTokenSource(cancellation);timeout.CancelAfter(TimeSpan.FromSeconds(45));
            await pipe.WaitForConnectionAsync(timeout.Token);PipePeer.Verify(pipe,process.Id,true);
            sequence=0;await ExchangeAsync(PadOperation.Initialize,default,TimeSpan.FromSeconds(30),timeout.Token);
            stop=new CancellationTokenSource();LastFailure=null;available=true;active=false;worker=Task.Run(()=>LoopAsync(stop.Token));
            Changed?.Invoke("Xbox controller ready · input off");
        }
        catch {await StopCoreAsync();throw;}
        finally {lifecycle.Release();}
    }
    public void Connect()
    {
        if(!available)throw new IOException("Xbox helper unavailable");
        Request(PadOperation.Activate);active=true;
    }
    public void Submit(GamepadState state)
    {
        state.Validate();if(!available)throw new IOException("Xbox helper unavailable");
        if(!active && state!=default)return;
        if(!states.Writer.TryWrite(new(PadOperation.State,state,Volatile.Read(ref generation)))){Fail("Xbox support paused: input updates backed up. Restart Xbox support.");throw new IOException("Xbox input queue overloaded");}
        Wake();
    }
    public void Disconnect()
    {
        active=false;Interlocked.Increment(ref generation);
        if(available)Request(PadOperation.Deactivate);
    }
    private void Request(PadOperation operation)
    {
        var done=new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
        if(!available || !controls.Writer.TryWrite(new(operation,default,Volatile.Read(ref generation),done)))throw new IOException("Xbox helper unavailable");
        Wake();
        try{done.Task.WaitAsync(TimeSpan.FromMilliseconds(750)).GetAwaiter().GetResult();}
        catch{Fail("Xbox helper did not acknowledge the input change. Restart Xbox support.");throw;}
    }
    private void Wake(){try{signal.Release();}catch(SemaphoreFullException){}}
    private async Task LoopAsync(CancellationToken token)
    {
        try
        {
            while(!token.IsCancellationRequested)
            {
                Command? command=null;
                if(!controls.Reader.TryRead(out command))while(states.Reader.TryRead(out var candidate)){if(candidate.Generation==Volatile.Read(ref generation)){command=candidate;break;}}
                if(command==null)
                {
                    if(await signal.WaitAsync(200,token))continue;
                    command=new(PadOperation.Ping,default,0);
                }
                try{await ExchangeAsync(command.Operation,command.State,TimeSpan.FromMilliseconds(500),token);command.Completion?.TrySetResult(true);}
                catch(Exception error){command.Completion?.TrySetException(error);throw;}
            }
        }
        catch(Exception error) when(error is IOException or OperationCanceledException or FormatException or TimeoutException or InvalidOperationException or ObjectDisposedException)
        {if(!token.IsCancellationRequested)LastFailure=error is OperationCanceledException or TimeoutException?"Xbox helper timed out. Restart Xbox support.":error is FormatException?"Xbox helper sent an invalid response. Restart Xbox support.":"Connection to Xbox helper was lost. Restart Xbox support.";available=false;active=false;pipe?.Dispose();Changed?.Invoke(LastFailure??"Xbox support stopped · input off");}
        finally
        {
            while(controls.Reader.TryRead(out var command))command.Completion?.TrySetException(new IOException("Xbox helper stopped"));
            while(states.Reader.TryRead(out _)){}
        }
    }
    private async Task ExchangeAsync(PadOperation operation,GamepadState state,TimeSpan limit,CancellationToken token)
    {
        using var deadline=CancellationTokenSource.CreateLinkedTokenSource(token);deadline.CancelAfter(limit);
        var id=++sequence;var frame=GamepadBridgeProtocol.Encode(new(operation,id,Environment.TickCount64,state));
        var channel=pipe??throw new IOException("Xbox pipe closed");await channel.WriteAsync(frame,deadline.Token);
        var response=new byte[GamepadBridgeProtocol.Size];await channel.ReadExactlyAsync(response,deadline.Token);
        var reply=GamepadBridgeProtocol.Decode(response);
        if(reply.Sequence!=id || reply.Operation!=(operation==PadOperation.Initialize?PadOperation.Ready:PadOperation.Ok))throw new IOException("Xbox helper refused command");
    }
    private void Fail(string reason){LastFailure=reason;available=false;active=false;stop?.Cancel();pipe?.Dispose();}
    public async Task StopAsync(){await lifecycle.WaitAsync();try{await StopCoreAsync();}finally{lifecycle.Release();}}
    private async Task StopCoreAsync()
    {
        available=false;active=false;Interlocked.Increment(ref generation);stop?.Cancel();pipe?.Dispose();
        if(worker!=null){try{await worker;}catch(OperationCanceledException){}}worker=null;
        if(process!=null){await process.WaitForExitAsync().WaitAsync(TimeSpan.FromSeconds(7));process.Dispose();process=null;}
        pipe=null;stop?.Dispose();stop=null;
    }
    public async ValueTask DisposeAsync(){await StopAsync();lifecycle.Dispose();signal.Dispose();}
}
