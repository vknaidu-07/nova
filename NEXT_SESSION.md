## Latest checkpoint — native Xbox output, December 2, 2026

Newest reconnect correction: user reports Xbox unexpectedly becomes the old keyboard/mouse layout. Confirmed source reset paths on phone pause/retry and every receiver welcome. During read-only diagnosis phone focus was outside NOVA and the Xbox helper process was absent; exact cause of helper exit is unknown. Do not claim that an ordinary controller button or a proven helper fault caused it.

Prepared fix retains the selected mode for the same authenticated phone resuming the same running receiver, never input permission. Different/new/incompatible clients and PC restart start fresh. Phone retains the Xbox screen while paused/retrying/STOP, clears capability/session/armed state, and accepts restored native welcome. STOP/revocation/re-pair safeguards remain. Header shows reconnect/missing-provider status; PC shows predefined helper failure messages. Watchdogs/queue limits unchanged. 63 Core, 86 JVM and eight Windows bridge/storage checks pass; builds/lint/publishes pass. New preview at `artifacts/windows/xbox-reconnect-preview/Nova.Desktop.exe` plus `gamepad-helper`, APK in Android build output. Public beta 6 untouched.

**Not installed yet:** waiting on the async request to pause COD and leave NOVA visible on the phone. Do not restart either active app until that timing response arrives. Then install APK/test package with `adb install -r`, gracefully close only the workspace companion, launch the new preview normally and update `artifacts/gamepad-trial/preview-pid.txt`. Start Xbox support/approve UAC if needed, select native mode once and verify a physical phone background/return retains mode with input off. Existing saved pairing/layouts must remain. The prior R-feel question is still unresolved; do not claim satisfactory in-game feel from automated checks.

Newest R-feel correction: user clarified that COD look worked but jumped/stuck/felt delayed. Corrected Android native-pad off-center touchdown, diagonal overshoot and fresh-L/stale-R multi-pointer snapshots. R now starts neutral under the thumb with a fixed origin for that hold and direct cap tracking; release/cancel/focus/disarm/resize neutralize. Left center, face/trigger touch targets, keyboard/mouse controls and transport/driver are unchanged. 82 JVM checks and seven physical native-pad tests passed; debug/test builds and lint passed (0 errors, 28 warnings). Installed in-place and reopened NOVA. No public release/version bump. See newest TESTING.md section and local aim-feel logs.

The user paused COD for installation and then asked whether Xbox must be opened again. Clarified that the existing cloud session can stay open: desktop NOVA → Xbox-compatible gamepad → enable Xbox gamepad input; phone Layouts → Open Xbox controller. Reconnect reset output to keyboard/mouse and input off. No new QR is needed. A pending question asks whether revised R feels smoother/stops cleanly; **do not assume manual feel acceptance yet**. Their earlier basic-look confirmation below only established that COD's aiming-device setting allowed input.

Later manual play: user reported R/look failing in COD via Xbox Cloud Gaming. Local browser readback confirmed a standard Xbox controller and both right-stick axes responding. Guided them to select COD lobby **Aiming Input Device → Controller** and drag R from center; user confirmed look now works. No input-code change was needed. This is limited user-confirmed COD cloud look acceptance, not a full game benchmark. Phone/PC input was left live for the user's own play afterward; the earlier final-input-off note below describes the controlled test handoff, not the latest state.

Native Xbox-compatible XInput is implemented and verified locally on `codex/six-stage-upgrade`. The user explicitly approved HIDMaestro installation and machine-trust changes, then authorized hands-off phone checks. **The driver is installed and its local signing certificate is present in LocalMachine My, Root and TrustedPublisher.** Earlier review-only/no-installation notes below are historical. Keep NOVA unsigned as requested; no publisher certificate exists.

Current private companion: `artifacts/windows/xbox-preview/Nova.Desktop.exe` plus its `gamepad-helper` folder. It runs normally, not as administrator; only the separate helper elevates. `scripts/build-gamepad-preview.ps1` reproduces the preview without installing anything. See `docs/GAMEPAD_PRIVATE_TRIAL.md` for provenance, architecture, use and removal boundaries. Public packaging does not yet include this helper; do not replace beta 6 binaries silently.

Passed: five isolated XInput checks; unprivileged caller/elevated helper readback and stop removal; abrupt parent-loss removal while holding input; five bridge safety checks plus three DPAPI checks; 61 Core checks; 80 Android JVM checks; three latest native-pad device checks. Physical phone-to-Wi-Fi-to-XInput read both analog sticks, independent triggers, A and D-pad up (1,159 samples, final neutral). Separate minimized idle check: 2,225 neutral samples over 35 seconds. Native canvas clipping keeps Layouts/live/STOP visible; face buttons were moved clear of RT. Broader game/latency/rumble acceptance is pending.

Preview PID is recorded in `artifacts/gamepad-trial/preview-pid.txt` (verify fresh). Final PC UI explicitly showed **Xbox controller ready · input off** and **Real input off**. Phone debug preview was installed in-place; the native Xbox screen was left open. The user's hands-off period has ended; do not assume continued exclusive control. Never uninstall/clear phone data. Both original custom layouts were preserved; the user had selected Browser 2048 before native work, so do not reset it to PS5.

On PC: Xbox controller → Start Xbox support → approve notice/UAC → select Xbox-compatible gamepad. On phone Layouts → Open Xbox controller. Enable Xbox gamepad input on PC and focus the game. A new phone session currently resets output to keyboard/mouse and disarms; select Xbox again after reconnect. The helper may stay ready across normal phone reconnects. STOP/disarm retains a neutral device; stopping support/app exit removes it. Driver/certificate uninstall is a separate broad action.

Work remains local/unpublished: no version bump, push, public installer/APK replacement or deployment. Public master/downloads remain beta6 (`acfbe14`). Broader native game compatibility, long sessions, rumble, gyro-to-native axes and native layout editing remain pending. Preserve pre-existing untracked design/skills/vendor files.

## Earlier six-stage checkpoint — December 2, 2026 (historical)

Fullscreen edge correction installed December 2: safety-rail background now paints through the 100px camera-side inset; action/canvas safe spacing remains inside their components. Actual phone before/after verified, button bounds unchanged, build/lint pass. Current phone selection is Browser 2048 (user had selected it before this fix), left open fullscreen. No public release/push/deployment.

Work branch `codex/six-stage-upgrade`; public master/downloads remain beta6 (`acfbe14`). Stages 1–4 code committed locally; stage5 protocol/generic native pad and stage6 diagnostics/help/signing preparation also implemented. All 80 Android JVM and 60 Core checks pass; native editor UI and 3 DPAPI tests pass. Builds/lint pass. Website production build plus targeted 1440/390/320px help-page accessibility/overflow checks pass. Latest debug preview installed on phone in-place on December 2; no public release/version bump, push or deployment yet.

User returned and authorized mobile checks. All 22 functional device checks passed (four optional performance probes skipped). Safe editor/gyro preview, offline cached preset preview/install/delete, fullscreen safety rail and diagnostics review were observed; the user confirmed physical gyro preview directions. QA layouts removed; both original layouts are byte-for-byte unchanged and PS5-style selected. NOVA left in connected diagnostic mode. See newest TESTING.md section. Live online preset catalog and real-game gyro/native-provider checks remain pending. Never uninstall/clear phone data.

The user chose HIDMaestro for a private review and explicitly chose to keep Windows unsigned for now. Pinned v2.4.2 source/archive review and isolated trial are ready; see `docs/GAMEPAD_PRIVATE_TRIAL.md`. SDK archive digest matched GitHub, the separate trial compiles, `--review` ran without initializing SDK/controller code, and read-only inventory found 0 matching drivers/certificates. A separate async question now asks approval for installation and XInput checks because these add drivers and machine-trusted certificates. **No installation approval has arrived and no driver/certificate change or live trial has run.** Do not treat the earlier review choice as installation permission.

Normal NOVA remains unprivileged and constructs only WindowsInputBackend. Native phone-to-provider operation still needs an isolated privileged helper, bounded same-user IPC, parent-loss watchdog and real XInput/phone checks. Stage5 is not complete. No production compatibility claim or all-six-complete claim is warranted. Continue authorized work once required approval arrives; preserve all pre-existing untracked design/skills/vendor files.

# Resume NOVA here

## Latest checkpoint — 2026-12-01

Beta 5 adds trusted-PC foreground auto reconnect and online updates. See the current section in BUILD_STATUS.md and docs/RECONNECTION.md / docs/ANDROID_ONLINE_UPDATES.md. Current artifacts: artifacts/windows/publish-win-x64/Nova.Desktop.exe (whole folder), artifacts/public/NOVA-Windows-Setup.exe and NOVA.apk. Release package io.nova.controller code8 / 0.3.0-beta.6. Design refinements are deferred. Never alter established input behavior for design work; no auto-arming on reconnect.

Read this checkpoint before historical notes below: the PC certificate now persists, so a normal restart no longer requires QR pairing. QR plus PC approval is still required once to establish remembered trust. Samsung is connected over USB. All 22 device tests passed; automatic PC restart/app-return reconnection and STOP/Allow reconnect were verified on the physical phone. Final beta 6 debug code8 is installed and reconnected in diagnostic mode; user layouts are preserved. Preserve debug app data with adb install -r; public APK signing differs from the development install.

## Historical notes


## Current checkpoint

**Newest: UI-only refresh.** User explicitly said not to disturb operations/architecture. Applied their local design skills (Downloads/ai-design-skills-main (1)), shared charcoal/warm-accent/Poppins theme, mobile layout library and separate fullscreen safety rail, desktop welcome → connect → Next → workspace. User confirmed Next opened the workspace; fullscreen and gallery inspected on Samsung. Existing editor/test features retained. All 11 operational files and Android touch-dispatch/release suffix unchanged; companion operational methods unchanged. 40 C# + 14 JVM + five device checks passed. See docs/UI_REFRESH.md.

Latest desktop UI folder is artifacts/windows-ui-preview; UI ZIP artifacts/NOVA-Windows-x64-0.2-UI-preview.zip. Phone APK updated in-place with layouts preserved; fonts include OFL licenses. Final desktop restart means QR pairing is needed again under the original certificate lifecycle. Do not infer that the old connection survives restart. Preserve this checkpoint and seek visual feedback before expanding scope. Do not add transport/backend changes under a design-only request.


**Newest checkpoint: preview 0.2.0.** User requested conserving usage and prioritizing easier connection, UI/UX and a PS5-style preset. QR pairing is implemented, installed and user-confirmed without typing. The preset has 22 controls with circle shapes, WASD/mouse sticks, touchpad and left/right click triggers. It maps to keyboard/mouse; native PS5 gamepad features remain unavailable. New checks: 40 C#, 14 JVM, five on-device, all passed; lint zero errors/ten warnings. See docs/UI_UX_0.2.md and TESTING.md.

Use `artifacts/windows-0.2-preview/Nova.Desktop.exe` and updated `artifacts/android/NOVA-debug.apk`. ZIP `artifacts/NOVA-Windows-x64-0.2.0-preview.zip`; hashes regenerated. Old folders/ZIP retained. Phone profiles preserved. Last observed session was connected in diagnostic mode (disarmed), new preset selected. Do not inject into another app without refocusing a deliberate test target. Do not restart the companion unnecessarily: it rotates the certificate and requires QR pairing again.

Next: ask for user feedback on the new layout; check the preset in Minecraft with physical simultaneous input, improve touch targets/other aspect ratios and accessibility. QR denial/paste end-to-end and sustained camera-stick behavior need target checks. Do not repeat old broad builds/tests unless code changes or failures justify it. The earlier arming-status priority below has been implemented through heartbeat replies (up to about one second propagation).


Latest update: the user resumed for Minecraft Java Edition 26.3 testing. Basic phone input passed for inventory, jump/landing, horizontal camera, W/S movement and release, and left strafe; the user confirmed manual play and took control back. See docs/compatibility/minecraft-26.3.md. The phone was connected and input armed for user play at handoff; recheck current state before sending any input. The tested Minecraft Test profile is a copy of the default profile; the separate contracts/minecraft-test.nova.json is only a prepared, undeployed draft. No application code or artifacts changed during this test.

Paused at the user's request on 2026-11-23 after the first successful browser-game test. The working implementation is committed as `980e5d4`; the milestone/handoff is recorded in a subsequent documentation commit. Preserve this working baseline and existing user layouts. Do not rebuild the project from scratch.

Start by reading BUILD_STATUS.md, TESTING.md, DEVELOPMENT_ROADMAP.md and docs/MILESTONES.md. The original specification is PRODUCT_REQUIREMENTS.md. Inspect applicable repository instructions and Git status before edits.

The user wants continued implementation using relevant ECC skills, regular self-checks, minimal unnecessary questions, and a useful free local core. Monetization is a future product aim, not an implemented feature. No accounts, cloud dependency, payments or artificial free-tier restrictions have been introduced.

## Verified baseline

- Android Kotlin/Compose app installed on Samsung SM-M176B / Android 17.
- Windows C#/.NET 10 companion; actual keyboard/mouse input through SendInput.
- Direct local Wi-Fi, TLS certificate pinning, expiring one-time pairing code, explicit PC approval, initially disarmed input, heartbeat timeout and emergency release.
- Shared profiles, local SQLite, basic Android/Windows layout editors, manual contexts and encrypted desktop-to-phone transfer.
- Browser 2048 profile and immersive mode. User-confirmed gameplay, independently observed Chrome arrow releases and a visible score of 52.
- 49 passing checks: 37 C#, nine Android JVM, three Android device checks. Detailed evidence/limits are in TESTING.md.

## Recommended next work

1. Make arming status clear on the phone. Its current connection footer says to arm on PC even when input is already live. Propagate actual host arming state and show a clear live/diagnostic indicator; test disarm, disconnect and profile-transfer transitions.
2. Improve pairing/reconnection UX without weakening certificate verification or storing codes/secrets in plaintext. Consider QR pairing and explicit persistent-device authorization after documenting the trust/lifecycle design. The current host certificate changes on each launch.
3. Continue the virtual-gamepad feasibility gate in docs/GAMEPAD_EVALUATION.md. ViGEm is retired; VirtualPad is commercially licensed; HIDMaestro is only an unverified candidate. Review provenance, licensing, signing and installation behavior before integration. Do not install drivers or change system certificate trust/security implicitly.
4. Expand profile/game detection, analog controls and editor features in small verified slices, then sensors/USB and release preparation according to the roadmap. Do not call the full product ready until its release checks pass.

Use the installed ECC Android/.NET/concurrency/testing/security/verification skills selectively. Preserve the RED/GREEN input-engine evidence in docs/TDD_EVIDENCE.md. Do not invent tests or target results, or present unavailable backends as implemented features.

## Build environment and artifacts

Workspace: `C:\Users\kushw\OneDrive\Documents\ChatGPT\NOVA`.

- Portable tools are in ignored `.tools`; caches and detailed local reports are in ignored `.local`.
- .NET SDK 10.0.404 is pinned in global.json; Java 17, Gradle 8.11.1 (checksum-pinned wrapper), AGP 8.9.2, Kotlin 2.1.20, Android SDK/build-tools 35.
- APK: `artifacts/android/NOVA-debug.apk` (debug-signed).
- Updated companion: `artifacts/windows-preview/Nova.Desktop.exe`; keep its entire folder.
- ZIP: `artifacts/NOVA-Windows-x64-0.1.0-preview.zip`; checksums: `artifacts/SHA256SUMS.txt`.
- An older companion under `artifacts/windows` was left running for the user's game. Recheck actual process/session state next time; do not assume it is still running or overwrite a running build.
- Source is committed; ignored tools, reports, APKs and ZIPs are local artifacts, not tracked in Git.

```powershell
. ./scripts/env.ps1
git status --short
dotnet run --project tests/Nova.Core.Tests --no-restore -c Release
# Full build: close the companion before publishing over its output folder
./scripts/build.ps1 -Android -Publish
# Optional authorized connected phone; preserves app installation/data
./scripts/test-device.ps1
```

NuGet/config access and network-backed builds needed escalated tool execution in this environment. Request the appropriate tool approval rather than bypassing restrictions. Android Gradle builds needed `--no-watch-fs --max-workers=2` and a quoted `'-Dorg.gradle.internal.instrumentation.agent=false'` argument on PowerShell; the scripts include them.

## Device/browser testing gotchas

- The first Gradle-managed connected test run removed its temporary target app afterward. Use scripts/test-device.ps1 (manual instrumentation with install -r, no uninstall) for future runs. Back up important user profiles before changes that could remove app data.
- Pairing fields moved when the soft keyboard appeared. Earlier automation put values in the wrong boxes. The form now uses a two-column landscape layout. Locate labels/focus afresh and validate fields; allow manual pairing when requested. Never log/store the pairing code as durable configuration.
- OS input reaches the active desktop application. Approval prompts and returning to Codex steal focus; click the game board before judging compatibility. The initial failures to move 2048 were focus/test-mode issues, not proof of a broken network path.
- Browser tools initially failed with an approval-policy error. The user changed the chat to Ask for approval, after which Chrome access worked. Recheck current permissions instead of assuming the change persists.
- Chrome's game URL redirected from gabrielecirulli.github.io/2048 to play2048.co. The game handles key-down events before the later diagnostic listener, so observed key-up events plus visible gameplay were used as evidence. A direct CDP key press was a separate diagnostic control, not phone-input evidence.
- The Chrome MCP rejected screenshots saved to this workspace as outside its configured roots; inline screenshots worked. Do not work around a denied filesystem path.
- Windows UI automation used the computer-use skill and node_repl's @oai/sky APIs. Re-read its required guidance before resuming UI automation. Avoid taking over the user's active game unnecessarily.

## Suggested resume message

“Continue NOVA from NEXT_SESSION.md. Preserve the verified controller, use the relevant ECC skills, implement the next slice, and verify it before moving on.”
