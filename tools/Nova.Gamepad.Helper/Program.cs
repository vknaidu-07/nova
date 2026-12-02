using System.Diagnostics;
using System.IO.Pipes;
using System.Runtime.CompilerServices;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Security.Principal;
using HIDMaestro;
using Nova.Gamepad.Trial;
using Nova.Gamepad.Windows;

if((args.Length!=4 && args.Length!=5) || args[0]!="--pipe" || args[2]!="--parent" || !int.TryParse(args[3],out var parentId) || parentId<1 || (args.Length==5&&args[4]!="--install-driver"))return 2;
PipePeer.ValidateName(args[1]);
var sdk=Path.Combine(AppContext.BaseDirectory,"HIDMaestro.Core.dll");
if(!File.Exists(sdk) || Convert.ToHexString(SHA256.HashData(File.ReadAllBytes(sdk)))!="AD4CA788F37A29CC4EF23E4D43E71F7352712CF7593AFEEE69580C2EAD6072B0")return 3;
using(var self=WindowsIdentity.GetCurrent())if(!new WindowsPrincipal(self).IsInRole(WindowsBuiltInRole.Administrator))return 4;
if(RuntimeInformation.OSArchitecture!=Architecture.X64 || Environment.OSVersion.Version.Build<26100)return 5;
try{return await RunAsync(args[1],parentId,args.Length==5);}catch(Exception error) when(error is IOException or OperationCanceledException or InvalidOperationException or UnauthorizedAccessException or FormatException or System.ComponentModel.Win32Exception){return 1;}

[MethodImpl(MethodImplOptions.NoInlining)]
static async Task<int> RunAsync(string name,int parentId,bool install)
{
    using var pipe=new NamedPipeClientStream(".",name,PipeDirection.InOut,PipeOptions.Asynchronous,TokenImpersonationLevel.Identification);
    using(var timeout=new CancellationTokenSource(TimeSpan.FromSeconds(10)))await pipe.ConnectAsync(timeout.Token);
    PipePeer.Verify(pipe,parentId,false);
    long lastActivity=Environment.TickCount64;var ready=0;var finished=0;
    // Independent thread can end this process if a provider call hangs during cleanup.
    var watchdog=new Thread(()=>{
        var began=Environment.TickCount64;
        while(Volatile.Read(ref finished)==0)
        {
            Thread.Sleep(250);
            bool parentGone;try{using var parent=Process.GetProcessById(parentId);parentGone=parent.HasExited;}catch(Exception error) when(error is ArgumentException or InvalidOperationException or System.ComponentModel.Win32Exception){parentGone=true;}
            var now=Environment.TickCount64;
            if(parentGone || (Volatile.Read(ref ready)!=0 && now-Volatile.Read(ref lastActivity)>3500) || (Volatile.Read(ref ready)==0 && now-began>45000))
            {try{Process.GetCurrentProcess().Kill(true);}catch{}return;}
        }
    }){IsBackground=true,Name="NOVA gamepad lifetime"};watchdog.Start();
    HMContext? context=null;
    try
    {
        await HelperSession.RunAsync(pipe,()=>{
            context=new HMContext(HMBackend.Umdf2);
            if(install)context.InstallDriver();
            if(!context.IsDriverInstalled)throw new InvalidOperationException("Install the reviewed driver before starting Xbox support");
            return new HidMaestroBackend(context);
        },progress: initialized=>{Volatile.Write(ref lastActivity,Environment.TickCount64);if(initialized)Volatile.Write(ref ready,1);});
        return 0;
    }
    finally {try{context?.Dispose();}finally{Volatile.Write(ref finished,1);}}
}
