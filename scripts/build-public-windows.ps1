param([string]$Version='0.3.0-beta.8',[int]$ReleaseCode=10,[string]$SigningThumbprint,[string]$SignToolPath)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/env.ps1"
. "$PSScriptRoot/windows-signing.ps1"
$novaSigning=if($SigningThumbprint){Get-NovaSigningConfiguration -Thumbprint $SigningThumbprint -SignToolPath $SignToolPath}else{$null}
if($Version -notmatch '^\d+\.\d+\.\d+(?:-[A-Za-z0-9.]+)?$'){throw 'Invalid release version'}
if($ReleaseCode -lt 1 -or $ReleaseCode -gt 65534){throw 'ReleaseCode must be between 1 and 65534'}
$novaPublish=Join-Path $repo 'artifacts/windows/publish-win-x64'
$novaPublic=Join-Path $repo 'artifacts/public'
$novaCompiler=Join-Path $repo '.tools/innosetup-7/ISCC.exe'
if(!(Test-Path -LiteralPath $novaCompiler)){& "$PSScriptRoot/setup-windows-packaging.ps1" | Out-Host}
$novaNumericVersion=($Version -split '-')[0]+'.'+$ReleaseCode
Push-Location $repo
try {
    dotnet publish src/Nova.Desktop/Nova.Desktop.csproj -c Release -r win-x64 --self-contained true -p:PublishSingleFile=false -p:PublishTrimmed=false "-p:Version=$Version" "-p:AssemblyVersion=$novaNumericVersion" "-p:FileVersion=$novaNumericVersion" "-p:NovaReleaseCode=$ReleaseCode" -p:DebugType=None -p:DebugSymbols=false -o $novaPublish --configfile NuGet.Config
    if($LASTEXITCODE -ne 0){throw 'Self-contained Windows publish failed'}
    foreach($novaRequired in @('Nova.Desktop.exe','coreclr.dll','hostfxr.dll','Microsoft.AspNetCore.dll','System.Windows.Forms.dll','e_sqlite3.dll','assets/fonts/Manrope-Bold.ttf')) {
        if(!(Test-Path -LiteralPath (Join-Path $novaPublish $novaRequired))){throw "Release is missing $novaRequired"}
    }
    $novaRuntime=Get-Content -LiteralPath "$novaPublish/Nova.Desktop.runtimeconfig.json" -Raw | ConvertFrom-Json
    if($novaRuntime.runtimeOptions.includedFrameworks.Count -ne 3){throw 'Release does not include all required .NET frameworks'}
    Copy-Item -LiteralPath "$repo/packaging/windows/WINDOWS_README.txt" -Destination "$novaPublish/READ-ME-FIRST.txt" -Force
    New-Item -ItemType Directory -Path "$novaPublish/licenses" -Force | Out-Null
    Copy-Item -Path "$repo/packaging/windows/licenses/*" -Destination "$novaPublish/licenses" -Force
    Copy-Item -LiteralPath "$repo/.tools/innosetup-7/license.txt" -Destination "$novaPublish/licenses/Inno-Setup-LICENSE.txt" -Force
    Copy-Item -LiteralPath "$repo/packaging/windows/THIRD-PARTY-SOFTWARE.txt" -Destination "$novaPublish/THIRD-PARTY-SOFTWARE.txt" -Force
    foreach($novaFramework in $novaRuntime.runtimeOptions.includedFrameworks) {
        $novaPackageId=$novaFramework.name.ToLowerInvariant()+'.runtime.win-x64'
        $novaPackageDirectory=Join-Path $env:NUGET_PACKAGES "$novaPackageId/$($novaFramework.version)"
        $novaNoticeDirectory="$novaPublish/licenses/$novaPackageId"
        New-Item -ItemType Directory -Path $novaNoticeDirectory -Force | Out-Null
        Get-ChildItem -LiteralPath $novaPackageDirectory -File | Where-Object {$_.Name -match '^(LICENSE|THIRD-PARTY-NOTICES)'} | Copy-Item -Destination $novaNoticeDirectory -Force
    }
    Get-ChildItem -LiteralPath $env:NUGET_PACKAGES -Directory -Filter 'sqlitepclraw*' | ForEach-Object {
        $novaPackage=Get-ChildItem -LiteralPath $_.FullName -Directory | Sort-Object Name -Descending | Select-Object -First 1
        Get-ChildItem -LiteralPath $novaPackage.FullName -Filter '*.nuspec' -File | Copy-Item -Destination "$novaPublish/licenses" -Force
    }
    New-Item -ItemType Directory -Path $novaPublic -Force | Out-Null
    $novaCompilerArguments=@('/Q',"/DNovaVersion=$Version","/DPublishDirectory=$novaPublish","/DOutputDirectory=$novaPublic")
    if($novaSigning){
        Set-NovaWindowsSignature -Path "$novaPublish/Nova.Desktop.exe" -Configuration $novaSigning
        if($novaSigning.Tool -match '[\r\n$]' -or $novaSigning.Tool.Contains('"')){throw 'SignTool path contains unsupported compiler-command characters'}
        # Inno replaces $q/$f with quotes/the quoted filename. No private-key material enters the command.
        $novaSignCommand='$q'+$novaSigning.Tool+'$q sign /sha1 '+$novaSigning.Thumbprint+' /s My /fd SHA256 /tr '+$novaSigning.Timestamp+' /td SHA256 $f'
        $novaCompilerArguments+=@('/DNovaSign=1',('/SNovaPublisher='+$novaSignCommand))
    }
    $novaCompilerArguments+="$repo/packaging/windows/NOVA.iss"
    & $novaCompiler @novaCompilerArguments
    if($LASTEXITCODE -ne 0){throw 'Windows installer compilation failed'}
    $novaVersioned="NOVA-Windows-$Version-x64-Setup.exe"
    if($novaSigning){Assert-NovaWindowsSignature -Path "$novaPublic/$novaVersioned" -Configuration $novaSigning}
    Copy-Item -LiteralPath "$novaPublic/$novaVersioned" -Destination "$novaPublic/NOVA-Windows-Setup.exe" -Force
    Compress-Archive -Path "$novaPublish/*" -DestinationPath "$novaPublic/NOVA-Windows-$Version-x64-Portable.zip" -Force
    $novaFiles=[ordered]@{}
    foreach($novaName in @('NOVA-Windows-Setup.exe',$novaVersioned,"NOVA-Windows-$Version-x64-Portable.zip")) {
        $novaItem=Get-Item -LiteralPath "$novaPublic/$novaName"
        $novaFiles[$novaName]=[ordered]@{bytes=$novaItem.Length;sha256=(Get-FileHash -LiteralPath $novaItem.FullName -Algorithm SHA256).Hash.ToLowerInvariant()}
    }
    $novaUpdateFile=$novaFiles[$novaVersioned]
    $novaFeed=[ordered]@{schemaVersion=1;packageId='io.nova.companion.windows';architecture='x64';releaseCode=$ReleaseCode;versionName=$Version;installerUrl="https://novacontroller.vercel.app/downloads/$novaVersioned";bytes=$novaUpdateFile.bytes;sha256=$novaUpdateFile.sha256;notes='Downloads, setup help, presets and app updates now use novacontroller.vercel.app. Existing installations can update without USB. Reconnected sessions start with input off.'}
    $novaFeed | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath "$novaPublic/windows-latest.json" -Encoding utf8NoBOM
    $novaInfo=[ordered]@{name='NOVA Windows Companion';version=$Version;architecture='x64';minimumWindows='Windows 11';selfContained=$true;codeSigned=($null -ne $novaSigning);installer='NOVA-Windows-Setup.exe';portable="NOVA-Windows-$Version-x64-Portable.zip";requiresAndroidApp=$true;files=$novaFiles}
    $novaInfo | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath "$novaPublic/windows-download-info.json" -Encoding utf8NoBOM
    Copy-Item -LiteralPath "$repo/packaging/windows/WINDOWS_README.txt" -Destination "$novaPublic/WINDOWS-READ-ME.txt" -Force
    $novaFiles.GetEnumerator() | ForEach-Object {"$($_.Value.sha256)  $($_.Key)"} | Set-Content -LiteralPath "$novaPublic/WINDOWS-SHA256SUMS.txt" -Encoding utf8NoBOM
    Write-Output "Windows installer: $novaPublic/NOVA-Windows-Setup.exe"
} finally {Pop-Location}
