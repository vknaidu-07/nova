# Guided Xbox setup

The Windows Xbox controller page follows the approved dark/crimson mockup: a phone/controller status strip, three setup steps, a quiet controller illustration and one main action for the next required step. Details and troubleshooting are collapsed initially. The sidebar has enough room for the full Xbox controller label.

The three steps are **Connect your phone**, **Start Xbox mode**, and **Open the Xbox pad**. Within step two, **Use Xbox output** explicitly selects the existing gamepad output after the helper is ready. Step three instructs users to open the phone's Xbox layout before choosing **Enable input**. An active session offers **Pause input**. The existing emergency stop remains available.

Starting support does not select output or enable input automatically. The Windows permission/driver consent prompt, helper launch arguments, output-change disarming and helper-stop sequence are preserved. Connection loss, helper loss, an unsupported phone, cancellation and startup errors show a safe next action. The page does not infer which layout is open on the phone.

The existing PC output selector and **Stop Xbox mode** live under **Details & troubleshooting**. The illustration gives way to usable controls in smaller windows; content scrolls vertically when needed and does not require horizontal scrolling.

## Verification

- Isolated UI checks cover the next-step actions, cancelled and failed starts, duplicate-start prevention, explicit output selection, enable/pause, disconnect/helper loss, incompatible phones, details, stopping and wide/narrow layouts. They use callbacks with simulated state; they never create a receiver or start a real helper.
- Six existing phone-approval dialog checks pass.
- Existing desktop bridge/loss-neutralization and protected-storage checks pass. Storage tests now reference the actual desktop assembly through friend-assembly access rather than compiling a second copy of the storage class.
- Desktop/test builds and the self-contained Windows publish succeed with warnings treated as errors.

Run `dotnet run --project tests/Nova.Desktop.Tests -c Release -- --xbox-setup-ui-check` in NOVA's build environment. Rendered wide, narrow, ready and expanded-details previews are written beneath `artifacts/xbox-setup-*.png`.

The final self-contained build is staged at `artifacts/windows/xbox-setup-preview`, with a byte-identical copy of the working Xbox helper. Apply it to the usual `artifacts/windows/xbox-preview` only while the companion is closed; an active phone/controller session must be allowed to finish or explicitly paused first. The website installer and public release version are unchanged. No Android, input-engine, host-protocol, driver or gamepad-provider implementation changed.
