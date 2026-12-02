## Xbox mode retention during reconnect — December 2, 2026

User symptom: the phone unexpectedly returned to its keyboard/mouse layout. Source inspection confirmed two reset points: Android cleared the selected output while pausing/retrying, and the receiver selected keyboard/mouse on every new session. During diagnosis NOVA was not the focused phone app and no `Nova.Gamepad.Helper` process was present. Those are observations, not proof of which action/fault caused the reported interruption; the old helper's exact stop reason was not retained.

The receiver now retains the PC-selected output only for the same authenticated remembered phone resuming the same running receiver. Different phones, a fresh pairing and incompatible clients start in keyboard/mouse. A PC restart still starts fresh. Input remains disarmed, held state is cleared and a new session/sequence is required. An already selected but unavailable gamepad stays visibly paused rather than silently becoming keyboard/mouse; attempts to arm without a provider still fail closed. Explicit PC selection of keyboard/mouse is respected on subsequent resumes.

Android preserves only the selected screen during background/retry/STOP; connection, capability, RTT and input permission are cleared. New pairing and Forget PC clear the old selection. STOP still immediately disconnects and prevents automatic retries. Restored native `welcome` messages are accepted without restoring armed state. The native header explains reconnection or missing Xbox support. PC failures now show bounded, predefined queue/timeout/pipe-failure messages instead of a stale ready label; no input history or raw exception payload is added to diagnostics.

Executed checks: **63 Core/receiver checks**, **86 Android JVM checks** and **eight Windows bridge/DPAPI checks**, all passing. New scenarios cover same-phone native resume with unavailable/restarted provider, explicit PC mode changes, isolation from another/incompatible phone, mobile background/network return, stale callbacks, STOP retry suppression, new-PC/forget behavior and helper-loss capability gating. Android app/test builds and lint and the separate Windows companion/helper publish passed. No watchdog, IPC validation, crypto/pairing rule or queue limit was relaxed. Coverage and real cloud latency were not remeasured.

Prepared preview: `artifacts/windows/xbox-reconnect-preview/Nova.Desktop.exe` plus `gamepad-helper`; debug APK remains at `android/app/build/outputs/apk/debug/app-debug.apk`. Evidence: `artifacts/gamepad-trial/reconnect-core-tests.log`, `reconnect-windows-build.log` and `reconnect-android-build.log`. **Physical installation/background-return acceptance is pending the user's pause/NOVA-open response.** Existing phone R fix and running PC preview have not yet been replaced in this checkpoint. Public beta 6 downloads/version/feed are unchanged.

## Native right-stick gesture correction — December 2, 2026

The user later clarified that COD's R/look responded but jumped, stuck or felt delayed. This supersedes any interpretation of the earlier basic-look confirmation as a satisfactory aiming-feel check.

Corrected the native Android pad only. R now starts neutral at the thumb's initial contact instead of immediately applying an off-center deflection; its origin stays fixed during that hold. The cap follows the thumb directly up to its travel limit, without easing. Releasing, canceling, losing focus, disarming or resizing neutralizes the gesture. Existing left-stick center and face/trigger touch targets are retained; stick hit testing now follows the visible circles. Overshooting a stick ring is clamped radially, preserving the original diagonal direction instead of clipping X/Y separately. A multi-pointer event updates all active controls before submitting one complete snapshot, eliminating a fresh-L/stale-R intermediate snapshot. The existing 100Hz output limiter is retained; no new smoothing, transport, driver or desktop change was added.

Validation: debug app/test builds passed; 82 JVM checks passed with zero failures/errors/skips; Android lint completed with zero errors and 28 warnings. Seven focused `GamepadSurfaceTest` checks passed on the physical Samsung (four new: neutral off-center R contact/directional overshoot/release, invisible corner rejection, atomic simultaneous stick updates and resize cancellation; three existing ownership/focus/canvas checks retained). Both packages were installed with `adb install -r`, preserving user data and trust. Evidence: ignored `artifacts/gamepad-trial/aim-feel-build.log` and `aim-feel-device.txt`. Current debug APK: `android/app/build/outputs/apk/debug/app-debug.apk`; public beta 6 artifacts remain unchanged.

The user paused COD for installation. NOVA was reopened after testing, with input off following session reconnection. PC Xbox output must be reselected, then the native pad opened and input explicitly enabled; no new QR is needed for the remembered PC. Manual assessment of the revised COD aiming feel is still pending. No new Wi-Fi/cloud latency or game-frame measurement was performed, so the correction is not a claim that cloud-stream delay has been eliminated.

## Native Xbox-compatible private preview — December 2, 2026

COD via Xbox Cloud Gaming follow-up: the user reported no look from R. A separate local Chromium Gamepad API check identified `Xbox 360 Controller (XInput STANDARD GAMEPAD)`, mapping `standard`, 17 buttons and responsive right-stick axes (observed magnitudes 0.9500/0.6982). No automated game input was sent during diagnosis. After being guided to select **Aiming Input Device → Controller** in COD's lobby and drag R away from center, the user confirmed “Yes — look works now.” This is user-confirmed cloud-game look acceptance, not a full COD control/latency benchmark or an independently observed settings screenshot. No input code change was needed.

Target acceptance: **VERIFIED locally** on the development Windows 11 x64 PC (build 26300) and Samsung SM-M176B/API37 over the existing Wi-Fi session, following explicit approval for HIDMaestro driver/certificate installation. Private preview only; public beta 6 is unchanged. Requirements/system changes: `docs/GAMEPAD_PRIVATE_TRIAL.md`.

- Five isolated checks read actual `XInputGetState`: neutral, independent sticks/triggers, face button/D-pad/full range, reset and controller removal. An initial missing-profile failure was fixed by explicitly loading SDK default profiles before lookup; the corrected run exited 0.
- Actual unprivileged caller → same-user/PID-verified elevated helper → XInput passed. Disarm returned tested inputs to neutral while retaining the device; stopping support removed it. Killing only the controlled unprivileged test parent while input was held also removed the real XInput controller.
- Default Windows suite: five bridge checks plus three protected-storage checks passed. Malformed/reserved frames, wrong peers, replay and stale state are rejected; silence/disconnect neutralize and remove the recorded device. Real-driver checks require separate explicit flags and never run by default or in CI.
- Controlled physical phone check, games closed: 1,159 XInput samples over 18 seconds. A/D-pad-up mask 4097; independent LT/RT maxima 232/232; left X/Y magnitudes 21477/20134 and right X/Y 26113/19799. Final state neutral. `phone-xinput-active.json` records the aggregate recovered from the successful tool receipt after the monitor file was reused, not an untouched original trace.
- Separate minimized idle check: 2,225 samples over 35 seconds, all buttons/axes/triggers neutral. This is not a long-session or latency benchmark.
- Core receiver: 61 passed, including provider availability changing during a paired session. Android JVM: 80 passed. Latest native pad device run: three passed (independent touch/release, focus/disarm requiring fresh touch, canvas clipping below toolbar). Other functional device results are retained below; four optional performance probes remain skipped. Android debug/test builds and lint and Windows companion/helper builds passed. Fresh coverage percentages were not measured.

The native toolbar initially existed in the view hierarchy but was overdrawn by the canvas; clipping was fixed and observed on the actual phone. The face cluster was shifted clear of RT. Final PC UI was explicitly input off. No user layouts/pairing were cleared; phone updates used `adb install -r`.

Verification summary: builds/type compilation PASS; Android lint PASS (existing warnings remain); automated/native checks PASS as counted above; scoped helper/IPC review and new-source secret-pattern scan found no outstanding issue; diff whitespace check PASS. Coverage was not remeasured. This is ready as a local private-preview checkpoint, not a public release or comprehensive security certification.

Reproduce non-driver checks with `dotnet run --project tests/Nova.Core.Tests` and `dotnet run --project tests/Nova.Desktop.Tests`. After an explicitly approved provider setup, the latter accepts `-- --xbox-real-check` or `-- --xbox-parent-loss` for isolated real-driver checks with games/other controllers closed. Build the helper first using the pinned preparation script. These checks establish local XInput operation, not every-game/Xbox console compatibility, rumble, end-to-end latency or a complete security audit. Broader multi-device/load/suspend/recovery checks remain pending.

## Fullscreen left edge — December 2, 2026

Fixed the visible 100px left strip on the Samsung by applying fullscreen safe insets to the rail actions/canvas instead of padding the entire surface. Before/after screenshots are both 2340×1080; the former blank strip now matches the rail background from top to bottom. Menu, Gyro and STOP bounds are unchanged, keeping actions clear of the physical camera cutout. Debug build/lint passed; updated in place and visually checked on the phone. Only layout modifiers changed; input callbacks and saved controls were untouched.

## Six-stage preview — physical phone checks, December 2, 2026

Samsung SM-M176B, Android API37. Updated the debug app/test package using `adb install -r`; existing data and remembered pairing remained intact.

- 22 functional device checks passed: 8 existing touch/canvas, 6 layout storage/deletion, 2 trusted-connection, 2 steering, 2 gyro-aiming and 2 new native-gamepad surface checks. The first runner summary included four assumption-skipped performance probes in its 24-test count; those probes were not enabled and are not counted as passes. The two new gamepad checks ran separately and passed. No new latency/battery/long-session claim follows.
- Observed portrait library/settings, landscape editor, explicit no-PC-input editor preview, calibrated gyro reticle and unobstructed PS5-style fullscreen safety rail. The user physically turned/tilted the phone and confirmed horizontal/vertical preview directions.
- Verified optional preset preview, installation as a fresh editable copy and confirmed removal on the phone using exact hash-verified publisher bytes in the app's offline cache. A byte-mismatched test copy was rejected. The canonical live catalog is not deployed yet; this is offline UI/integrity evidence, not successful online-download evidence.
- Observed mobile help and diagnostics review. Did not save/upload a diagnostics file. Report-field privacy is covered by JVM/Core allowlist tests.
- Removed our temporary `My layout` and newly installed QA Minecraft copy. Compared saved JSON before/after: exactly the user's original Browser 2048 and PS5-style layouts remain, byte-for-byte unchanged. Restored the original PS5-style selection. Left NOVA connected in diagnostic mode with real PC input off.

At that earlier checkpoint, native provider and real XInput checks had not yet run. The newer section above records the later explicit system-change approval and successful native checks. Gyro aiming in a real focused game, broader device/accessibility and long-duration checks remain separate.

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
