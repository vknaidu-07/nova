# NOVA

Your Phone. Your Controls. Your Game.

NOVA turns an Android phone into a local Windows keyboard/mouse controller. This is a development build, with an installed and physically tested Android application and a self-contained Windows companion. See BUILD_STATUS.md for evidence and remaining release gates.

## Run

1. Start `artifacts/windows-ui-preview/Nova.Desktop.exe` (keep the whole folder together). Close the earlier companion first so only one receiver uses port 47777.
2. Install `artifacts/android/NOVA-debug.apk` on an Android 8+ phone. This APK is debug-signed, not a store release.
3. Connect both devices to the same private Wi-Fi network. On the phone choose Connect → Scan PC QR and scan the companion. Allow camera access when asked. No fingerprint or code typing. Alternatively, copy the single pairing invitation on PC and paste it into Connect on the phone.
4. Approve the phone on the PC. The QR invitation expires after two minutes and can be used once; Refresh QR creates a new invitation. Restarting the companion changes its certificate: pair again.
5. Start in diagnostic mode. To test real input, enable input on the Connection tab, open Input test, and click its test area before pressing controller buttons. Every held key should have matching DOWN/UP events.
6. Use the red emergency stop or Ctrl+Alt+F12 on the PC to revoke the connection and release inputs. The phone STOP button disconnects; the host also releases on timeout/disconnect.

Windows may request a firewall decision. Permit local access only on the private network you intend to use. NOVA does not change firewall settings or require administrator privileges. Some games, elevated applications, and anti-cheat systems do not accept SendInput; no compatibility bypass is provided.

## UI preview

The desktop opens Welcome → Connect → Next → workspace. Once approved, Next opens Overview, Connection, Layouts and Input test. Layout studio is also available offline. The phone opens its layout library; use Play or Edit on a saved layout. Fullscreen Menu and STOP have a separate left rail and do not cover controls. Both native apps use the shared charcoal theme and Poppins typeface. See docs/UI_REFRESH.md for scope and verification.

## Customize

Phone: tap the profile name → + DualSense-style preset for the new controller. Edit → drag a button, choose Circle or Rounded, change its label/binding, resize, adjust opacity, add/copy/delete, undo/redo, then Save. On foot and Driving are manually selected contexts with separate bindings. Labels can be hidden. Full enters immersive play.

For a no-install browser test: open https://gabrielecirulli.github.io/2048/ (currently redirects to play2048.co) on the PC, tap the profile name → + Browser 2048 preset on the phone, pair and enable input, then click the game page and use the four arrows. Physical phone gameplay was verified. Refocus the game after any desktop approval prompt; keyboard input goes to the active application.

PC: Profiles & layouts → edit the canvas and numeric properties → Save. Import/export uses the same versioned JSON on both platforms. Send layout to phone transfers a validated profile over the active encrypted connection and disarms input. The phone stores it as a new profile to preserve existing layouts.

Bindings use Windows virtual-key values (`key:87` = W, `key:32` = Space) or `mouse:left`, `mouse:right`, `mouse:middle`. Basic local profiles have no account, subscription, or artificial count limit.

## DualSense-style preset

Circular face buttons, D-pad, left WASD movement stick with dead zone/diagonals, right camera stick, touchpad, L1/L2/R1/R2, L3/R3, Create, Options, Home and M-position controls. L2 is right click; R2 is left click. Open Bindings on the phone for the complete keyboard/mouse mapping. These are editable PC bindings, not native PS5 gamepad output. Adaptive triggers, controller audio, microphone/mute integration and native analog axes are not implemented. M sends the map key; it does not mute the microphone.

QR decoding stays on-device; scanning imports the trusted PC certificate pin rather than removing certificate verification. Scanning pauses an existing session and reconnects with a fresh invitation. Neither persistent trust/reconnect nor USB controller transport is introduced in this preview.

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
