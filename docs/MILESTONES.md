# NOVA milestones

## 2026-11-23 — First working phone-to-PC controller

Status: verified development milestone, preview 0.1.0. Implementation checkpoint: `980e5d4`.

The connected Samsung SM-M176B running Android 17 controlled Windows over a certificate-pinned, authenticated Wi-Fi WebSocket session. Real Windows keyboard press/release, held input, mouse input, and desktop-to-phone layout transfer were observed. The user then played 2048 using NOVA's bundled arrow profile. Chrome reported arrow releases and the visible board reached score 52 with merged tiles; the user confirmed that it worked.

Verification: 37 C# core/storage/TLS checks, nine Android JVM checks and three device instrumentation checks passed (49 total). Production C# line coverage: core 97.65%, host 96.75%, storage 100%; these percentages exclude UI and Android coverage. Android build/lint passed with zero lint errors and ten warnings. See TESTING.md for scope and limitations.

Delivered: Android APK, self-contained Windows preview and ZIP, native controller surface, immersive mode, secure pairing with PC approval, diagnostic/live input selection, emergency release, shared versioned layouts, SQLite persistence, basic editors on both platforms, manual contexts, import/export and encrypted profile transfer.

Not complete: the full universal-platform specification, virtual gamepad integration, automatic reconnection, advanced editing, sensors, production USB/Bluetooth, broad game/device compatibility, release signing and installers. Optional cloud/community/business features remain future work. No revenue outcome is established by this technical milestone.

The user requested a stopping point as their current usage limit approached, with development to resume in the next session. No further implementation or device changes should be started until they resume.
