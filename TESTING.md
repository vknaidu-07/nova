## Fullscreen left edge — December 2, 2026

Fixed the visible 100px left strip on the Samsung by applying fullscreen safe insets to the rail actions/canvas instead of padding the entire surface. Before/after screenshots are both 2340×1080; the former blank strip now matches the rail background from top to bottom. Menu, Gyro and STOP bounds are unchanged, keeping actions clear of the physical camera cutout. Debug build/lint passed; updated in place and visually checked on the phone. Only layout modifiers changed; input callbacks and saved controls were untouched.

## Six-stage preview — physical phone checks, December 2, 2026

Samsung SM-M176B, Android API37. Updated the debug app/test package using `adb install -r`; existing data and remembered pairing remained intact.

- 22 functional device checks passed: 8 existing touch/canvas, 6 layout storage/deletion, 2 trusted-connection, 2 steering, 2 gyro-aiming and 2 new native-gamepad surface checks. The first runner summary included four assumption-skipped performance probes in its 24-test count; those probes were not enabled and are not counted as passes. The two new gamepad checks ran separately and passed. No new latency/battery/long-session claim follows.
- Observed portrait library/settings, landscape editor, explicit no-PC-input editor preview, calibrated gyro reticle and unobstructed PS5-style fullscreen safety rail. The user physically turned/tilted the phone and confirmed horizontal/vertical preview directions.
- Verified optional preset preview, installation as a fresh editable copy and confirmed removal on the phone using exact hash-verified publisher bytes in the app's offline cache. A byte-mismatched test copy was rejected. The canonical live catalog is not deployed yet; this is offline UI/integrity evidence, not successful online-download evidence.
- Observed mobile help and diagnostics review. Did not save/upload a diagnostics file. Report-field privacy is covered by JVM/Core allowlist tests.
- Removed our temporary `My layout` and newly installed QA Minecraft copy. Compared saved JSON before/after: exactly the user's original Browser 2048 and PS5-style layouts remain, byte-for-byte unchanged. Restored the original PS5-style selection. Left NOVA connected in diagnostic mode with real PC input off.

Native Windows provider installation/XInput readback, phone-to-native-provider operation and gyro aiming in a real focused game remain unverified. Mobile test authorization does not authorize Windows driver or certificate-store changes. Broader device/accessibility and long-duration checks remain separate.

# Verification

## UI refresh — 2026-11-23

UI-only checks and evidence are in docs/UI_REFRESH.md. Existing 40 C# / 14 JVM / five device checks passed; lint zero errors/ten warnings. User confirmed desktop QR approval → Next → workspace. Actual phone screenshots confirmed the library theme and fullscreen Menu/STOP outside the control canvas, leaving R2 visible. Operational source hashes and native touch/release code matched the baseline. Full accessibility and other aspect-ratio checks remain pending; no new game-compatibility claim is made.

## Preview 0.2 — 2026-11-23

Final checks: 40 C# (including actual arm-state heartbeat transitions, QR invitation lifecycle and new layout metadata), 14 Android JVM (including QR parser expiry/address validation, radial dead zone, diagonals, circle geometry and shared preset round-trip), five device instrumentation checks on Samsung SM-M176B / Android 17. All passed. Android assemble/lint passed with zero lint errors and ten warnings. `dotnet list src/Nova.Desktop package --vulnerable --include-transitive` reported none against current sources. This is not a comprehensive dependency security audit.

Installed both 0.2 previews; `adb install -r` preserved profiles. The user scanned the new PC QR and approved on PC, reporting “Connected using QR”. Host and phone independently showed the approved connection and diagnostic mode. The phone's DualSense-style preset rendered with round face buttons, separate sticks, readable click/keyboard labels, and preserved existing profile selection. PC diagnostics observed left-stick WASD transitions/releases and mouse movement from the new controls; later events included R3 and M-position press/release. No real OS/gameplay claim is made for this preset's diagnostic check.

Device instrumentation verified circle corner rejection and diagonal stick cancellation (both keys released) in addition to the three earlier touch/clipping checks. A saved device render is in `artifacts/evidence/0.2/phone-dualsense.png`. The user confirmed the real QR camera path. Invalid/expired invitation parsing was unit-tested; full camera-denial UX, invitation-paste end-to-end, narrow screens and a full accessibility pass remain untested. Native virtual gamepad, analog triggers and PS hardware features remain unimplemented. Existing Minecraft acceptance below predates this preset.

The detailed coverage figures below are retained baseline measurements, not updated 0.2 coverage. No exhaustive UI coverage is claimed.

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

Minecraft Java Edition 26.3 now has a scoped installed-game check: inventory, jump/landing, horizontal camera look, W/S movement/release and left strafe were observed through actual phone input. The user also confirmed manual gameplay. See [the Minecraft evidence](docs/compatibility/minecraft-26.3.md) for measured before/after values, untested controls and the distinction between the deployed profile and prepared draft.

Long-duration sessions, multiple phone models/aspect ratios, power loss and process-crash behavior, background/resume cycles, physical simultaneous touch checks in games, battery/CPU/frame/latency benchmarks, broader installed-game compatibility, accessibility audit, persistent pairing/reconnect UX, signing/distribution, driver feasibility, USB/Bluetooth feasibility, and advanced editor coverage. OS input reaches the active application: focus the game after any approval prompt.

## Fresh environment

Install a supported .NET 10 SDK, JDK 17, Android SDK command-line tools, Android platform 35/build-tools 35.0.0/platform-tools. Use the checked-in Gradle wrapper. Set JAVA_HOME and ANDROID_HOME, or place portable tools at the paths used in scripts/env.ps1. The repository's NuGet.Config confines package sources to nuget.org. On a locked-down machine a sandbox may need network/build permission; do not disable vulnerability auditing to make restore pass.
