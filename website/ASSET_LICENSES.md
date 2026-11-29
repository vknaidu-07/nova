# Asset provenance

- **NOVA outline logo** (`public/logo.svg`, inline header): original SVG drawn for this project from the user's requested empty crimson controller silhouette.
- **3D phone and virtual controls** (`src/phone.ts`): original procedural geometry and canvas textures; no downloaded phone model, commercial texture pack or external HDRI. The Three.js RoomEnvironment helper generates local environment lighting.
- **Interface previews, laptop/phone connection scene and preset art** (`index.html`, `src/style.css`): original HTML/CSS/SVG concept visuals. They are not screenshots of shipped interfaces and should not be represented as such.
- **Manrope font files**: copied from the project's existing licensed font assets. The accompanying SIL Open Font License is included at `public/fonts/Manrope-OFL.txt` and is shipped with the site.
- **NOVA APK and optional presets**: copied from the project's verified public artifacts by `npm run sync-downloads`. Minecraft and PS5-style are descriptive preset references; no official affiliation is claimed.
- **Reference-board images** in `../design/landing-page`: AI-generated art-direction concepts, not included as runtime website assets.
- **scroll-world skill**: supplied by the user as `scroll-world-main.zip`, retained under `../vendor/scroll-world` with its MIT license (copyright 2026 cyw). Its narrative/pacing approach informed the approved real-time adaptation. The original generated-video scrub engine is not shipped as the site's runtime.
- **Third-party code**: dependency licenses are provided by the pinned npm packages (GSAP, Three.js, Vite and development tools). Retain their license notices when distributing source or bundled code. This file does not grant rights in third-party game or platform trademarks.
