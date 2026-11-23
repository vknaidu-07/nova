# Changelog

## 0.2.0 development

- QR-first pairing with on-device camera scan and single-invitation paste fallback; no fingerprint/code typing. Existing certificate pinning, one-use expiry and PC approval remain.
- Compact mobile toolbar and actual host live/disarmed status in heartbeat replies.
- Editable circular buttons with matching circular touch areas in the Android player; shape preview and editing on Windows.
- DualSense-style keyboard/mouse preset with 22 controls, two functional sticks, touchpad, D-pad, face/shoulder buttons and explicit PC mappings. Native PS5 output/adaptive triggers/audio remain unavailable.
- Preserved existing profiles and verified the update on the Samsung; user confirmed QR pairing without typing.
- 40 C# checks, 14 Android JVM checks and five on-device checks passed. New coverage includes invitation validation, profile compatibility, dead zone/diagonals, circular hit testing and stick cancellation release. Earlier coverage percentages are not a new measurement for this version.

## 0.1.0 development

- Android landscape keyboard/mouse controller and Windows companion.
- Certificate-pinned encrypted pairing with PC approval, expiry and attempt limits.
- Input ownership, diagnostics, heartbeat timeout, emergency stop and global stop shortcut.
- Shared profiles/contexts, SQLite persistence, layout editors, import/export and encrypted PC-to-phone transfer.
- Real Samsung/Windows pairing and input checks; executable safety suite and Android contract tests.
- Verified 2048 browser gameplay with the connected phone and bundled arrow controller.
- Fixed Windows TLS key support, UI contrast, shutdown reentrancy, native canvas clipping and older-Android import compatibility.
