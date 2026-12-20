# NOVA online updates — Android and Windows beta 8

Android and Windows beta 8 use release code 10. This release moves downloads, update checks, optional presets and setup help to `https://novacontroller.vercel.app/`. Android retains the existing release signing key. The public controller/input behavior is unchanged; development-only features stay on their working branch.

The public Android APK embeds `https://novacontroller.vercel.app/downloads/latest.json`. Blank saved sources and the exact former NOVA default resolve to this new address; custom sources remain intact. Library visits check at most once per 24 hours; Settings → App updates offers a manual check. Checks run off the UI/input thread. Offline failures do not prevent control.

Android opens the system browser to download the versioned APK. The user opens it and approves Android's Update prompt, possibly enabling installation from that browser. Android verifies the signing identity. NOVA does not silently install or itself verify the downloaded APK hash; its publisher SHA-256 is included for manual verification. A release APK updates an earlier release APK signed with the same key. The existing developer debug installation uses a different key: do not uninstall it or clear user data to test the public release.

The Windows companion's Updates page checks the public `windows-latest.json` on startup and on request. It offers only a higher integer release code, accepts only the NOVA HTTPS download origin, refuses redirects, limits manifest/download size, and verifies the installer byte count and SHA-256 before offering it to Windows. Installation requires confirmation, disconnects the phone, releases all input and closes NOVA. The unsigned beta installer runs interactively per user and preserves layouts and remembered credentials.

## Publish a release

1. Increase Android versionCode/versionName for an Android release. For a Windows release, increase Directory.Build.props version/release code and the Windows build script defaults. Their versions can differ when only one platform changes. Never reuse a published versioned filename for different bytes.
2. Run `./scripts/build-public-apk.ps1 -ReleaseNotes 'Describe this Android release'` using the existing private release key. Build Windows with `./scripts/build-public-windows.ps1 -Version VERSION -ReleaseCode CODE` only when its installer changes; otherwise retain its verified artifacts and feed.
3. Run `npm run sync-downloads` and `npm run build` from `website`. Sync copies both live feeds, stable files and versioned files; `releases.json` preserves prior versioned hashes and rejects replacements. Build verifies every retained file against its metadata.
4. Commit the public release files and source. Include ignored new versioned APK/EXE files explicitly with `git add -f` after review. Never add signing material or the whole artifacts directory.
5. Push to the connected Git repository. Vercel deploys both binaries and feeds atomically from `website`. Verify production is READY for the exact commit, feeds return public HTTP 200/JSON/no-store, and streamed APK/EXE hashes match.

The canonical download base is `https://novacontroller.vercel.app/downloads`. Keep versioned binaries available for older clients. Feeds are mutable/no-store; versioned binaries are immutable. The landing page's stable relative download paths remain unchanged.

The previous `nova-vknaidu-07s-projects.vercel.app` alias must remain attached to the same production deployment. Host-specific rewrites serve matching legacy update and preset manifests from `downloads/compat/`, using the old origin for their download URLs. These manifests describe the same new binaries and preset hashes as the canonical manifests. This preserves older Windows/preset clients' strict origin checks and refusal to follow redirects. Never replace this compatibility with a blanket redirect or remove the old alias while installed clients still use it.

`sync-downloads` regenerates both canonical and compatibility manifests together. `npm run build` verifies their origins, identical release metadata, hashes and routing. After deployment, `npm run test:distribution` streams and hashes both platforms' downloads and optional presets through both public hosts, checking public/no-redirect responses and no-store feed headers. A local preview can be checked with `NOVA_SITE_URL` set to its address (canonical files only).

The APK script accepts `-DownloadBaseUrl` / `-UpdateManifestUrl` for a future domain change. Windows intentionally restricts updates to its compiled public origin, so changing that origin requires a new trusted companion release. HTTPS hosting and publisher accounts must remain secure. Binary SHA-256 from an HTTPS feed is integrity checking, not an independent Windows publisher signature; Windows code signing remains pending.
