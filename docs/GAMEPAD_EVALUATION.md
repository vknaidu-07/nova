# Virtual gamepad backend evaluation

Keyboard/mouse support is implemented. No virtual gamepad support or driver installation is claimed in this preview.

- ViGEmBus is retired and archived according to its maintainer. Do not introduce it as NOVA's production dependency: https://docs.nefarius.at/projects/ViGEm/End-of-Life/ .
- Nefarius VirtualPad is commercially available to business partners. Availability and redistribution need agreement before selection: https://docs.nefarius.at/projects/VirtualPad/ . No purchase or contact has been made.
- HIDMaestro is a candidate for investigation. Its repository declares MIT licensing and .NET 10 SDK support. Its x64 setup uses a locally trusted self-signed UMDF driver; ARM64 can require a separate USB/IP kernel driver. These installation and trust implications require explicit review, reproducible builds, payload provenance and target testing before integration: https://github.com/hifihedgehog/HIDMaestro . Repository compatibility/performance claims have not been independently verified by NOVA.

Next evaluation: pin a reviewed commit, verify its license and dependencies, build the SDK in an isolated environment with the required Windows toolchain, inspect install/signing behavior, and test neutral/reset/hot-unplug behavior before any real-game compatibility claim. Keep the NOVA input backend isolated so this work cannot destabilize the existing keyboard/mouse path. Do not change system certificate trust, install drivers, or weaken boot/security settings as an implicit side effect of starting NOVA.
