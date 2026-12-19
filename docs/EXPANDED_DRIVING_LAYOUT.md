# Expanded Driving Wheel

The user requested a fuller driving controller and selected a general racing layout with bindings they will configure. This extends only Driving Wheel. The existing Xbox screen/right-stick handling, shared controller surface, transport, Windows backend and Touchpad + Keyboard layout stay unchanged from `6d6864b`.

## Controls

The main surface retains the wheel, gas, brake and handbrake geometry, adding a central Boost button and LOOK pad. The bottom row has Race, Camera, Vehicle, Assists and Custom banks. Race keeps camera switching and look-back shortcuts alongside gears, clutch, reverse gear, reset and pause. The complete binding list has 35 actions. Vehicle actions cover horn, lights, wipers, engine and indicators/hazards. Assists include cruise, pit limiter, DRS/push, traction and ABS. Four custom actions have editable labels.

General keyboard defaults retain A/D steering, W/S pedals and Space handbrake; Boost uses Shift. Actions unavailable in a particular game must be assigned to its supported controls. Optional actions start unassigned. Defaults are a starting point, not a game-specific compatibility claim.

LOOK sends fractional relative mouse motion in keyboard/mouse mode. Camera settings include sensitivity and an optional key/mouse button held only while looking, such as right-click for drag-to-look games. Native mode uses the existing right-stick fields, with a floating grip origin, bounded vectors and immediate release to center. Native steering and pedals retain left-stick X and RT/LT. Additional native actions use configurable existing gamepad buttons. No new packet type, driver or PC mode change is introduced.

Bindings is a full-screen editor with Main/Race/Camera/Vehicle/Assists/Custom groups, searchable keyboard/mouse choices including punctuation and numpad keys, optional gamepad button mappings, and Save/Cancel/Defaults. Camera pad options are grouped under Camera. Edits remain drafts until Save. The existing `nova-driving` preferences gain additive keys; existing wheel settings and stored profiles are preserved.

## Ownership and lifecycle

Wheel/pedal/boost/look pointers and action-row owners remain independent. Moving across an action button never activates a neighbour. Multiple owners of one action keep it held until all release; separate actions mapped to one keyboard key keep separate receiver ownership IDs. Bank/binding/live/mode changes, focus loss, resize, detach, STOP and gyro loss clear held input. Preview contacts are not inherited on enable.

Gyro selection remains selected through driving menus. The interactive gate drains output and stops sampling while unfocused or configuring, then starts fresh calibration when control returns. Old Xbox/gyro-aim sources are untouched. Drawing rectangles and action-bank lists are reused rather than allocated per frame. Action-row accessibility provider callbacks and screen bounds are tested; an end-to-end TalkBack workflow was not performed.

## Verification

- Final debug app/test APKs built; all 119 JVM tests passed with no failures/errors.
- Lint: zero errors, 29 warnings, matching the previous warning count; no suppression added. Older accessibility API compiler deprecations remain for the Android 8-compatible provider implementation.
- Final SM_M176B physical run: 10 passed (six expanded-driving checks plus four existing utility/wheel checks). These capture callbacks locally and send no PC input. Coverage includes simultaneous gas/boost/look snapshots, historical mouse motion and hold/release order, duplicate auxiliary owners, stale-preview cancellation, action-bank ownership, provider click/bounds, preference round-trip/reset/fallback, and existing wheel/pedal focus/canvas safety.
- An initial history test used pointer ID 1 on DOWN and implicit ID 0 on MOVE; its fixture was corrected, and the final exact APK run passed. Do not count repeated runs as additional distinct tests.
- On-phone visual checks covered the landscape controller, binding groups, camera key picker, scroll to the fourth custom action with Save/Cancel visible, and Gyro remaining selected after changing to Vehicle. No user bindings were saved during the manual checks. The selected game-specific bindings remain for the user to configure.
- Protected source diff against `6d6864b` is empty for Xbox/gamepad, shared surface, connection, desktop and Windows source paths. MainActivity adds only the Driving Wheel relative-mouse callback.

Evidence is ignored under `artifacts/extra-layouts/expanded-driving-{complete-build.log,complete-device.txt,complete.png,bindings.png,camera.png,custom.png,vehicle.png}`. The debug preview is installed in place; pairing and profiles were not cleared. The new controls are a development checkpoint, not a new public APK release: the website's signed beta 7 artifacts remain unchanged. A subsequent public release must increment versionCode/versionName and retain the existing release signing key.
