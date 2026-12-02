# NOVA Windows Companion — 0.3.0-beta.6

The Windows app is now available as a **Windows 11 x64** beta download. The self-contained package includes .NET Runtime, Windows Desktop Runtime and ASP.NET Core Runtime 10.0.15, plus SQLite, QR generation dependencies, fonts and notices. Users do not need a separate .NET installation. Windows on ARM and older Windows releases are not supported targets for this beta.

## Public files

- `artifacts/public/NOVA-Windows-Setup.exe`: stable installer download.
- `NOVA-Windows-0.3.0-beta.6-x64-Setup.exe`: identical versioned installer.
- `NOVA-Windows-0.3.0-beta.6-x64-Portable.zip`: portable program folder. Extract the entire folder and run `Nova.Desktop.exe`; keep its runtime DLLs/assets together. Layout data still uses the normal local application-data folder.
- `windows-download-info.json` and `WINDOWS-SHA256SUMS.txt`: release metadata and hashes.

The installer uses the exact controller outline and #ed4965 stroke from the landing page, installs for the current user into `%LOCALAPPDATA%\Programs\NOVA`, registers an uninstall entry, creates a Start-menu shortcut, and offers an optional desktop shortcut. It requests no administrator elevation, starts no background service and adds no automatic startup or firewall rules. Windows may ask about allowing the app on the private Wi-Fi network used for pairing.

Saved layouts use the separate `%LOCALAPPDATA%\NOVA\profiles.db` path. Uninstall does not delete that folder. The fixed installer AppId allows future releases to replace the program without intentionally removing saved layouts. The Updates page checks online, verifies the chosen installer and requires confirmation before launching it.

## Signing

The generated Windows installer and NOVA executable are **not Authenticode-signed**. The website and packaged instructions disclose that this is an unsigned beta and provide SHA-256 verification. Windows can show publisher/SmartScreen notices. No certificate was purchased, no self-signed trust root was installed, and no OS security settings were disabled.

## Rebuild

```powershell
./scripts/build-public-windows.ps1
```

This publishes the self-contained x64 release with trimming/single-file bundling disabled, validates runtime/assets, includes dependency notices, compiles a per-user Inno Setup installer, builds the portable ZIP and regenerates Windows metadata/hashes.

If required, `scripts/setup-windows-packaging.ps1` downloads the pinned official Inno Setup 7.1.1 compiler installer, validates its Authenticode publisher (Pyrsys B.V.), and extracts portable tools under `.tools`. The upstream `LICENSE.TXT` is retained and included with NOVA's dependency notices. Its license text permits commercial use; the upstream project also requests commercial users support it through license purchase. No purchase was made during packaging.

After a Windows or Android release changes:

```powershell
cd website
npm run sync-downloads
npm run build
```

The sync command verifies both release hashes and copies the stable Windows installer, Android APK, optional presets and metadata. The website includes a real Windows download, requirements, runtime/installation guidance and checksum. The larger portable ZIP is available in public artifacts but is not copied into the default website build. Deploy only `website/dist` to an HTTPS host that supports the download asset sizes; some static hosts impose per-file limits, in which case place downloads on appropriate file/object storage and update their URLs.

## Packaging checks recorded for beta 2

- Release publish/installer compilation passed; all three required runtimes are listed as included frameworks.
- Existing Windows safety/host suite: **42 passed, 0 failed**.
- Installed into an isolated workspace QA directory with no shortcuts, without replacing a pre-existing public installation.
- Installed executable hash matched the published executable.
- Launched from a working directory outside the installation, with `DOTNET_ROOT` pointing to a nonexistent folder. NOVA loaded `coreclr.dll` from its own installation, initialized its window and started its TLS receiver on port 47777. The receiver returned the expected 404 on its unmapped HTTPS root. Controller input was never armed by this test.
- Requested normal window closure; the QA process exited, and silent uninstall returned 0 and removed the QA executable. Saved layout data was not deleted. The process wrapper did not expose an exit code for the reattached hidden app, so no app exit-code assertion is claimed.
- Portable ZIP inventory includes the executable, core runtime, WinForms/ASP.NET runtime files, SQLite native library, fonts/instructions and notices. No user database, Android signing keys, certificates or PDBs are included.
- Browser verification downloads the actual Windows installer and compares its SHA-256 against the generated metadata. The website also retains APK/preset checks, responsive views and automated accessibility audits.

Local evidence is in `artifacts/evidence/windows-release` and `artifacts/evidence/landing-page`. These are packaging/launch checks on the development Windows 11 x64 machine, not a broad Windows hardware compatibility certification. The public website serves the stable installer download.

## Beta 4 branding verification

The welcome/sidebar mark, application/title-bar icon and installer icon share the landing page SVG. The packaged executable launched successfully with its embedded resources and closed gracefully while real input remained disabled. All 42 desktop controller/storage/network checks passed; the Windows build had zero warnings and errors. Local branding evidence is in `artifacts/evidence/native-branding`.

## Private native Xbox preview (not in public beta 6)

Native Xbox-compatible output is verified locally in `artifacts/windows/xbox-preview`, with a separate elevated helper. Its Windows 11 x64/build 26100 minimum and explicitly approved HIDMaestro driver/machine-certificate changes are documented in [GAMEPAD_PRIVATE_TRIAL.md](GAMEPAD_PRIVATE_TRIAL.md). The public installer/download/feed remains beta 6 and does not include this helper. Public packaging, broader game compatibility and release checks remain pending. This local driver certificate does not publisher-sign NOVA.

## Prepared publisher signing path (not yet activated)

`scripts/build-public-windows.ps1 -SigningThumbprint <CurrentUser-My-code-signing-thumbprint> [-SignToolPath <Microsoft-signtool.exe>]` validates an existing private key and trusted code-signing certificate chain. It signs the app with SHA-256/RFC3161 timestamping, configures Inno to sign setup, uninstall and temporary self-copies, verifies the final installer signature/timestamp and only then produces hashes/feed metadata. Without a certificate it produces an explicitly unsigned beta as before. No certificate is imported or generated and no trust store is changed.

This PC has no code-signing certificate in CurrentUser/My. The signing path can be syntax/rejection tested but real publisher signing requires the owner's certificate or verified signing-service identity and real timestamp/chain validation. No signing purchase/account was created. Microsoft's Artifact Signing public-trust geographic eligibility must be checked for the actual legal identity; do not assume an India-based individual is eligible (official quickstart currently limits individual enrollment to the US/Canada).

References: https://learn.microsoft.com/en-us/windows/win32/seccrypto/signtool ; https://jrsoftware.org/inno-setup/documentation/topic_setup_signtool.htm ; https://learn.microsoft.com/en-us/azure/artifact-signing/quickstart .
