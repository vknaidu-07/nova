# NOVA landing page

Standalone Vite + TypeScript website. It does not change or launch the Android input engine or Windows companion. GSAP controls text, SVG logo and scroll choreography. A lazily imported Three.js scene provides the procedural phone, independently modeled controls and Windows laptop. The playground uses semantic HTML buttons and direct pointer tracking.

## Scroll-world adaptation

The user-supplied scroll-world skill is retained with its license under `../vendor/scroll-world`. The user chose to adapt its continuous-camera storytelling to real-time 3D, rather than its original paid AI-video pipeline. No generated video, Monid/Higgsfield account or external rendering budget is required by this site.

Six chapters share one world and camera: phone → floating controls → touchpad close-up → customization → Windows connection → both devices/downloads. `src/world-path.ts` defines shared-tangent cubic camera/target curves and matched pacing at chapter boundaries. `src/phone.ts` samples the path without per-frame component rendering. Accessible chapter buttons permit direct navigation. Reverse scrolling follows the identical deterministic path.

Desktop uses a full-viewport world with off-axis composition and a text scrim. Mobile uses its own responsive framing and a numeric chapter rail. Short landscape viewports and reduced motion retain the simpler static hero. WebGL failure removes the long journey. The existing controller playground, setup steps and downloads remain separate and usable.

## Connection scroll story

The setup section follows one reversible GSAP timeline: install both apps → join the same Wi-Fi → scan the PC invitation → approve the phone on Windows → use the phone as a landscape controller. The shared network remains visible during scanning, approval and play. A lightweight SVG scene provides device screens, the network links, QR scan line, approval cursor and live input illustration without another WebGL renderer or an idle animation loop.

On screens at least 640px tall, native CSS sticky positioning keeps the devices and step controls in view while scrolling advances the timeline. The buttons scroll directly to each step and preserve keyboard focus. Reduced-motion mode and short landscape screens use immediate, selectable story frames without pinning. The website scene is illustrative and never pairs devices or sends real PC input.

Run `npm run test:setup` against a production preview (`NOVA_SITE_URL` can override the URL). It checks every step at desktop and narrow mobile sizes, continued network visibility, scrolling in both directions, direct button/keyboard navigation, reduced motion, short landscape, motion-mode rebuilding, reflow and accessibility. Screenshots and results are local under `../artifacts/evidence/setup-story`.

## Local preview

```powershell
cd website
npm ci
npm run sync-downloads
npm run dev
```

Open the local URL printed by Vite, normally http://127.0.0.1:5173. The download-sync command reads only the public release folder, checks SHA-256 hashes, and copies the APK, Windows installer, two optional presets and public metadata. It never reads signing keys. The stable public APK and Windows installer are explicitly tracked for Git-based deployment; other release binaries remain ignored. A fresh clone can build from these verified public copies without running the native release toolchains. Run sync-downloads only when updating the public release files from locally built artifacts.

## Vercel deployment

Public production site: https://novacontroller.vercel.app/ . The Vercel project is `nova` under `vknaidu-07s-projects`, connected to `vknaidu-07/nova` with `master` as the production branch. Pushing a website change to that branch builds and deploys it automatically. The production domain is public; preview and unique deployment URLs retain Vercel Authentication.

Keep the previous `nova-vknaidu-07s-projects.vercel.app` alias active. Older Windows and preset clients pin their download origin; host-specific compatibility manifests preserve their updates without redirects. New builds and the website's canonical/share URL use `novacontroller.vercel.app`. `npm run sync-downloads` generates both feed variants, and `npm run test:distribution` verifies both deployed hosts and download hashes. See `docs/ANDROID_ONLINE_UPDATES.md` in the repository root.

Set the project Root Directory to `website`. `vercel.json` selects Vite, `npm ci`, `npm run build` and `dist`. The build verifies the checked-in download files against their public metadata before compiling the page. No signing keys, native build tools or private environment variables are needed in Vercel. The Git repository remains private; only the built website and intended public downloads are served.

The project uses Node.js 24.x. `.gitattributes` preserves the exact release-download bytes across Windows and Linux, including preset JSON line endings, so a Git checkout cannot invalidate the published checksums.

Stable download URLs revalidate rather than using an immutable cache. APK and Windows installer responses include attachment filenames. Android and Windows update feeds are active at the canonical HTTPS origin. Publish each new signed APK with a higher version code, then sync its feed and binaries together; source changes alone do not update installed apps. Android downloads require the user's system installation approval. Retained versioned files are immutable and verified during the site build.

```powershell
npm run build
npm run preview
```

For another static HTTPS host, upload the **contents of `website/dist`**. Vite copies the public downloads and fonts into this folder. Deploy only the built website; do not upload the NOVA workspace.

## Before public launch

- The verified Windows 11 x64 beta installer is available alongside Android. It includes the .NET runtime, installs per user, and is currently unsigned; installation details disclose that status. Build it with `../scripts/build-public-windows.ps1`, then run `npm run sync-downloads` to verify/copy the latest installer and metadata. This sync now requires both Android and Windows release artifacts. See `../docs/PUBLIC_WINDOWS_BETA.md` for packaging and QA details.
- Android beta 7 adds Driving Wheel and Touchpad + Keyboard quick layouts, including gestures and key repeat. The new section below the playground has an isolated, keyboard-accessible wheel preview. Its controls send no PC input. The hero, setup scroll story and existing playground controls retain their behavior.
- The Android APK embeds the canonical HTTPS update feed; see `../docs/ANDROID_ONLINE_UPDATES.md`. No placeholder template is published as a live feed. The existing Windows beta 6 installer remains compatible with these layouts through keyboard/mouse output; its bytes and update feed are unchanged for this Android-only release.
- Supply actual contact/support and legal content appropriate for public distribution. No fictional details or boilerplate claims were inserted.
- The empty crimson controller-outline logo is implemented as SVG in `public/logo.svg` and inline in the header for stroke animation. It is website branding; installed app icons were not changed.
- Phone/laptop displays are concept illustrations. The on-page playground sends no input to a PC. The product uses keyboard/mouse output, not native console gamepad emulation.

## Checks

With the dev server running:

```powershell
npm test
npm run test:world
```

The browser harness uses locally installed Chrome on Windows. Override `NOVA_CHROME_PATH` for another Chromium executable and `NOVA_SITE_URL` to test a production preview. Tests cover the 3D load/assembly button, pointer and keyboard controls, preview tabs, size/reset, setup steps, actual Windows installer download/checksum, Android APK checksum, optional presets, mobile layout, reduced motion and WebGL fallback. Axe checks A/AA rules on desktop and mobile. Screenshots/results are written to `../artifacts/evidence/landing-page` and are not committed.

The world-specific harness additionally captures every interior chapter join in both desktop/mobile viewports and checks rapid reverse scrolling with 4× CPU throttling. Its artifacts are in `../artifacts/evidence/scroll-world`. The default world-harness URL is the production preview on port 4173; set `NOVA_SITE_URL` to use the dev server instead. The general site harness defaults to port 5173.

Automated accessibility results do not replace assistive-technology or manual audits. The main suite uses browser emulation. A separate physical Android/Chrome check also confirmed WebGL initialization, touch-stick tracking/recentering and button feedback at a 384px viewport. A short idle requestAnimationFrame sample was recorded as evidence; it is not a full interaction/GPU benchmark. The scene renders on demand, caps pixel ratio (1.25 on narrow screens, 1.6 elsewhere), pauses when hidden/offscreen and disposes GPU resources. Broader device profiling remains to be done; no universal FPS claim is made.

## Animation design

- Initial content, navigation and downloads remain visible without WebGL. A CSS product poster is replaced only after the renderer initializes.
- The product stage uses native CSS sticky positioning and a bounded GSAP ScrollTrigger timeline; scrolling is not hijacked. Desktop and portrait mobile receive the journey; short landscape viewports and reduced motion use the simpler unpinned hero.
- Large reveals animate transform/opacity. The small logo animates SVG stroke. Gesture tracking writes the dragged element's transform directly, bypassing component renders and easing during contact.
- Pointer capture, cancellation, focus loss and window blur reset input. Keyboard arrows provide joystick/touchpad alternatives; a range input provides non-drag customization.
- OS reduced-motion preference and the visible motion toggle simplify decorative animation. GSAP contexts and media queries are reverted before rebuilding timelines.
- No analytics, camera/microphone access, accounts or external font service is used by the website.

See `ASSET_LICENSES.md` for asset provenance.
