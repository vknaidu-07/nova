# NOVA build status

Development version 0.1.0 — first physical controller milestone verified. The full universal platform is NOT release complete.

Milestone recorded on 2026-11-23. Development paused at the user's request for their next usage period. Resume from NEXT_SESSION.md; milestone history is in docs/MILESTONES.md.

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

- Immersive play mode and bundled Browser 2048 profile saved and visually verified on the Samsung. Updated landscape pairing form built and installed; manual approval was verified on both devices, with the phone displaying Connected and 11 ms instantaneous RTT.
- Readable Material content colors, single-line fingerprint entry, and a two-column pairing form with explicit error messages.
- Saved public PC address/fingerprint and last profile, without storing pairing codes.
- One undo step per mobile drag and a responsive desktop editor toolbar.
- Bundled Browser 2048 arrow-key profile; separate Breakout profile in contracts.
- Safe manual instrumentation script that leaves app data installed.

## Artifacts and commands

- Android build source: `android/app/build/outputs/apk/debug/app-debug.apk`; copy for sharing: `artifacts/android/NOVA-debug.apk`.
- Updated self-contained companion: `artifacts/windows-preview/Nova.Desktop.exe` (keep its complete folder). The earlier `artifacts/windows` build may still be running so it is not overwritten mid-session.
- Run `. ./scripts/env.ps1`, then `./scripts/build.ps1 -Android -Publish` after closing the companion if publishing to the original output directory.
- Device checks: `./scripts/test-device.ps1`.
- Test evidence: TESTING.md and docs/TDD_EVIDENCE.md. Detailed local reports/logs are under `.local` and Android build report directories.

## Current blockers / limits

- The initial browser approval-policy block was resolved after the user selected Ask for approval. 2048 gameplay was then verified. Active-window focus is required; approval prompts or switching back to Codex redirect OS input away from the game.
- No installed PC games were available. Browser-game verification does not establish broad PC-game compatibility or an input-to-game latency benchmark.
- APK is debug-signed. Windows builds are unsigned portable folders, not a signed installer.
- Pairing is per companion launch. Automatic reconnection/persistent pairing credentials are not implemented.

## Remaining product work

Maintained virtual gamepad backend evaluation and analog controls; reliable game/process profile selection; expanded contexts/editor functions (multi-select, rotation, icons, shapes, alignment guides, zoom); gestures/toggles/chords; sensor aiming/steering; accessibility audit; production USB/Bluetooth; compatibility matrix; signing/installers; sustained security/performance/battery/latency review. Cloud/community/payment features remain deferred and optional.

Do not label the complete original specification finished on the strength of the first working milestone. Preserve existing layouts and distinguish measured evidence from pending checks.
