# NOVA milestones

## 2026-11-23 — First working phone-to-PC controller

Status: verified development milestone, preview 0.1.0. Implementation checkpoint: `980e5d4`.

The connected Samsung SM-M176B running Android 17 controlled Windows over a certificate-pinned, authenticated Wi-Fi WebSocket session. Real Windows keyboard press/release, held input, mouse input, and desktop-to-phone layout transfer were observed. The user then played 2048 using NOVA's bundled arrow profile. Chrome reported arrow releases and the visible board reached score 52 with merged tiles; the user confirmed that it worked.

Verification: 37 C# core/storage/TLS checks, nine Android JVM checks and three device instrumentation checks passed (49 total). Production C# line coverage: core 97.65%, host 96.75%, storage 100%; these percentages exclude UI and Android coverage. Android build/lint passed with zero lint errors and ten warnings. See TESTING.md for scope and limitations.

Delivered: Android APK, self-contained Windows preview and ZIP, native controller surface, immersive mode, secure pairing with PC approval, diagnostic/live input selection, emergency release, shared versioned layouts, SQLite persistence, basic editors on both platforms, manual contexts, import/export and encrypted profile transfer.

Not complete: the full universal-platform specification, virtual gamepad integration, automatic reconnection, advanced editing, sensors, production USB/Bluetooth, broad game/device compatibility, release signing and installers. Optional cloud/community/business features remain future work. No revenue outcome is established by this technical milestone.

The user requested a stopping point as their current usage limit approached, with development to resume in the next session. No further implementation or device changes should be started until they resume.

## 2026-11-23 — Minecraft basic input acceptance

The user resumed development and supplied an open Minecraft Java Edition 26.3 installation. Actual phone input opened/closed inventory, jumped and landed, turned the camera, moved forward/backward with stable positions after release, and strafed left. The user then took over and confirmed manual gameplay worked. Right strafe and the remaining game controls were not independently checked in-game. See [the scoped compatibility evidence](compatibility/minecraft-26.3.md). The product remains a working preview with substantial UI/UX, customization and release work pending.


## 2026-11-23 — QR pairing and controller UX preview 0.2

Replaced fingerprint/code typing with QR scanning and a one-invitation paste alternative while preserving exact certificate pinning, expiring one-use invitations and PC approval. User confirmed real camera pairing. Added circular controls, a compact phone toolbar, live/disarmed status and a DualSense-style keyboard/mouse preset with functional WASD/camera sticks and left/right click triggers. Original layouts survived the update. Verification: 40 C#, 14 JVM, five device checks passed; Android lint zero errors/ten warnings. The new preset's transport was observed in diagnostic mode; native PS5 output/hardware effects and game-specific acceptance remain pending. This checkpoint conserves the remaining usage for the user's next iteration.


## 2026-11-23 — Shared native UI and unobstructed fullscreen

A presentation-only checkpoint: shared charcoal/warm-accent/Poppins design, mobile layout library, fullscreen Menu/STOP rail, desktop welcome/connect/Next flow and sidebar workspace. User confirmed Next reached all workspace destinations. Actual phone fullscreen showed R2 unobstructed. Operational files and touch handling stayed unchanged; existing 59 checks passed. Remaining visual/accessibility limits and artifacts are recorded in UI_REFRESH.md.
