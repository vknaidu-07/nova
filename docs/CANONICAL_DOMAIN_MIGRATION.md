# NOVA canonical download address

The canonical site is `https://novacontroller.vercel.app/`. Android and Windows beta 8 (release code 10) use it for updates, presets and setup help. This release is based on the published beta 7/beta 6 source; it does not publish unrelated working-branch features. The existing Android signing key, application ID, Windows installer identity and input behavior are retained.

## Installed-client compatibility

Keep `nova-vknaidu-07s-projects.vercel.app` attached to the same production deployment. Older Windows and preset clients pin that host and reject redirects. Its existing update/catalog paths therefore return legacy manifests containing old-host URLs for the **same** current binaries and presets. The new host returns canonical manifests with new-host URLs. Origin validation remains strict in each app generation.

`website/scripts/legacy-downloads.mjs` generates and checks the `current/` and `compat/` variants. Host-conditioned Vercel rewrites select the old-host variants; unconditional fallbacks select the current variants. Vercel gives existing files priority over rewrites, so `finalize-distribution.mjs` removes only the three corresponding entry files from the built `dist/downloads` directory after verifying their current copies. Do not remove this finalization or add a blanket redirect on the old host. Mutable manifests are no-store; retained versioned installers remain immutable.

Android migrates a saved source only when it equals NOVA's former exact default (blank defaults also use the new compiled URL). User-configured custom sources remain unchanged. Release APKs update prior public APKs with the same signing identity; development/debug APKs still require their own deliberate signing-compatible update.

## Release artifacts

| Artifact | Bytes | SHA-256 |
| --- | ---: | --- |
| Android beta 8 APK | 8,357,442 | `c5b58f3129348d3a62619deec74723f27faebdf2d8a8a8058d36caa57b04b80f` |
| Windows beta 8 x64 installer | 46,888,203 | `59af34de8d808161faccac99a840fc0c1daa3405585db0033368fc67ac9b7085` |

Windows remains an unsigned beta. No installer or APK was run on the user's devices as part of preparing this release.

## Validation and deployment

Android release build, lint and 112 JVM tests passed. The APK signing certificate matches the previous public beta 7 APK, and distributable-content checks passed. All 63 core checks and the existing desktop bridge/protected-storage checks passed. The website production build verifies every retained versioned download, both feed variants and both preset catalogs. Local streamed APK/installer/preset hashes and desktop/mobile download cards passed.

Deploy the complete website/binaries/manifests atomically from the production `master` branch. After deployment run `npm run test:distribution` from `website` to verify **both public hosts**, feeds, headers, streamed installer hashes and preset hashes. Run the existing `--verify-live-update` desktop check against both the pre-migration and new updater builds; it downloads/verifies the installer without executing it. Preserve the previous deployment until these live checks pass.

## Verified production

Production commit `1c5c009bda1218d16a91e4a50cb96262594608e7` is READY as Vercel deployment `dpl_7ZZzjz1iEEpvfjamiZED8eGLpBbC`; both public aliases resolve to it. Live distribution checks passed on both hosts, including their distinct canonical/legacy manifests, no-store headers and streamed Android/Windows/preset hashes. The pre-migration Windows updater and new updater both downloaded and verified beta 8 successfully without executing the installer. The Android signing certificate matches public beta 7.
