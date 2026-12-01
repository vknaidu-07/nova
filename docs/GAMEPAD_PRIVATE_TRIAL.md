# Private HIDMaestro trial — prepared, not installed

The user chose to review HIDMaestro for a private native-gamepad trial and to keep the Windows beta unsigned until they own a publisher signing identity. Choosing the review does not authorize adding a machine-trusted certificate or installing a driver.

## Pinned inputs and review scope

- Upstream release: [HIDMaestro v2.4.2](https://github.com/hifihedgehog/HIDMaestro/releases/tag/v2.4.2), source commit `17f87c8c9124943d4c3ca96e86848c240f4d2036`.
- Official x64 archive SHA-256: `3ad70c8e93a8984eb340faab3cbc72549432971cb8677b9c5eae5faa51a15f36`, matched against GitHub's release-asset digest before extraction.
- SDK assembly SHA-256: `ad4ca788f37a29cc4ef23e4d43e71f7352712cf7593afeee69580c2ead6072b0`.
- `scripts/prepare-gamepad-trial.ps1 -Build` downloads/checks the pinned archive, extracts only the SDK assembly and license notices, and compiles NOVA's separate trial. Build repeats the SDK digest check. It installs nothing and runs no SDK code.
- `--review` runs only NOVA's explanation path. `--install-and-check` and `--check-installed` are separate, explicit elevated actions. No trial flag has been run yet.

The source review covered the public context/controller/state API, driver deployment/signing and ownership/cleanup path, shared-memory access rules and the selected Xbox profile. It is a bounded integration review, not an exhaustive upstream audit or a reproducible native-driver build. Matching a published archive digest establishes which upstream payload was obtained; it is not an independent code-signing guarantee.

## What an approved installation would change

The chosen UMDF2 backend targets Windows 11 x64 build 26100 or newer. It uses the upstream `xbox-360-wired` profile and its XUSB companion. The SDK deploys the driver packages, stages its payload/ownership records, and generates a machine-local code-signing certificate with a persisted exportable machine private key. It adds that certificate to **LocalMachine My, Root and TrustedPublisher**. That is a machine trust change, separate from signing NOVA for public distribution.

The SDK constructor can stage files in an elevated process. Controller creation can ensure/repair the driver's deployment even when the caller did not explicitly call InstallDriver. Therefore the ordinary NOVA network receiver must not load this SDK or run as administrator. A future connection to phone input needs a separately reviewed privileged helper with a bounded local IPC contract, same-user/peer validation, watchdog and neutral-on-parent-loss behavior. This trial has no network listener and is not included in the normal installer.

Source observations: input shared-memory mappings grant full access to SYSTEM, Administrators and LOCAL SERVICE, with read access for Everyone. Ownership uses a protected administrator pipe/ledger and normal disposal removes the process's own controller. Full-machine removal is broader than removing this trial's pad and must remain a deliberate action.

No boot settings, Secure Boot, integrity checks, antivirus settings or Windows security policy will be weakened for the trial. If Windows refuses deployment, stop and report the refusal.

## Proposed isolated check

After the user explicitly approves the system changes and closes games:

1. Record before-state of matching HIDMaestro driver packages/devices and named machine certificates. If HIDMaestro is already used by another application, stop and review coexistence/removal before proceeding.
2. Launch only the prepared trial elevated with `--install-and-check`. Keep the standard NOVA companion unprivileged.
3. The harness refuses to proceed if any existing XInput controller occupies a slot, then installs the selected backend and creates exactly one temporary controller.
4. Read Windows `XInputGetState` independently of SDK status. Verify neutral, distinct left/right sticks, independent trigger values, a face button/D-pad, reset and disappearance after disposal. No game compatibility claim follows from this API check.
5. The temporary controller is removed at completion; the SDK driver and certificate remain installed. Save a small JSON result under `artifacts/gamepad-trial` without credentials or input history.

Only the preparation/build and `--review` steps have run. Real XInput readback, device removal, suspend/crash behavior and phone-to-provider operation are unverified.

## Removal and recovery

If installation was approved but the trial fails, neutralize and dispose only its controller first. The harness does so in `finally`, and the context performs its own process-owned cleanup. Verify through Windows controller APIs rather than assuming removal succeeded.

To reverse the full trial install, first compare the saved before-state. The pinned upstream archive includes `HIDMaestroUninstall/HIDMaestroUninstall.exe`; its upstream removal workflow removes HIDMaestro devices, packages, certificate and related registration. Review and approve that separate broad action before launching it, especially if another application has begun using HIDMaestro. Do not use an indiscriminate certificate/driver deletion command or remove another program's devices. [Upstream documentation](https://hidmaestro.org/docs/).

Reverting NOVA's source branch does not uninstall third-party system components. Existing NOVA beta6 remains the software rollback baseline; no profile/database migration is needed.
