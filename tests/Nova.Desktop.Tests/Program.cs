using System.Security.Cryptography;
using Nova.Desktop;

if(args.Contains("--xbox-setup-ui-check")){GamepadSetupQa.Run();return 0;}

if(args.Contains("--approval-ui-check") || args.Contains("--approval-ui") || args.Contains("--approval-ui-snapshot"))
{
    var snapshot=args.Contains("--approval-ui-snapshot")?Path.Combine(Environment.CurrentDirectory,"artifacts","approval-popup.png"):null;
    ApprovalQa.Run(!args.Contains("--approval-ui"),snapshot);return 0;
}

if(args.Contains("--xbox-real-check")){await GamepadQa.RunRealAsync();return 0;}
if(args is ["--xbox-loss-child",var marker]){await GamepadQa.RunLossChildAsync(marker);return 0;}
if(args.Contains("--xbox-parent-loss")){await GamepadQa.RunParentLossAsync();return 0;}
if(args.Contains("--bridge-check")){await BridgeChecks.RunAsync();return 0;}
await BridgeChecks.RunAsync();

if(args.Contains("--editor-ui") || args.Contains("--editor-ui-check")) {EditorQa.Run(args.Contains("--editor-ui-check"));return 0;}

var directory=Path.Combine(Path.GetTempPath(),"nova-vault-test-"+Guid.NewGuid().ToString("N"));
try
{
    var vault=new ConnectionVault(directory);
    string pin;
    using(var cert=vault.LoadIdentity())pin=cert.GetCertHashString(HashAlgorithmName.SHA256);
    using(var cert=new ConnectionVault(directory).LoadIdentity())
        if(!cert.HasPrivateKey || cert.GetCertHashString(HashAlgorithmName.SHA256)!=pin)throw new Exception("Saved identity changed on restart");
    Console.WriteLine("PASS Windows DPAPI identity persists across reopen");
    var client=Guid.NewGuid().ToString("N");var grant=vault.LoadDevices().Grant(client,"Test phone");
    if(!new ConnectionVault(directory).LoadDevices().Validate(grant.Id,grant.Token,client))throw new Exception("Saved phone wasn't restored");
    var ciphertext=File.ReadAllBytes(Path.Combine(directory,"phones.bin"));
    if(System.Text.Encoding.UTF8.GetString(ciphertext).Contains("Test phone",StringComparison.Ordinal))throw new Exception("Phone metadata stored in cleartext");
    vault.LoadDevices().ForgetAll();
    if(vault.LoadDevices().Validate(grant.Id,grant.Token,client))throw new Exception("Forgotten phone restored");
    Console.WriteLine("PASS Windows protected phone storage and revocation");
    File.WriteAllBytes(Path.Combine(directory,"identity.bin"),[1,2,3,4]);
    try {using var unexpected=vault.LoadIdentity();throw new Exception("Corrupt identity silently replaced");}catch(CryptographicException){}
    File.WriteAllText(Path.Combine(directory,"profiles.db"),"layout sentinel");
    vault.Reset();
    if(!File.Exists(Path.Combine(directory,"profiles.db")))throw new Exception("Reset removed layouts");
    using(var fresh=vault.LoadIdentity())if(fresh.GetCertHashString(HashAlgorithmName.SHA256)==pin)throw new Exception("Reset kept old identity");
    Console.WriteLine("PASS Corrupt identity fails closed and explicit reset preserves layouts");
    if(args.Contains("--verify-live-update"))
    {
        using var updater=new Nova.Core.DesktopUpdates();
        var release=await updater.CheckAsync(6) ?? throw new Exception("Live feed didn't offer beta 5 to an older client");
        if(release.ReleaseCode<7)throw new Exception("Unexpected live release code");
        var path=await updater.DownloadAsync(release,directory);
        if(new FileInfo(path).Length!=release.Bytes)throw new Exception("Live installer size mismatch");
        Console.WriteLine($"PASS Live Windows update {release.VersionName}: HTTPS download and SHA-256 verified; installer not executed");
    }
    return 0;
}
finally {if(Directory.Exists(directory))Directory.Delete(directory,true);}
