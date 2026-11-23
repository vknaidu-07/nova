param([switch]$Android,[switch]$Publish)
. "$PSScriptRoot/env.ps1"
Push-Location $repo
try {
    dotnet restore src/Nova.Desktop --configfile NuGet.Config
    if($LASTEXITCODE -ne 0){throw 'Desktop dependency restore failed'}
    dotnet build src/Nova.Desktop --no-restore -c Release
    if($LASTEXITCODE -ne 0){throw 'Desktop build failed'}
    dotnet restore tests/Nova.Core.Tests --configfile NuGet.Config
    if($LASTEXITCODE -ne 0){throw 'Test restore failed'}
    dotnet run --project tests/Nova.Core.Tests --no-restore -c Release
    if($LASTEXITCODE -ne 0){throw 'Safety checks failed'}
    if($Publish) {
        dotnet publish src/Nova.Desktop -c Release -r win-x64 --self-contained true -o artifacts/windows-0.2-preview -p:RestoreConfigFile="$repo/NuGet.Config"
        if($LASTEXITCODE -ne 0){throw 'Desktop publishing failed'}
    }
    if($Android) {
        & "$repo/.tools/gradle-8.11.1/bin/gradle.bat" -p android --no-daemon --no-watch-fs --max-workers=2 '-Dorg.gradle.internal.instrumentation.agent=false' assembleDebug testDebugUnitTest lintDebug --console plain
        if($LASTEXITCODE -ne 0){throw 'Android verification failed'}
        New-Item -ItemType Directory artifacts/android -Force | Out-Null
        Copy-Item android/app/build/outputs/apk/debug/app-debug.apk artifacts/android/NOVA-debug.apk -Force
    }
} finally {Pop-Location}
