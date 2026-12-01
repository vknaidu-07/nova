# Construction plan

1. Core ownership and contracts. Test disarming, duplicate events, shared bindings, remapping, cancellation, parser limits. Exit: core checks pass.
2. Secure host and desktop shell. Ephemeral certificate pin, expiring pairing, PC approval, one session, watchdog, emergency stop. Exit: real TLS integration checks pass.
3. Android landscape controller. Pin validation, pairing fields, multi-touch buttons, touchpad, lifecycle disconnect. Exit: debug APK builds and domain checks pass; physical checks separately recorded.
4. Profiles and customization. Versioned shared layouts, persistence, import/export, editors and context switching. Exit: round-trip and migration checks pass.
5. Release preparation and extensions. Hardware/security/compatibility checks, installers and signing; evaluate gamepad, USB, sensors and advanced editors. Exit: release checklist fully verified.

Dependencies: 1 → 2 → 3; shared layout contracts precede editors. Keep implementation sequential until a concrete independent workstream warrants delegation. Rollback: keep each stage separable; never overwrite user layouts during format changes.

## Next six stages — authorized 2026-12-01

Work sequentially and preserve the beta 6 pairing/input baseline. Current release: 0.3.0-beta.6 (Android code 8).

1. Mobile UX: adaptive portrait library/settings/connection, landscape play/editor, clear connection state and accessible targets. No profile/protocol migration. Verify orientation, pairing and keyboard behavior on phone.
2. Layout editor: configurable snap/alignment guides, non-drag alignment controls, binding picker and preview. Keep saved layout v1 compatible and protect undo/history and active input release.
3. Optional preset catalog: fetch bounded HTTPS metadata and profiles on request, verify hashes, preview/install without overwriting custom layouts, allow deletion. APK still contains only the two generic starters.
4. Optional gyro aiming: independent calibrated motion-to-look, sensitivity/inversion/dead zone, explicit enable, foreground/session safety, model and real-sensor checks. Preserve existing steering behavior.
5. Native analog gamepad: research a viable Windows driver/provider, add an explicit optional output mode and validated analog contract, fail closed without a usable provider. Preserve keyboard/mouse mode and STOP releases. Verify with Windows controller APIs; game acceptance requires a deliberate test target.
6. Wider beta preparation: recovery/load/viewport QA, exportable privacy-conscious diagnostics and support/install/privacy guidance; prepare Windows signing with identity/certificate requirements explicit. Do not claim publisher signing or untested games/devices as complete.

Release together after the stages, with a new immutable version and the existing Android signing key. Each stage gets focused verification before the next; do not delete app data, silently install drivers or weaken certificate/input safeguards. Existing beta 6 binaries remain retained for recovery. Native driver installation and publisher signing can require user-controlled Windows/identity steps; prepare concrete work before requesting them.

Stage 1 checkpoint: debug build passed and installed with `adb install -r`; actual Samsung checks passed for portrait library/settings/connection, landscape Play and Back-to-portrait. Reconnect and Scan are visible in the portrait connection panel. No profile schema, pairing implementation or native touch dispatch changed. Original user layouts retained. Device is waiting for the remembered PC receiver, not accepting real input.

Stage 2 checkpoint: Android editor adds Off/Coarse/Fine grids, edge/center guides, keyboard/mouse binding picker, alignment actions, grouped slider undo and a no-input preview. Windows editor adds matching grids/guides, alignment, binding chooser, control-kind editing and a read-only preview. Android build and 59 JVM tests passed; Windows build and 51 integration tests passed; isolated native Windows binding/preview UI check passed without touching real data. On-phone binding picker opened/returned on a newly created temporary `My layout` profile; the preview UI check remains to finish after the user returns. Footer status now explicitly says no-input during edit/preview. Temporary QA profile still needs removal, and the original PS5-style selection should be restored. User unplugged phone for a break; no more phone interactions until they return.

Stage 3 implementation: Android Presets tab and Windows Presets workspace download from a bounded same-origin HTTPS catalog, reject redirects and size/hash mismatches, preview before installing a fresh editable copy, and preserve old customizations. Publisher generates immutable hash-named profiles; website build verifies catalog and payloads. Catalog contains only Minecraft and PS5-style keyboard/mouse layouts; neither is bundled in the APK. Exact publisher files are checked by both app parsers. Runtime display/install checks on phone are deferred during the user's break; canonical catalog URL becomes live with the final deployment. The discovery integration test now uses an ephemeral UDP port while production still uses 47778, avoiding collisions with the user's running receiver.
