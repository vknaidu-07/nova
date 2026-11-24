# Windows UI polish — 2026-11-24

Scope: Windows presentation only. Preserves the existing Copilot font/palette edits, receiver architecture, manual approval, input engine, bindings, storage and Android app.

## Visual review

| Before | After | Why |
| --- | --- | --- |
| Mixed native/custom button painting left rough corners | Single owner-painted buttons with keyboard and accessible Press support | Clean edges across default, hover, pressed and disabled states |
| Phone approval blended into connection instructions | Reserved request banner above page content, named phone and prominent Approve phone action | Makes the required decision easy to find without automatic approval |
| Static welcome copy and schematic | Brief word reveal, soft pink emphasis and matte 2.5D controller illustration | Adds character without continuous animation or runtime dependencies |
| Synthetic font weights and low-contrast red fills | Actual Inter/Manrope font families and darker action fills | Cleaner typography and at least 4.5:1 normal-text contrast on primary action states |
| Harsh diagnostic list borders and dark disabled switch text | Borderless lists and readable owner-painted input checkbox | Consistent dark surfaces and visible disabled state |

## Motion and skills

Installed the user-requested `emilkowalski/skills` and `greensock/gsap-skills` packs locally for Codex. Applied Emil's animate/design-engineering guidance to a one-time 280 ms welcome reveal (30 ms stagger, 160 ms word duration, ease-out). Windows client-area animation preference and high contrast settle the heading immediately. The timer stops after the reveal and is disposed with the control. No motion delays status, pairing or control actions.

GSAP targets JavaScript; the existing WinForms app uses native drawing/timing instead of adding a web runtime. The controller illustration is static 2.5D artwork, not a 3D engine.

## Verification

- Final self-contained Windows publish succeeded in `artifacts/windows-polish-final`.
- Existing executable regression suite: 40 passed, 0 failed.
- Focused offline UI smoke checks: 29 passed, covering button corner pixels across five states, disabled activation, single Space activation, accessible Press/role, easing endpoints and banner bounds.
- Inspected welcome, connection, overview, layout studio and diagnostics in the Windows app. Final welcome build opened successfully. Earlier running preview observed the phone connected and diagnostic movement events.
- Approval banner inspected using a clearly labeled offline visual fixture; live approval on the final package has not been rechecked.
- SHA-256 comparison: all 35 baseline Android/backend files unchanged. CompanionForm receiver/pairing methods from Start onward unchanged.
- Android was not rebuilt or installed during this Windows-only pass.

The installed skill files and smoke harness remain local and are excluded from the UI source commit.
