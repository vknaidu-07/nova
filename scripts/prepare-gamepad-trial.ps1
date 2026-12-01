param([switch]$Build)
$ErrorActionPreference='Stop'
$novaTrialRoot=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$novaTrialDownload=Join-Path $novaTrialRoot '.local/gamepad-research/HIDMaestro-v2.4.2.zip'
$novaTrialSdk=Join-Path $novaTrialRoot '.local/hidmaestro-sdk/v2.4.2'
New-Item -ItemType Directory -Path (Split-Path $novaTrialDownload),$novaTrialSdk -Force | Out-Null
if(!(Test-Path -LiteralPath $novaTrialDownload)){
    Invoke-WebRequest -Uri 'https://github.com/hifihedgehog/HIDMaestro/releases/download/v2.4.2/HIDMaestro-v2.4.2.zip' -OutFile $novaTrialDownload
}
if((Get-FileHash -LiteralPath $novaTrialDownload -Algorithm SHA256).Hash.ToLowerInvariant() -ne '3ad70c8e93a8984eb340faab3cbc72549432971cb8677b9c5eae5faa51a15f36'){throw 'Pinned HIDMaestro archive hash mismatch. Nothing will be executed.'}
$novaTrialPayloads=[ordered]@{
    'HIDMaestro.Core.dll'='ad4ca788f37a29cc4ef23e4d43e71f7352712cf7593afeee69580c2ead6072b0'
    'LICENSE'='fba8db4fff568ac6a91e4c3100d1be32d83dae713d924eecb291182ffc11d885'
    'THIRD-PARTY-NOTICES.txt'='0ce2271bc7c0d3da7d174eccd1612f2fbde5b9d467a639d29b0d3795d1b777ed'
}
$novaTrialArchive=[IO.Compression.ZipFile]::OpenRead($novaTrialDownload)
try {
    foreach($novaTrialName in $novaTrialPayloads.Keys){
        # Exact allowlist: no archive paths, helper EXEs or install scripts are extracted.
        $novaTrialEntry=$novaTrialArchive.GetEntry($novaTrialName)
        if(!$novaTrialEntry -or $novaTrialEntry.Length -gt 16MB){throw 'Unexpected SDK archive entry'}
        $novaTrialBuffer=[IO.MemoryStream]::new()
        $novaTrialStream=$novaTrialEntry.Open()
        try {$novaTrialStream.CopyTo($novaTrialBuffer);$novaTrialBytes=$novaTrialBuffer.ToArray()}
        finally {$novaTrialStream.Dispose();$novaTrialBuffer.Dispose()}
        $novaTrialHash=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($novaTrialBytes)).ToLowerInvariant()
        if($novaTrialHash -ne $novaTrialPayloads[$novaTrialName]){throw "Pinned SDK payload mismatch: $novaTrialName"}
        [IO.File]::WriteAllBytes((Join-Path $novaTrialSdk $novaTrialName),$novaTrialBytes)
    }
} finally {$novaTrialArchive.Dispose()}
Write-Output 'Prepared hash-verified HIDMaestro v2.4.2 SDK and license files. No drivers, certificate changes or SDK code execution.'
if($Build){
    . "$PSScriptRoot/env.ps1"
    dotnet build "$novaTrialRoot/tools/Nova.Gamepad.Trial/Nova.Gamepad.Trial.csproj" -c Release --configfile "$novaTrialRoot/NuGet.Config"
    if($LASTEXITCODE -ne 0){throw 'Private trial build failed'}
}
