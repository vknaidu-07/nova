param([switch]$Clean,[string]$DownloadBaseUrl='https://nova-vknaidu-07s-projects.vercel.app/downloads',[string]$UpdateManifestUrl='',[string]$ReleaseNotes='Remember your approved PC, reconnect on Wi-Fi, and check for updates without USB.')
. "$PSScriptRoot/env.ps1"
$ErrorActionPreference='Stop'
if($DownloadBaseUrl) {
    $novaBase=[uri]$DownloadBaseUrl
    if($novaBase.Scheme -ne 'https' -or $novaBase.UserInfo -or $novaBase.Query -or $novaBase.Fragment){throw 'DownloadBaseUrl must be an HTTPS directory address'}
    $DownloadBaseUrl=$DownloadBaseUrl.TrimEnd('/')
    if(!$UpdateManifestUrl){$UpdateManifestUrl="$DownloadBaseUrl/latest.json"}
}
$novaSigningDirectory=Join-Path $repo '.local/android-release-signing'
$novaKeyStore=Join-Path $novaSigningDirectory 'nova-release.p12'
$novaProtectedPassword=Join-Path $novaSigningDirectory 'password.dpapi'
New-Item -ItemType Directory -Path $novaSigningDirectory -Force | Out-Null
if(!(Test-Path -LiteralPath $novaKeyStore) -and !(Test-Path -LiteralPath $novaProtectedPassword)) {
    $novaRandom=[Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
    $novaSecurePassword=ConvertTo-SecureString ([Convert]::ToBase64String($novaRandom)) -AsPlainText -Force
    $novaSecurePassword | ConvertFrom-SecureString | Set-Content -LiteralPath $novaProtectedPassword
    [Array]::Clear($novaRandom)
} elseif(!(Test-Path -LiteralPath $novaProtectedPassword)) {
    throw 'The signing password is missing. Recover it; do not replace the release key.'
}
$novaSecurePassword=Get-Content -LiteralPath $novaProtectedPassword | ConvertTo-SecureString
$novaPasswordPointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($novaSecurePassword)
$novaPreviousStore=$env:NOVA_ANDROID_KEYSTORE
$novaPreviousPassword=$env:NOVA_ANDROID_SIGNING_PASSWORD
try {
    $env:NOVA_ANDROID_KEYSTORE=$novaKeyStore
    $env:NOVA_ANDROID_SIGNING_PASSWORD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($novaPasswordPointer)
    if(!(Test-Path -LiteralPath $novaKeyStore)) {
        & "$env:JAVA_HOME/bin/keytool.exe" -genkeypair -keystore $novaKeyStore -storetype PKCS12 -alias nova-release -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=NOVA, OU=Android Release, O=NOVA' -storepass:env NOVA_ANDROID_SIGNING_PASSWORD -keypass:env NOVA_ANDROID_SIGNING_PASSWORD
        if($LASTEXITCODE -ne 0){throw 'Release key generation failed'}
    }
    $novaGradleTasks=@('assembleRelease','testDebugUnitTest','lintRelease')
    if($UpdateManifestUrl){$novaGradleTasks=@("-PnovaUpdateManifestUrl=$UpdateManifestUrl")+$novaGradleTasks}
    if($Clean){$novaGradleTasks=@('clean')+$novaGradleTasks}
    & "$repo/.tools/gradle-8.11.1/bin/gradle.bat" -p "$repo/android" --no-daemon --no-watch-fs --max-workers=1 '-Dorg.gradle.internal.instrumentation.agent=false' '-Pkotlin.incremental=false' @novaGradleTasks --console plain
    if($LASTEXITCODE -ne 0){throw 'Public APK verification failed'}
    $novaApk=Join-Path $repo 'android/app/build/outputs/apk/release/app-release.apk'
    & "$env:ANDROID_HOME/build-tools/35.0.0/apksigner.bat" verify --verbose --print-certs $novaApk
    if($LASTEXITCODE -ne 0){throw 'APK signature verification failed'}
    $novaManifest=& "$env:ANDROID_HOME/build-tools/35.0.0/aapt.exe" dump badging $novaApk
    if($LASTEXITCODE -ne 0 -or $novaManifest -match 'application-debuggable'){throw 'APK manifest verification failed'}
    $novaVersionMatch=[regex]::Match(($novaManifest -join "`n"),"versionCode='(\d+)' versionName='([^']+)'")
    if(!$novaVersionMatch.Success){throw 'Could not read APK version'}
    $novaVersionCode=$novaVersionMatch.Groups[1].Value
    $novaVersionName=$novaVersionMatch.Groups[2].Value
    python "$repo/scripts/verify-public-apk.py" $novaApk
    if($LASTEXITCODE -ne 0){throw 'Development content found in distributable APK'}
    $novaPublicDirectory=Join-Path $repo 'artifacts/public'
    New-Item -ItemType Directory -Path "$novaPublicDirectory/presets" -Force | Out-Null
    Copy-Item -LiteralPath $novaApk -Destination "$novaPublicDirectory/NOVA-$novaVersionName.apk" -Force
    Copy-Item -LiteralPath $novaApk -Destination "$novaPublicDirectory/NOVA.apk" -Force
    Copy-Item -LiteralPath "$repo/presets/minecraft.nova.json" -Destination "$novaPublicDirectory/presets/minecraft.nova.json" -Force
    Copy-Item -LiteralPath "$repo/presets/ps5-style.nova.json" -Destination "$novaPublicDirectory/presets/ps5-style.nova.json" -Force
    $novaDownloads=Get-ChildItem -LiteralPath $novaPublicDirectory -Recurse -File | Where-Object {$_.Extension -eq '.apk' -or $_.Name.EndsWith('.nova.json')}
    $novaHashes=$novaDownloads | ForEach-Object {"$((Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLower())  $([IO.Path]::GetRelativePath($novaPublicDirectory,$_.FullName))"}
    $novaHashes | Set-Content -LiteralPath "$novaPublicDirectory/SHA256SUMS.txt"
    python "$repo/scripts/prepare-public-downloads.py" --directory $novaPublicDirectory --version $novaVersionName --code $novaVersionCode --base-url "$DownloadBaseUrl" --notes $ReleaseNotes
    if($LASTEXITCODE -ne 0){throw 'Update feed preparation failed'}
    Write-Output "Public APK: $novaPublicDirectory/NOVA.apk"
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($novaPasswordPointer)
    $env:NOVA_ANDROID_SIGNING_PASSWORD=$novaPreviousPassword
    $env:NOVA_ANDROID_KEYSTORE=$novaPreviousStore
}
