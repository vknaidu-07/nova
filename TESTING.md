# Verification

## Executed automated checks

`dotnet run --project tests/Nova.Core.Tests` runs an executable test suite with a failing process exit code on any failed assertion. It tests real loopback TLS/WebSocket sessions, not an in-memory server. The input backend is recorded rather than injecting OS input during these checks.

37 checks passed: input ownership, duplicate press, remapping, emergency stop, partial release failure/retry, invalid protocol messages, expiring/single-use pairing, failed-attempt limit, pin rejection, sequence rejection, network abort, heartbeat timeout, layout transfer, SQLite persistence, shared layout fixture, and approval revocation.

`dotnet-coverage collect 'dotnet tests/Nova.Core.Tests/bin/Release/net10.0/Nova.Core.Tests.dll' -f cobertura -o .local/coverage.xml` measured line coverage: Nova.Core 97.65%, Nova.Host 96.75%, Nova.Storage 100%. This excludes Android and desktop UI coverage. Branch coverage is lower (79.46%, 72.22%, 75% respectively); line coverage does not establish exhaustive correctness.

Android JVM tests: `testDebugUnitTest`, nine checks covering layout bounds, binding validity, duplicate IDs, versions, JSON size/depth, and reading the exact C#-generated profile fixture. Android lint is run without a baseline that hides errors. Review remaining warnings in the HTML report (intentional landscape orientation, custom pinned trust implementation, and pinned older dependencies).

Device instrumentation: all three checks passed on the Samsung. They test multiple native pointer IDs and cancellation, release on control removal, and canvas clipping. Use `scripts/test-device.ps1` for subsequent checks: it installs with `-r`, runs instrumentation directly, and leaves the app/data installed. The first Gradle-managed device run removed its temporary app installation afterward, requiring reinstallation.

## Physical target evidence — 2026-11-23

Samsung SM-M176B, Android 17, direct shared Wi-Fi; companion on Windows x64. USB debugging was used to install and inspect the app, not as the controller transport.

- Installed APK and launched real Android activity.
- Found and fixed a native-canvas clipping defect that covered the Compose toolbar.
- Established a certificate-pinned TLS WebSocket session with PC approval.
- Confirmed actual Windows test-pad DOWN and UP for W/A/D/S and a held S press. Observed right mouse down/up and user trackpad movement in host diagnostics.
- Sent a profile from the desktop editor; phone displayed receipt and saved a new local SQLite profile.
- Loaded the bundled Browser 2048 preset, paired again with user approval, and enabled real input. The user confirmed successful play; Chrome independently reported ArrowDown/ArrowRight/ArrowLeft key-up events and the board visibly reached score 52 with merged tiles. A direct browser key press was used earlier only to isolate receiver behavior; it is not counted as phone input evidence.
- Confirmed immersive mode on the actual phone. Updated pairing uses a two-column landscape form. Public address/fingerprint and selected profile survive restarts; pairing codes are not persisted.
- Phone displayed instantaneous RTT readings (observed 9–20 ms). These are examples, not a benchmark, input-to-PC measurement, percentile claim, or latency guarantee.

## Still required for release

Long-duration sessions, multiple phone models/aspect ratios, power loss and process-crash behavior, background/resume cycles, physical simultaneous touch checks in games, battery/CPU/frame/latency benchmarks, installed-game compatibility, accessibility audit, persistent pairing/reconnect UX, signing/distribution, driver feasibility, USB/Bluetooth feasibility, and advanced editor coverage. OS input reaches the active application: focus the game after any approval prompt.

## Fresh environment

Install a supported .NET 10 SDK, JDK 17, Android SDK command-line tools, Android platform 35/build-tools 35.0.0/platform-tools. Use the checked-in Gradle wrapper. Set JAVA_HOME and ANDROID_HOME, or place portable tools at the paths used in scripts/env.ps1. The repository's NuGet.Config confines package sources to nuget.org. On a locked-down machine a sandbox may need network/build permission; do not disable vulnerability auditing to make restore pass.
