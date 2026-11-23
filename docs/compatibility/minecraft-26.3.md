# Minecraft Java Edition 26.3 hardware check

Date: 2026-11-23. Result: basic keyboard/mouse gameplay VERIFIED within the scope below; user also confirmed that manual play works.

## Environment and method

- Windows x64, Minecraft Java Edition 26.3, existing singleplayer Survival world.
- Samsung SM-M176B / Android 17 running NOVA preview 0.1.0, paired to the Windows preview through pinned TLS over local Wi-Fi. USB/ADB supplied Android touch gestures; it was not the controller transport.
- The deployed **Minecraft Test** profile is a separately saved copy of the default Keyboard + mouse profile. The On foot context supplies WASD, JUMP (Space), USE (E), trackpad and mouse buttons. Existing profiles were preserved.
- Minecraft's F3 overlay and fullscreen were enabled directly on the PC for observation. These setup keys are not counted as phone input evidence. Tests used short phone gestures while the game had focus, with a fresh visual baseline before each controlled gesture.

## Observed results

| Check | Result | Evidence |
| --- | --- | --- |
| Inventory E | PASS | Phone USE opened the crafting/inventory screen; a second phone USE closed it. |
| Jump and release | PASS | Phone JUMP raised Y from 65.00000 to 66.24919; a later observation returned to 65.00000 with unchanged horizontal coordinates. |
| Horizontal camera look | PASS | Controlled 55-pixel rightward phone trackpad swipe changed yaw from -129.4 to -116.7 degrees; pitch stayed 27.3 and position stayed (-110.079, 65, 206.532). |
| Forward W and release | PASS | A 250 ms phone hold moved X/Z from (-110.079, 206.532) to (-109.121, 206.050). A later observation retained those coordinates. |
| Backward S and release | PASS | A 200 ms phone hold moved X/Z to (-109.887, 206.435); the next observation retained those coordinates. |
| Left strafe A | PASS | A 150 ms phone hold moved X/Z to (-110.078, 206.054), with Y=65 and unchanged facing. |
| Right strafe D | NOT PERFORMED | The queued gesture was cancelled before its focus marker was supplied when the user took over manual testing. Prior Windows diagnostic-pad D evidence is separate. |
| Manual gameplay | USER CONFIRMED | User: “i can test it my self and its working”. This does not establish individual unobserved controls. |

An earlier camera attempt overlapped extra movement/inventory input and was discarded as inconclusive. The controlled repeat above followed the user's agreement to leave controls untouched. At handoff the last observed game state was the pause menu. NOVA was left connected and armed for the user's requested manual play; no further phone gestures were sent.

## Limits and follow-up

No controlled attack, placement, sprint, sneak, vertical camera, simultaneous movement/look/jump, long-duration session, disconnect-during-game or latency benchmark was completed. Mouse-button controls were avoided during the automated world check. This is one game's basic input acceptance, not broad game compatibility or release readiness.

The separate `contracts/minecraft-test.nova.json` is a prepared draft with explicit inventory/sprint/sneak/menu controls and no attack/place buttons. It was **not** imported or deployed during this check and must not be confused with the tested default-profile copy.

Next: complete remaining controls and physical simultaneous-touch play in a safe test world; improve the Minecraft-specific layout and the phone's actual live/disarmed status indicator. F3/fullscreen were left as diagnostic setup when the user took over; F3 and F11 toggle them.
