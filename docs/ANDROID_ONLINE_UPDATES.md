# Android online updates

NOVA can check an HTTPS JSON feed from the library and offer a newer compatible APK. Settings includes a manual check and an update-source field. The first library visit checks when the last successful check was over 24 hours ago; known updates remain visible from a local cache. Checks run off the UI/input thread and never run while the controller screen is active. Offline failures do not prevent normal use.

Download opens the system browser. The user downloads the APK, opens it and approves Android's Update prompt (and may need to allow installations from that browser). This does not silently install or require USB. Android verifies the installed app's signing identity. The app does not download or verify APK hashes itself; the feed's SHA-256 is provided for publisher/manual verification.

## Activate when hosting is chosen

Before sharing the first public APK, ideally rebuild with the final address:

```powershell
./scripts/build-public-apk.ps1 -DownloadBaseUrl 'https://your-domain.example/downloads'
```

This embeds `https://your-domain.example/downloads/latest.json` in the APK, creates a live `latest.json`, and prepares the versioned APK and metadata in `artifacts/public`. An optional `-UpdateManifestUrl` supports a different feed address. Serve the feed directly with HTTP 200 (no redirects), JSON content type and no-cache headers. APK downloads can use normal browser redirects.

The current build has no hosted address. Its `latest.template.json` contains a placeholder. Do not publish it as a live feed. If an APK has already been shared without a feed address, users can set the final HTTPS feed URL through Settings → App updates → Update source. They only do this once. Prefer embedding the address before public launch so ordinary users need no setup.

To prepare a feed for the already-built APK without rebuilding it:

```powershell
python scripts/prepare-public-downloads.py --directory artifacts/public --version 0.3.0-beta.2 --code 4 --base-url https://your-domain.example/downloads
```

## Publish each subsequent release

1. Increase Android `versionCode` and `versionName` in `android/app/build.gradle.kts`.
2. Build using the same private release signing key and download/feed address.
3. Upload the versioned APK first. Confirm it is downloadable.
4. Upload `NOVA.apk`, optional presets and download metadata.
5. Publish `latest.json` last, ideally with an atomic replacement. Keep prior versioned APK URLs intact.

The feed uses schemaVersion 1, packageId `io.nova.controller`, versionCode, versionName, minSdk, an HTTPS apkUrl, optional notes and a publisher SHA-256. Clients only offer higher version codes compatible with their Android version. The parser rejects other packages, unsupported schemas, oversized content and non-HTTPS or credential-bearing links. Redirects for the feed are rejected to keep its configured origin explicit. HTTPS hosting and access to its publishing account must be maintained securely.

Changing source code or pushing Git commits alone does not publish an update. Hosting remains the only pending activation step. No Windows updater or landing page is included.

## Local validation

Beta 2 has 36 passing Android JVM tests, including release comparison, Android compatibility, URL/package/schema validation, response-size limits and JSON depth rejection. Publisher checks exercised unconfigured templates, configured feeds, versioned download URLs, checksums and HTTP rejection in a temporary directory. No live hosted feed or browser-to-installer flow has been tested because a hosting address has not been chosen. The earlier beta's device tests remain recorded separately in PUBLIC_ANDROID_BETA.md; they are not evidence of end-to-end online update testing.
