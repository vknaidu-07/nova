$ErrorActionPreference='Stop'
. "$PSScriptRoot/env.ps1"
& "$PSScriptRoot/prepare-gamepad-trial.ps1"
$novaXboxPreview=Join-Path $repo 'artifacts/windows/xbox-preview'
dotnet publish "$repo/src/Nova.Desktop/Nova.Desktop.csproj" -c Release -r win-x64 --self-contained true -p:PublishSingleFile=false --configfile "$repo/NuGet.Config" -o $novaXboxPreview
if($LASTEXITCODE -ne 0){throw 'Companion preview build failed'}
dotnet publish "$repo/tools/Nova.Gamepad.Helper/Nova.Gamepad.Helper.csproj" -c Release -r win-x64 --self-contained true -p:PublishSingleFile=false --configfile "$repo/NuGet.Config" -o "$novaXboxPreview/gamepad-helper"
if($LASTEXITCODE -ne 0){throw 'Xbox helper build failed'}
Write-Output "Private Xbox preview: $novaXboxPreview/Nova.Desktop.exe"
