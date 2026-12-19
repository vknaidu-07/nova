# Centered phone approval

The Windows companion now opens an owned modal dialog when a new phone requests pairing. It replaces the approval banner above the page content, so the decision is visible from every companion page.

The dialog uses NOVA's existing colors, type and buttons. It shows the requesting phone's name, explicit **Approve phone** and **Reject** actions, and the remaining approval time. A minimized companion restores before displaying the request. The popup stays centered over NOVA without becoming a global always-on-top window.

Closing the window, Escape, the default Enter action, expiry, Stop input and companion shutdown reject an unresolved request. An expired decision cannot be changed by a late approval click. Remembered-phone reconnection and real-input activation retain their existing behavior.

No changes were made to the host protocol, phone trust storage, Android app, Xbox output or driver/helper implementation.

## Validation

- Desktop/test projects build without warnings or errors.
- Six isolated Windows dialog checks pass: centering and explicit approval, rejection, Escape mapping, close, late approval after expiry, and automatic closure after an external timeout/stop decision.
- Existing desktop bridge and protected-storage regression checks pass.
- The rendered dialog was inspected for readable text and visible actions.
- The private Windows companion was published to `artifacts/windows/xbox-preview` and opened successfully with real input off. Its existing Xbox helper remains bundled.

Run `dotnet run --project tests/Nova.Desktop.Tests -c Release -- --approval-ui-check` in NOVA's build environment for the isolated checks. `--approval-ui-snapshot` additionally writes a rendered preview to `artifacts/approval-popup.png`; `--approval-ui` opens a temporary manual preview. These modes create no receiver, trust grant or game input.

This change updates the local development companion. It does not replace the website's downloadable installer or publish a new release.
