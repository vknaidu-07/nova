# Virtual gamepad backend evaluation

The December 2 private preview implements native Xbox-compatible output using an isolated HIDMaestro helper. The user explicitly approved installation and machine certificate changes; actual phone-to-Windows XInput and parent-loss cleanup passed. See [the current private preview checkpoint](GAMEPAD_PRIVATE_TRIAL.md) for requirements, use, evidence and removal. Public beta 6 remains unchanged.

The evaluation below records earlier provider selection and preparation, before installation was approved.

- ViGEmBus is retired and archived according to its maintainer. Do not introduce it as NOVA's production dependency: https://docs.nefarius.at/projects/ViGEm/End-of-Life/ .
- Nefarius VirtualPad is commercially available to business partners. Availability and redistribution need agreement before selection: https://docs.nefarius.at/projects/VirtualPad/ . No purchase or contact has been made.
- HIDMaestro is a candidate for investigation. Its repository declares MIT licensing and .NET 10 SDK support. Its x64 setup uses a locally trusted self-signed UMDF driver; ARM64 can require a separate USB/IP kernel driver. These installation and trust implications require explicit review, reproducible builds, payload provenance and target testing before integration: https://github.com/hifihedgehog/HIDMaestro . Repository compatibility/performance claims have not been independently verified by NOVA.

Next evaluation: pin a reviewed commit, verify its license and dependencies, build the SDK in an isolated environment with the required Windows toolchain, inspect install/signing behavior, and test neutral/reset/hot-unplug behavior before any real-game compatibility claim. Keep the NOVA input backend isolated so this work cannot destabilize the existing keyboard/mouse path. Do not change system certificate trust, install drivers, or weaken boot/security settings as an implicit side effect of starting NOVA.

## December 1, 2026 implementation checkpoint (historical)

The cross-platform `gamepad-v1` absolute-state contract, generic phone pad, independent pointer ownership and optional `IGamepadBackend` interface are implemented on `codex/six-stage-upgrade`. Buttons, two signed 16-bit sticks and two independent 8-bit triggers are bounded. The PC requires an advertised client capability and an available provider before choosing native output. Every session starts in keyboard/mouse mode with input off. Mode changes disarm; reset neutralizes; STOP, disconnect and provider faults neutralize/remove the device. Existing v1 keyboard/mouse layouts remain unchanged.

The production companion still constructs `InputEngine(new WindowsInputBackend())` without a gamepad provider. Native mode is intentionally unavailable in that build. Automated TLS tests use a recorded provider; they do not establish a real Windows/XInput controller or game compatibility.

Read-only research pinned HIDMaestro v2.4.2, commit `17f87c8c9124943d4c3ca96e86848c240f4d2036`. Its SDK source requires elevation for controller creation and its UMDF2 deployment adds a locally generated certificate to machine Trusted Root/Trusted Publishers. Source/package provenance, privileged-helper isolation, removal/recovery and real Windows API readback still need review before selecting it. No SDK binary has been executed and no certificate/driver installed.

Provider selection remains a user decision: a commercial maintained framework needs licensing, a HIDMaestro trial changes driver trust and requires administrator access, and a legacy ViGEm experiment uses an archived unsupported driver. Do not silently select one or expose an enabled native mode without its verified provider.

Compatibility and rollback: additive welcome/pong fields are ignored by old clients; a new phone sends snapshots only when the host advertises support and selects gamepad. Old hosts never advertise support, so new phones continue keyboard/mouse input. No profile schema or saved layout migration is needed. Reverting this branch restores beta6; no data conversion or Windows driver rollback has been performed.
