# NOVA

Your Phone. Your Controls. Your Game.

NOVA turns an Android phone into a local Windows keyboard/mouse controller. Public beta **0.3.0-beta.5** includes a signed Android APK, a self-contained Windows installer, trusted-PC reconnection and online update checks. The Windows beta is currently unsigned. See [BUILD_STATUS.md](BUILD_STATUS.md) for verification and remaining product work.

## Install and connect

Download both apps at [the NOVA website](https://nova-vknaidu-07s-projects.vercel.app/). Android 8+ and Windows 11 x64 are supported targets.

1. Install the Windows companion and the Android APK. Keep both devices on the same private Wi-Fi.
2. On the phone, choose Connect PC → Scan PC QR. Leave **Remember this PC** enabled for automatic reconnection. Pasting the single PC invitation is the camera-free alternative.
3. Approve the phone in the prominent PC banner, then choose Next. Invitations expire after two minutes and are single-use.
4. Future companion restarts and returning to the phone app reconnect without another QR or approval. Local discovery finds a changed PC address when the LAN allows it. Every new session starts with real input **off**; enable it on PC when ready to play.
5. PC Stop input / Ctrl+Alt+F12 releases input and pauses remembered reconnections until **Allow reconnect** is chosen. The phone's STOP pauses its retries until **Reconnect** is chosen. Connection offers **Forget remembered phones**; the phone offers **Forget PC**.
6. Android Settings → App updates and the PC **Updates** page check online for new releases. Downloads/installations require the user's approval; no USB is needed for public release updates. Keep the same Android signing key for future releases.

Windows may request a firewall decision. Permit NOVA on your intended private network. It does not change firewall rules or require administrator privileges. If discovery is blocked, the saved address and QR remain available. Some games, elevated apps and anti-cheat systems reject synthetic keyboard/mouse input; compatibility is not universal.

## Workspace

Welcome → Connect → Next opens Overview, Connection, Layouts, Input test and Updates. With remembered phones, later PC launches open Overview directly. The phone has a layout library, a separate fullscreen Menu/STOP rail, editable controls and optional calibrated gyro steering. Both apps share the NOVA theme and red controller-outline logo. Design refinements are a separate follow-up.

## Customize

Fresh installs include Touchpad + Keyboard and Joystick controller. Optional Minecraft and PS5-style layouts are separate website downloads; import their JSON from Library → Import preset. Edit → drag a button, choose Circle or Rounded, change its label/binding, resize, adjust opacity, add/copy/delete, undo/redo, then Save. On foot and Driving are manually selected contexts with separate bindings. Labels can be hidden. Full enters immersive play.

Browser 2048 and Minecraft were used for earlier physical keyboard/mouse acceptance checks. Refocus the game after using PC controls; input goes to the active application. These checks do not establish compatibility with every game.

PC: Profiles & layouts → edit the canvas and numeric properties → Save. Import/export uses the same versioned JSON on both platforms. Send layout to phone transfers a validated profile over the active encrypted connection and disarms input. The phone stores it as a new profile to preserve existing layouts.

Bindings use Windows virtual-key values (`key:87` = W, `key:32` = Space) or `mouse:left`, `mouse:right`, `mouse:middle`. Basic local profiles have no account, subscription, or artificial count limit.

## DualSense-style preset

Circular face buttons, D-pad, left WASD movement stick with dead zone/diagonals, right camera stick, touchpad, L1/L2/R1/R2, L3/R3, Create, Options, Home and M-position controls. L2 is right click; R2 is left click. Open Bindings on the phone for the complete keyboard/mouse mapping. These are editable PC bindings, not native PS5 gamepad output. Adaptive triggers, controller audio, microphone/mute integration and native analog axes are not implemented. M sends the map key; it does not mute the microphone.

QR decoding stays on-device; scanning imports the trusted PC certificate pin and starts a fresh session. Remembered credentials are encrypted with Android Keystore and Windows current-user DPAPI. PC identity persists across normal restarts. Discovery never replaces the saved certificate pin. USB controller transport is not implemented.

## Build and verify (PowerShell)

Local SDKs are under `.tools` and build caches under `.local`; neither is committed.

```powershell
. ./scripts/env.ps1
./scripts/build.ps1 -Android -Publish
# Optional: connected, unlocked phone with USB debugging authorized
./scripts/test-device.ps1
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

Pinned baseline: .NET SDK 10.0.404, Java 17, Gradle 8.11.1, AGP 8.9.2, Kotlin/Compose compiler 2.1.20, compile/target SDK 35. `android/gradlew.bat` is also included with a distribution checksum. SDK installation for a fresh checkout is documented in TESTING.md.

Architecture: ARCHITECTURE.md. Wire protocol: API_PROTOCOL.md. Full product specification: PRODUCT_REQUIREMENTS.md. Work stages: DEVELOPMENT_ROADMAP.md.
