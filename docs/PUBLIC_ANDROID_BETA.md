# Public Android APK — 0.3.0-beta.4

This is a signed, non-debuggable Android beta for direct download. It requires Android 8.0+ and the existing Windows NOVA companion on the same Wi-Fi network. It is not a standalone PC receiver and does not introduce native gamepad output.

## Download contents

- `artifacts/public/NOVA.apk`: stable download filename for the landing page.
- `artifacts/public/NOVA-0.3.0-beta.4.apk`: versioned copy of the same APK.
- `artifacts/public/presets/minecraft.nova.json` and `ps5-style.nova.json`: optional separate layout downloads.
- `artifacts/public/SHA256SUMS.txt`: checksums for the download files.

Fresh installations seed exactly **Touchpad + Keyboard** (mouse surface, mouse buttons and a QWERTY keyboard layer) and **Joystick controller** (generic WASD/mouse sticks and editable buttons). No Minecraft, console-style, browser-game or contract-fixture JSON is included in APK assets. The development shortcut menus have been removed. The generic joystick is keyboard/mouse based, as the existing input architecture supports.

Users can create a layout, edit labels/bindings/geometry, choose a button/stick/touchpad type, save, duplicate, import and export. Optional downloaded presets are installed through Library → Import preset → Play. There is no remote preset store, automatic download service or landing page in this change.

Existing installations retain their saved profiles. Starter initialization is transactional and occurs only on an empty database. Installing this app does not import profiles from the developer's phone.

## Build and verify

Run `./scripts/build-public-apk.ps1` on the current Windows development machine. It uses the local toolchain, builds the release, runs Android unit tests/lint, verifies the APK signature and manifest, checks that development presets/shortcuts are absent, and copies only public download files into `artifacts/public`.

Release signing uses a private PKCS12 key in `.local/android-release-signing/nova-release.p12`. Its random password is protected with Windows DPAPI in `password.dpapi`; it is not stored in source or the public download folder. Keep this signing material safe: future updates must use the same key. DPAPI recovery depends on the current Windows account; retain a secure signing-key/password recovery backup before migrating development machines. Never upload the signing directory to the landing page.

The public key differs from the earlier debug APK's key. Android will not install it as an update over that debug-signed app. Do not uninstall the developer's existing app or clear its data to test distribution. Use the isolated `novaApplicationId` build property for fresh-install QA, or export existing layouts before a deliberate manual migration.

Example isolated QA build:

```powershell
. ./scripts/env.ps1
& ./.tools/gradle-8.11.1/bin/gradle.bat -p android -PnovaApplicationId=io.nova.controller.installcheck assembleDebug assembleDebugAndroidTest
```

This property is for QA only. The distributable build uses package ID `io.nova.controller`, versionCode 6, and versionName `0.3.0-beta.4`. Windows input operations are unchanged.

Beta 2 added online update checks from the library and Settings. The website now provides a public download, while the APK's update-feed address is still unset. See [ANDROID_ONLINE_UPDATES.md](ANDROID_ONLINE_UPDATES.md) for feed activation and publishing. The APK can be shared and installed manually without USB.

Beta 3 adds optional motion steering with calibration, a live preview, A/D or arrow-key bindings, configurable turn/center angles and reversal. It starts disabled and uses the existing keyboard protocol; no Windows update or analog gamepad driver is required. See [GYRO_STEERING.md](GYRO_STEERING.md). Verification: 48 JVM tests, 10 device tests, zero lint errors, and a user-confirmed physical left/right preview on the Samsung SM-M176B. The public release signature and absence of bundled game presets were verified.

Beta 4 adds Delete to custom/imported/duplicated layout cards and the editor, with a named confirmation. Starter IDs remain protected; deleting the active layout selects a valid fallback and clears its editing history. Deleting the last legacy custom layout creates a usable generic fallback in the same database transaction. The native launcher/header logos reuse the website's exact SVG path and color. Six isolated on-device storage/install tests passed, including deletion persistence, starter protection and last-layout fallback. See [LAYOUT_DELETION_AND_BRANDING.md](LAYOUT_DELETION_AND_BRANDING.md).

## Verification recorded for beta 1

- Signed release built successfully; APK Signature Scheme v2 verified and manifest confirmed non-debuggable.
- APK contents check passed: no bundled game presets or development shortcuts.
- 31 Android JVM tests passed. Release lint completed with 11 warnings and no errors.
- 11 device tests passed in the isolated QA package, including eight existing touch tests and three installation tests.
- Fresh-install library screenshot and SQLite data confirmed exactly the two generic starter layouts. Evidence is under `artifacts/evidence/public-install` (local, ignored).
- The temporary QA packages were removed after verification; the original development installation and its data were preserved.
