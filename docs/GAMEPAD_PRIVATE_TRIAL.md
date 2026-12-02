# Native Xbox-compatible output — private preview

## Current checkpoint — December 2, 2026

The user explicitly approved HIDMaestro installation, machine certificate changes and isolated XInput testing with games closed. Native Xbox-compatible output is now implemented and verified locally. This supersedes the review-only notes below. Public beta 6 has not been replaced, and NOVA remains unsigned at the user's request.

Build with `scripts/build-gamepad-preview.ps1`; building prepares the pinned SDK and publishes the preview without installing the driver. Run `artifacts/windows/xbox-preview/Nova.Desktop.exe` normally and keep its complete folder, including `gamepad-helper`. The normal public packaging script does not yet include the helper.

1. Connect the updated phone and open **Xbox controller** in the PC sidebar.
2. Choose **Start Xbox support**, review the system-change notice and approve Windows UAC. Only the helper elevates. Windows 11 x64 build 26100 or newer is required.
3. Select **Xbox-compatible gamepad** under PC output. On the phone's Layouts tab choose **Open Xbox controller**.
4. Enable **Xbox gamepad input** on PC, then focus a game with Xbox-compatible controller support.

Output changes and reconnects leave input off. The newer reconnect preview (`artifacts/windows/xbox-reconnect-preview`) retains Xbox selection for the same authenticated phone resuming that running receiver. Another/new/incompatible phone or PC restart starts fresh; choose Xbox once then. The phone keeps its native screen while retrying or stopped and shows provider/connection status. STOP continues to disconnect and suppress retries. Remembered pairing is preserved. Existing v1 layouts remain keyboard/mouse layouts; native output uses the separate generic pad. Native layout editing, gyro-to-native-stick mapping and rumble are not implemented. See [RECONNECTION.md](RECONNECTION.md) for mode retention versus input permission.

R aiming gesture (latest December 2 update): touch within R, then drag away from that contact point; touchdown starts neutral. The cap follows your thumb within its travel range. Hold deflected for continuous turning, lift to stop, and touch again to recenter. Off-center touchdown, radial overshoot direction and simultaneous-stick snapshot regressions are covered by device/JVM checks. This update addresses native touch behavior; manual COD feel acceptance and cloud latency measurements remain separate.

Disarm/STOP releases every button, trigger and axis while retaining a neutral virtual device as long as support is ready, avoiding repeated hotplug during pauses. **Stop Xbox support**, app exit, helper loss or parent loss removes NOVA's controller. Stopping support does not uninstall the shared driver or certificates.

The approved setup installed the UMDF2 backend. Before-state inventory had no matching entries; afterward the local signing certificate was present in **LocalMachine My, Root and TrustedPublisher**, and actual controller creation/XInput readback succeeded. Device inventory alone does not enumerate every staged driver package. This local driver certificate does not publisher-sign NOVA. No boot or Windows security settings were weakened.

### Isolation and evidence

Only `Nova.Gamepad.Helper` references the pinned SDK. The normal network receiver remains unprivileged; `GamepadService` rejects an elevated receiver. A random local named pipe has a protected same-user ACL denying network logons, and both ends verify exact peer process ID and user SID. The explicit ACL is intentional: [Microsoft documents](https://learn.microsoft.com/en-us/dotnet/api/system.io.pipes.pipeoptions?view=net-10.0) that `CurrentUserOnly` also checks elevation, preventing this split-token connection.

The fixed 40-byte contract contains only initialization, activation, bounded absolute pad state, deactivation, ping and shutdown. It carries no arbitrary commands, paths or credentials. The provider initializes only after peer/initialization validation. Bounded queues, sequence/freshness checks, heartbeat/response deadlines and an independent parent/liveness watchdog fail closed. Disarm invalidates queued input; malformed/replayed/stale frames, silence and EOF neutralize and remove the process-owned controller. Both build and helper startup verify the pinned SDK digest.

Executed local checks:

- Five isolated real `XInputGetState` checks: neutral, independent sticks/triggers, face button/D-pad/full range, reset and removal. The first trial exposed a missing explicit `LoadDefaultProfiles()` call; the adapter was fixed before the corrected run passed.
- Normal unprivileged caller through the elevated helper: actual analog readback, disarm neutrality and support-stop removal. Abrupt parent loss while holding input also removed the actual XInput controller.
- Five bridge safety checks plus three protected-storage checks passed. Core receiver suite: 61 passed; Android JVM suite: 80 passed; latest native-pad instrumentation: three passed, including drawing clipped below the toolbar.
- Physical Samsung over the existing Wi-Fi connection: both stick axes, independent LT/RT, A and D-pad up observed through Windows XInput. The 18-second check collected 1,159 samples and ended neutral. A separate 35-second minimized idle check collected 2,225 neutral samples.
- Later COD/Xbox Cloud Gaming look diagnosis: a local browser recognized the standard Xbox controller and responsive right-stick axes. The user confirmed R/look works after selecting COD's **Aiming Input Device → Controller** in the lobby. No input code change or automated game gestures were needed. This is a limited manual check, not full COD compatibility or latency certification.

Evidence is ignored under `artifacts/gamepad-trial`. The active phone aggregate was recovered from the successful tool receipt after a later monitor run reused the original file; `phone-xinput-active.json` explicitly records that provenance. These checks establish local XInput operation, not every-game compatibility, Xbox console support, a latency guarantee, long-duration stability or public release readiness.

The driver and certificate remain installed. Stop support to remove only NOVA's device. Full upstream uninstall is a separate broad action requiring review/approval, especially if another application uses HIDMaestro; see removal guidance below. Reverting source does not reverse system installation. Existing beta 6 remains the software rollback baseline; phone updates used `adb install -r` without clearing data or pairing.

## Historical preparation — before installation approval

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
