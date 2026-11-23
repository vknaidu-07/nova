. "$PSScriptRoot/env.ps1"
Push-Location $repo
try {
    & "$repo/.tools/gradle-8.11.1/bin/gradle.bat" -p android --no-daemon --no-watch-fs --max-workers=2 '-Dorg.gradle.internal.instrumentation.agent=false' assembleDebug assembleDebugAndroidTest --console plain
    if($LASTEXITCODE -ne 0){throw 'Android test build failed'}
    adb install -r android/app/build/outputs/apk/debug/app-debug.apk
    if($LASTEXITCODE -ne 0){throw 'App installation failed'}
    adb install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    if($LASTEXITCODE -ne 0){throw 'Test installation failed'}
    $output=adb shell am instrument -w io.nova.controller.test/androidx.test.runner.AndroidJUnitRunner 2>&1
    $output | Write-Output
    if($LASTEXITCODE -ne 0 -or ($output -join "`n") -notmatch 'OK \(\d+ tests\)'){throw 'Device tests failed'}
    # Deliberately do not uninstall either package: preserve app data and leave
    # NOVA installed. The test package can be removed manually after development.
    adb shell am start -W -n io.nova.controller/.MainActivity
} finally {Pop-Location}
