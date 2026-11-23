# UI refresh — 2026-11-23

## Scope

User explicitly requested presentation and navigation improvements while preserving the working architecture and operations. This pass adds no transport, pairing, input, storage, profile-contract or safety-service behavior.

Reference images: user's fullscreen overlap report, a mobile layout-card library and desktop welcome/connect screens. Their red/neon/purple palettes were not copied. Applied the local `ai-design-skills-main (1)/ai-design-skills-main/skills/landing-page-design/SKILL.md` visual guidance and the supplied collection's token principles to native Kotlin Compose/Canvas and WinForms. No Figma project, web dashboard or additional application framework was introduced.

## Design

Shared theme: flat charcoal #181818, surface #1F1F1F, raised #272727, warm accent #D6BA8B, text #F3F1EB, secondary #B7B3A9. Shared Poppins regular/semibold assets, distributed under their included SIL Open Font License. Tokens are recorded in design/nova-theme.json. Colors and font definitions live only in presentation files.

Mobile now opens a layout library with generated previews of real layouts, preset collection, saved layouts, Play/Edit and Settings. These invoke the existing select/load/import/editor/sensitivity actions. The existing controller/editor/pairing views inherit the same theme. Fullscreen reserves a 72 dp left rail for Menu and STOP; it never overlays the native controller canvas. Existing normalized control positions and native hit/input calculations remain intact.

Desktop has Welcome → Connect → Next → workspace. Next on the connect step is enabled after the existing host reports Connected. Overview, Connection, Layouts and Input test are sidebar destinations. The existing profile editor and test pad are reused, with themed controls and retained import/export, save, duplicate, undo/redo, numeric properties and send-to-phone. Layout studio remains available offline. The existing arm checkbox and stop action remain accessible in the workspace/header. Switching presentation pages does not introduce new host/session APIs.

## Verification

- All 11 recorded operational source files match their pre-edit SHA-256 hashes, covering core profiles/input, host pairing/session, Windows backend, SQLite storage, Android connection/invitation/storage/domain input models.
- ControllerSurface's complete onTouchEvent/release/detach suffix is unchanged. Its edits are paint colors/typeface only.
- CompanionForm receiver startup, invitation creation, approval, stop/report and shutdown methods from Start onward match the previous commit exactly. Existing event actions are wired into new containers.
- 40 existing C# safety checks passed, 14 Android JVM checks passed, five device touch/clipping checks passed. The clipping test's expected background pixel was updated to the new theme. Android build/lint passed with zero errors and ten warnings. Final desktop publish compiled without warnings/errors. A final Android rebuild added only the required font license asset.
- Actual Samsung landscape library and controller were inspected. Fullscreen Menu and STOP appeared in the separate left rail; R2 and the other controller controls were unobstructed. Evidence: artifacts/evidence/ui-refresh/mobile-library.png and mobile-fullscreen.png.
- User confirmed approved QR connection → Next opened the new workspace. PC diagnostics also observed the existing preset's presses/releases and mouse movement, including user-enabled LIVE input. The themed studio was inspected and its existing tools remained accessible.
- Final desktop welcome/button rendering inspected. Heading hierarchy, text fit, native selector theming and redraw on resize received presentation fixes. Small viewports use existing scrolling rather than removing features.
- Calculated token contrast: primary text/background 15.72:1, secondary text/surface 7.88:1, accent/background 9.52:1, border/raised 3.34:1.

A full accessibility/TalkBack audit, all phone aspect ratios, large system-font settings and exhaustive native-dialog visual coverage remain pending. Canvas individual-control accessibility is a pre-existing limitation. This is a UI preview, not a claim of completed release readiness. Earlier game compatibility evidence is unchanged.

## Packages and handoff

Final desktop: artifacts/windows-ui-preview/Nova.Desktop.exe, with its complete folder. ZIP: artifacts/NOVA-Windows-x64-0.2-UI-preview.zip. Phone: artifacts/android/NOVA-debug.apk, installed with -r to preserve data. Earlier preview folders/ZIPs retained. SHA256SUMS.txt regenerated for the current packages.

The final desktop restart uses the original ephemeral-certificate pairing behavior, so scan its current QR again. This was not changed to persistent pairing. Input starts disarmed as before. No game session was used for the design pass.
