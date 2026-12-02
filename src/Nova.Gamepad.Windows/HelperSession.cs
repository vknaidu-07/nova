using Nova.Core;

namespace Nova.Gamepad.Windows;

/// <summary>Runs only behind the verified local pipe. The provider is created lazily after Initialize.</summary>
public static class HelperSession
{
    public static async Task RunAsync(Stream pipe,Func<IGamepadBackend> create,CancellationToken cancellation=default,Action<bool>? progress=null)
    {
        IGamepadBackend? backend=null;var active=false;long sequence=0;
        var bytes=new byte[GamepadBridgeProtocol.Size];
        try
        {
            while(true)
            {
                using var deadline=CancellationTokenSource.CreateLinkedTokenSource(cancellation);
                deadline.CancelAfter(backend==null?TimeSpan.FromSeconds(10):TimeSpan.FromMilliseconds(1000));
                await pipe.ReadExactlyAsync(bytes,deadline.Token);
                var frame=GamepadBridgeProtocol.Decode(bytes);
                progress?.Invoke(false);
                if(frame.Sequence<=sequence)throw new FormatException("Replayed bridge command");sequence=frame.Sequence;
                var age=Environment.TickCount64-frame.SentAt;
                if(age < -25 || age>2000 || (frame.Operation==PadOperation.State && age>100))throw new FormatException("Stale bridge command");
                PadOperation reply=PadOperation.Ok;
                switch(frame.Operation)
                {
                    case PadOperation.Initialize when backend==null:
                        backend=create();
                        if(!backend.Available)throw new InvalidOperationException("Driver unavailable");
                        backend.Connect();backend.Submit(default);reply=PadOperation.Ready;break;
                    case PadOperation.Activate when backend!=null: backend.Submit(default);active=true;break;
                    case PadOperation.State when backend!=null: if(active)backend.Submit(frame.State);break;
                    case PadOperation.Deactivate when backend!=null: active=false;backend.Submit(default);break;
                    case PadOperation.Ping when backend!=null: break;
                    case PadOperation.Shutdown: return;
                    default: throw new FormatException("Unexpected bridge operation");
                }
                using var writeDeadline=CancellationTokenSource.CreateLinkedTokenSource(cancellation);writeDeadline.CancelAfter(1000);
                await pipe.WriteAsync(GamepadBridgeProtocol.Encode(new(reply,frame.Sequence,Environment.TickCount64)),writeDeadline.Token);
                if(reply==PadOperation.Ready)progress?.Invoke(true);
            }
        }
        finally {if(backend!=null){try{backend.Submit(default);}finally{backend.Disconnect();}}}
    }
}
