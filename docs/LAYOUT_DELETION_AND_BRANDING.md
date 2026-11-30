# Layout deletion and shared branding — beta 4

Android `0.3.0-beta.4` (version code 6) adds **Delete** to saved custom layout cards and the editor. Created, duplicated and imported layouts are removable. The two starter IDs (`default`, `nova-joystick`) are protected even if renamed. Confirmation names the layout, offers Cancel, prevents duplicate submissions and shows failures without hiding the dialog.

Deletion removes only the selected phone layout. The SQLite transaction guarantees a usable fallback if an older installation has only a single custom layout. Deleting the current layout resets controller input/gyro, selects a remaining layout, clears its selection and editing history, and returns to the library. Other layouts, PC copies and downloaded preset files are preserved. Deletion persists across restart; a fresh-install initializer does not re-create deleted custom layouts.

`website/public/logo.svg` is the canonical logo: empty controller outline, stroke `#ed4965`, no interior controls. `website/scripts/sync-branding.mjs` copies that exact path/color to Android vector resources and renders the same SVG to `assets/nova-controller.png` and a seven-size Windows ICO. Run it from `website` with `node scripts/sync-branding.mjs` when the canonical mark changes.

Android uses the controller mark in the library header and an adaptive launcher icon with a dark carrier and a foreground safe inset. Windows embeds the ICO/PNG for its executable, title bar, welcome and navigation headers. The installer and shortcuts use the same application icon. Input, networking and pairing operations are unchanged by the desktop branding update.

Verification: six isolated on-device storage/install tests, 48 Android JVM tests, zero Android lint errors, 42 desktop controller/storage/network checks, zero Windows build warnings/errors, and a packaged Windows launch/close with real input disabled. Native vector path/color equality and the transparent Windows mark interior were also checked. Evidence stays local in `artifacts/evidence/native-branding`.
