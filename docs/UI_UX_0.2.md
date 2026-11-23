# Preview 0.2 design and target review

Purpose: pair a phone quickly and reach a familiar controller surface with minimal setup. Audience: local PC players using a landscape Android phone. Tone: quiet gaming instrument, dark neutral surface, cyan status, muted face-button accent colors, clear red STOP. Reference: Sony's official DualSense control diagram at https://controller.dl.playstation.net/controller/lang/gb/2100002.html. This is a NOVA keyboard/mouse preset, not Sony software or native PS5 emulation.

## Checkable constraints

- Phone first viewport presents controller, connection status, profile selection, Connect, Edit, Full and STOP; presets belong in the profile menu.
- QR scan is the primary pairing action, on-device decoding, explicit PC approval. Paste one invitation as fallback. Fingerprint/code are absent from normal phone setup.
- Circular face buttons use identical rendered/touch radii; movement stick supports neutral, diagonal and release; right stick supports hold-to-look. Utility mappings are disclosed in Bindings.
- Preserve saved profiles and existing JSON defaults. Import/transfer round-trips shape/kind metadata on both current apps.
- Target reviewed phone: 2340x1080 landscape Samsung. Desktop preview created at 900x850 logical WinForms size, with scrolling on smaller available areas.

## Rendered and functional observations

Actual phone image: `artifacts/evidence/0.2/phone-dualsense.png`. Inspected: circular face buttons, visible shoulder/click labels, separate lower thumbsticks, no controller painting over toolbar, connected TEST state, preserved profiles. Desktop QR view was inspected before/after spacing correction; its instruction text was shortened and panel/window expanded. Consumed QR is cleared. Its vertical panel may scroll; scrolling can move the NOVA heading above the visible area.

Camera scan success was user-confirmed and independently matched host/phone connection state. PC diagnostics received new stick WASD transitions/releases and relative mouse movement. New preset gameplay was not independently verified. Empty/new storage selects the new preset in code; this was not exercised with destructive app-data clearing. Existing storage was preserved.

States: disconnected and connected/test rendered; pairing invitation ready and consumed seen on PC; scanner cancellation was observed on phone. Expiry/bad endpoint parsing and arming-state transitions were tested. Camera permission denial, camera-free paste end-to-end and the visible LIVE state on phone remain target checks. Native PS5 features are explicitly unavailable in Bindings.

Accessibility/responsive finish gate remains PARTIAL: readable high-contrast labels and circle hit geometry were reviewed, but no complete TalkBack/keyboard audit, other-phone viewport run, reduced-motion audit or minimum touch-target audit was completed. Native Canvas controls still need individual accessibility nodes. Utility controls are smaller than primary sticks; review their physical usability before release. Do not represent this as a completed accessibility pass.

## Verification

40 C# / 14 JVM / five device checks passed. Builds passed; Android lint zero errors/ten warnings. Current Windows vulnerability query reported none. Earlier line coverage measurements have not been refreshed. No source-test pass establishes unexecuted game/viewport acceptance. Native gamepad backend, analog axes/triggers, adaptive trigger resistance, controller audio and microphone/mute integration remain unavailable.
