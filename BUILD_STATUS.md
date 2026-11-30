# NOVA build status

## Current — 0.3.0-beta.6 (2026-12-01)

Public beta now includes trusted PC reconnection and online update support. See [docs/RECONNECTION.md](docs/RECONNECTION.md) and [docs/ANDROID_ONLINE_UPDATES.md](docs/ANDROID_ONLINE_UPDATES.md). Android versionCode 8 uses the existing release signing key; Windows is a self-contained, per-user, unsigned x64 installer. Both public downloads and live feeds are hosted with the landing page.

New reconnects always start disarmed, with fresh sessions. PC identity and remembered-phone metadata are protected with Windows DPAPI; Android credentials use Keystore AES-GCM. Automatic foreground retry, changed-address LAN discovery, explicit STOP pause, forget/revoke and corrupt-identity recovery are implemented. No native analog gamepad or USB input transport has been added. The touch/mouse input path and UI theme remain as before.

Validation: 49 C# core/storage/TLS/discovery/update integration tests, 53 Android JVM tests, three Windows DPAPI persistence/recovery checks; debug APK, instrumentation APK and Windows build succeed. Android debug lint has zero errors and 22 warnings (including existing dependency and legacy icon warnings). 22 on-device checks passed on the Samsung SM-M176B, including the two new isolated Keystore tests. Real-phone checks confirmed automatic reconnection after a full companion restart and phone app return, explicit PC STOP denial, and user-triggered resumption with input off. The final beta 6 in-place phone upgrade retained the remembered PC and existing layouts, then reconnected automatically. Earlier physical Minecraft/2048/gyro evidence below belongs to those earlier builds.

Remaining product work: physical Wi-Fi recovery/device-matrix and sustained play QA, real racing-game gyro acceptance, Windows publisher code signing, wider game compatibility, final support/privacy/download guidance and subsequent design refinements. True analog gamepad output remains a future architecture feature.

## Historical checkpoints


Development version 0.2.0 — QR pairing and DualSense-style keyboard/mouse preset installed and checked. The full universal platform is NOT release complete.

Milestone recorded on 2026-11-23. Development resumed for Minecraft hardware testing; basic keyboard/mouse acceptance and user-confirmed manual play are recorded in docs/compatibility/minecraft-26.3.md. Resume guidance is in NEXT_SESSION.md; milestone history is in docs/MILESTONES.md.

## UI refresh checkpoint

UI-only redesign completed using the supplied local design guidance. Shared charcoal/warm-accent theme and Poppins font; mobile library with real layout thumbnails and a dedicated fullscreen Menu/STOP rail; desktop welcome/connect/Next flow and full workspace navigation. The user confirmed Next opened the workspace. Operational source hashes and touch dispatch/release code remained unchanged. Existing 40 C#, 14 JVM and five device checks passed. See docs/UI_REFRESH.md for evidence and remaining accessibility/viewport checks.

Current desktop UI package: `artifacts/windows-ui-preview/Nova.Desktop.exe`; ZIP `artifacts/NOVA-Windows-x64-0.2-UI-preview.zip`. Updated APK remains `artifacts/android/NOVA-debug.apk`. Original 0.2 preview is retained separately.

## Preview 0.2 checkpoint

- QR scan + PC approval connected the real Samsung without fingerprint/code typing; user confirmed, and host/phone connection state agreed. One pasted invitation is the camera-free fallback.
- Compact mobile toolbar, explicit TEST/LIVE status, circular button editing and matching circle hit testing, and a 22-control DualSense-style PC preset. Two sticks produce WASD and relative mouse look; triggers produce left/right clicks. These are not native gamepad axes or PS5 hardware features.
- 40 C# checks, 14 Android JVM checks, five on-device checks passed (59 total). Android lint: zero errors, ten warnings. Current Windows dependencies reported no known vulnerabilities. Earlier coverage percentages below belong to the 0.1 baseline, not a fresh 0.2 measurement.
- Actual phone preset screenshot reviewed; PC received stick press/release and mouse movement in diagnostic mode. Original Minecraft evidence is for the earlier keyboard profile; this new preset was not independently tested in Minecraft.
- Running companion: `artifacts/windows-0.2-preview/Nova.Desktop.exe`. ZIP: `artifacts/NOVA-Windows-x64-0.2.0-preview.zip`. Updated APK: `artifacts/android/NOVA-debug.apk`. Session left connected and disarmed for user control.
- Remaining finish checks: broader aspect ratios, accessibility/utility touch targets, sustained physical simultaneous-stick play, camera-denial UI, camera-free paste end-to-end and game compatibility. See docs/UI_UX_0.2.md for the scoped review.

## Implemented and verified

- Native Android Kotlin/Compose landscape controller; independent pointer ownership, keyboard/mouse bindings, labels, trackpad and manual contexts.
- Windows .NET 10 companion with diagnostic receiver, SendInput backend, explicit arming, emergency release, global stop shortcut, and safe session cleanup.
- TLS certificate pinning, expiring/single-use pairing, PC approval, attempt/size/rate limits, ordered sessions, heartbeat timeout and pending-approval revocation.
- Common layout JSON, validation, SQLite storage, import/export and basic editors on both platforms.
- Encrypted desktop-to-phone profile transfer, preserving existing phone layouts under new IDs.
- 37 passing C# core/storage/TLS integration checks; nine passing Android JVM checks; three passing instrumented checks on the connected Samsung SM-M176B / Android 17.
- Actual direct Wi-Fi pairing and Windows DOWN/UP events for W/A/D/S, held S, right mouse button, and user trackpad movement observed. Profile transfer and phone save observed.
- Browser-game acceptance VERIFIED: user played 2048 with the phone; Chrome reported real ArrowDown/ArrowRight/ArrowLeft release events, and the board visibly merged tiles with score 52. A separate direct browser key press was used only as a diagnostic control, before the successful phone-play observation.
- Measured production-module line coverage: core 97.65%, host 96.75%, storage 100%. Desktop/Android UI are outside that coverage report.

## Latest additions under final device review

- Immersive play mode and bundled Browser 2048 profile saved and visually verified on the Samsung. Updated landscape pairing form built and installed in 0.1 (superseded by QR-first pairing); manual approval was verified on both devices, with the phone displaying Connected and 11 ms instantaneous RTT.
- Readable Material content colors, single-line fingerprint entry, and a two-column pairing form with explicit error messages.
- Saved public PC address/fingerprint and last profile, without storing pairing codes.
- One undo step per mobile drag and a responsive desktop editor toolbar.
- Bundled Browser 2048 arrow-key profile; separate Breakout profile in contracts.
- Safe manual instrumentation script that leaves app data installed.

## Artifacts and commands

- Android build source: `android/app/build/outputs/apk/debug/app-debug.apk`; copy for sharing: `artifacts/android/NOVA-debug.apk`.
- Updated self-contained companion: `artifacts/windows-0.2-preview/Nova.Desktop.exe` (keep its complete folder). The earlier `artifacts/windows` build may still be running so it is not overwritten mid-session.
- Run `. ./scripts/env.ps1`, then `./scripts/build.ps1 -Android -Publish` after closing the companion if publishing to the original output directory.
- Device checks: `./scripts/test-device.ps1`.
- Test evidence: TESTING.md and docs/TDD_EVIDENCE.md. Detailed local reports/logs are under `.local` and Android build report directories.

## Current blockers / limits

- The initial browser approval-policy block was resolved after the user selected Ask for approval. 2048 gameplay was then verified. Active-window focus is required; approval prompts or switching back to Codex redirect OS input away from the game.
- Minecraft Java Edition 26.3 basic input was verified on the connected phone, with remaining controls and simultaneous-touch checks pending. Neither this nor browser-game verification establishes broad PC-game compatibility or an input-to-game latency benchmark.
- APK is debug-signed. Windows builds are unsigned portable folders, not a signed installer.
- Pairing is per companion launch. Automatic reconnection/persistent pairing credentials are not implemented.

## Remaining product work

Maintained virtual gamepad backend evaluation and analog controls; reliable game/process profile selection; expanded contexts/editor functions (multi-select, rotation, icons, shapes, alignment guides, zoom); gestures/toggles/chords; sensor aiming/steering; accessibility audit; production USB/Bluetooth; compatibility matrix; signing/installers; sustained security/performance/battery/latency review. Cloud/community/payment features remain deferred and optional.

Do not label the complete original specification finished on the strength of the first working milestone. Preserve existing layouts and distinguish measured evidence from pending checks.
