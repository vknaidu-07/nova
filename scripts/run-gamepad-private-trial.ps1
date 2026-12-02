param([switch]$InstallAndCheck)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/env.ps1"
$novaTrialDirectory=Join-Path $repo 'artifacts/gamepad-trial'
New-Item -ItemType Directory -Path $novaTrialDirectory -Force | Out-Null
$novaTrialDll=Join-Path $repo 'tools/Nova.Gamepad.Trial/bin/Release/net10.0-windows/Nova.Gamepad.Trial.dll'
if(!(Test-Path -LiteralPath $novaTrialDll)){throw 'Build the pinned private trial before launching it'}
$novaTrialMode=if($InstallAndCheck){'--install-and-check'}else{'--review'}
if($InstallAndCheck){
    $novaTrialIdentity=[Security.Principal.WindowsIdentity]::GetCurrent()
    try {if(!([Security.Principal.WindowsPrincipal]::new($novaTrialIdentity)).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)){throw 'Installation requires the explicitly approved elevated launch'}}
    finally {$novaTrialIdentity.Dispose()}
}
$novaTrialExit=1
Push-Location $repo
try {
    & "$repo/.tools/dotnet/dotnet.exe" $novaTrialDll $novaTrialMode *> "$novaTrialDirectory/trial-console.txt"
    $novaTrialExit=$LASTEXITCODE
} catch { $_.Exception.Message | Add-Content -LiteralPath "$novaTrialDirectory/trial-console.txt" }
finally {
    [ordered]@{mode=$novaTrialMode;exitCode=$novaTrialExit;finishedUtc=[DateTimeOffset]::UtcNow.ToString('O')} | ConvertTo-Json | Set-Content -LiteralPath "$novaTrialDirectory/launch-result.json" -Encoding utf8NoBOM
    Pop-Location
}
exit $novaTrialExit
