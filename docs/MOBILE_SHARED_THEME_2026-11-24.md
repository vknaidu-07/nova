# Mobile shared theme — 2026-11-24

User requested that the existing Windows theme continue through the mobile app. This pass preserves the desktop work and changes Android presentation only.

| Before | After | Why |
| --- | --- | --- |
| Warm charcoal and gold mobile palette | Windows charcoal/red tokens from `design/nova-theme.json` | Consistent identity across both apps |
| Poppins throughout | Inter body/buttons, Manrope headings | Matches the Windows type hierarchy using bundled licensed fonts |
| Gold links, round action buttons and default Material container colors | Readable red links, darker red primary fills, 8 dp button corners, explicit neutral containers | Consistent contrast and button styling across library, preferences, pairing and editor |
| Gold canvas pressed state and stick caps | Red pressed state, neutral matte stick caps and shared off-white text | Carries the theme into native game controls without adding animation or changing hit targets |
| Cyan launcher mark | Red NOVA mark on charcoal | Removes the remaining old accent |

## Verification

- Built debug app, unit tests, lint and instrumentation APK successfully.
- 14 JVM unit tests passed; five existing device touch/clipping tests passed on Samsung SM-M176B.
- Lint: zero errors, ten warnings.
- Updated the clipping test's expected canvas background to #0B0B0C; all event assertions unchanged.
- MainActivity is identical to the baseline after removing the newly added button shape/color arguments. All nine network, storage and domain source files are byte-for-byte unchanged.
- ControllerSurface touch handling, release and detach suffix is identical to baseline. Existing stick/input calculations and normalized geometry are unchanged.
- Inspected library, settings, pairing, normal controller, fullscreen and editor on the physical phone. Menu/STOP remain in the separate left rail, clear of all 22 preset controls.
- Primary button text contrast: 4.97:1. Red link text on background: 4.75:1. Secondary text on surface: 7.09:1.
- Installed with `adb install -r`; did not clear app data or uninstall NOVA. Visual review loaded a new DualSense-style preset through its existing action; prior layouts were retained.
- Screenshots saved under `artifacts/evidence/mobile-shared-theme`. APK saved as `artifacts/android/NOVA-shared-theme-debug.apk` and the existing `NOVA-debug.apk` artifact updated.

No live PC pairing or game-input check was repeated for this color/font-only update. No connection, mapping, persistence or safety logic changed. The UI source and bundled font licenses are included in the shared-theme checkpoint; APKs and screenshots remain local build artifacts.
