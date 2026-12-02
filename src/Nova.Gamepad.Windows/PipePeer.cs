using System.ComponentModel;
using System.Diagnostics;
using System.IO.Pipes;
using System.Runtime.InteropServices;
using System.Security.AccessControl;
using System.Security.Principal;
using Microsoft.Win32.SafeHandles;

namespace Nova.Gamepad.Windows;

public static class PipePeer
{
    public static NamedPipeServerStream CreateServer(string name)
    {
        ValidateName(name);
        using var identity=WindowsIdentity.GetCurrent();
        var user=identity.User??throw new InvalidOperationException("No Windows user");
        // CurrentUserOnly also checks elevation and cannot bridge a split UAC token.
        // Use an explicit same-user ACL, deny network logons, then verify exact peer PIDs/SIDs.
        var security=new PipeSecurity();security.SetAccessRuleProtection(true,false);security.SetOwner(user);
        security.AddAccessRule(new PipeAccessRule(new SecurityIdentifier(WellKnownSidType.NetworkSid,null),PipeAccessRights.FullControl,AccessControlType.Deny));
        security.AddAccessRule(new PipeAccessRule(user,PipeAccessRights.FullControl,AccessControlType.Allow));
        return NamedPipeServerStreamAcl.Create(name,PipeDirection.InOut,1,PipeTransmissionMode.Byte,PipeOptions.Asynchronous|PipeOptions.FirstPipeInstance,256,256,security);
    }
    public static void ValidateName(string name)
    {
        if(name.Length!=45 || !name.StartsWith("nova-gamepad-",StringComparison.Ordinal) || name.AsSpan(13).ContainsAnyExcept("0123456789abcdef"))throw new ArgumentException("Invalid gamepad pipe name");
    }
    public static void Verify(PipeStream pipe,int expectedPid,bool server)
    {
        uint actual;var ok=server?GetNamedPipeClientProcessId(pipe.SafePipeHandle,out actual):GetNamedPipeServerProcessId(pipe.SafePipeHandle,out actual);
        if(!ok)throw new Win32Exception(Marshal.GetLastWin32Error());
        if(actual!=expectedPid || expectedPid==Environment.ProcessId)throw new UnauthorizedAccessException("Unexpected pipe peer");
        using var process=OpenProcess(0x1000,false,expectedPid);
        if(process.IsInvalid || !OpenProcessToken(process,8,out var token))throw new Win32Exception(Marshal.GetLastWin32Error());
        using(token)using(var peer=new WindowsIdentity(token.DangerousGetHandle()))using(var self=WindowsIdentity.GetCurrent())
            if(peer.User!=self.User)throw new UnauthorizedAccessException("Gamepad peer belongs to another user");
    }
    [DllImport("kernel32.dll",SetLastError=true)] private static extern bool GetNamedPipeClientProcessId(SafePipeHandle pipe,out uint pid);
    [DllImport("kernel32.dll",SetLastError=true)] private static extern bool GetNamedPipeServerProcessId(SafePipeHandle pipe,out uint pid);
    [DllImport("kernel32.dll",SetLastError=true)] private static extern SafeProcessHandle OpenProcess(uint access,bool inherit,int pid);
    [DllImport("advapi32.dll",SetLastError=true)] private static extern bool OpenProcessToken(SafeProcessHandle process,uint access,out SafeAccessTokenHandle token);
}
