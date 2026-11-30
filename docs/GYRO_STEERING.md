# Motion steering

NOVA's Android app can turn the phone like a steering wheel. This first version holds a left or right keyboard key through the existing v1 controller connection. It does not expose an analog wheel/gamepad axis, add a driver, change pairing, or change desktop input processing.

## Use

1. Choose **Steering** in the Library sidebar, or open a controller and choose **Gyro steering**. It is also available under **Library → Settings → Set up gyro steering**.
2. Try the preview. Hold the phone comfortably and still for a moment to capture straight ahead; turn it clockwise for right and counterclockwise for left. **Set center** captures a new neutral pose. Preview sends no PC input.
3. Choose **A / D** or **← / →** to match the game's steering keys. Lower **Turn at** angles are more sensitive. The **Center dead zone** determines when a held turn releases. **Reverse steering** swaps left/right.
4. Connect the PC, enable real input there, and focus the game. Hold the phone at neutral and choose **Center and enable steering**.
5. In fullscreen, **Center** recalibrates and **Gyro off** disables steering. Menu/STOP remain in the reserved sidebar. Manual touch buttons and pedals continue to work; avoid holding conflicting manual left/right keys at the same time.

Steering starts off on every launch and stops when NOVA loses window focus, pauses, disconnects, changes layouts/layers, enters editing or opens pairing. Reconnection does not silently enable it. Returning from the preview captures a fresh neutral pose before sending keys. PC arming changes and controller resets also require a fresh neutral pose. Settings persist on this phone; the existing v1 layout import/export format is unchanged and does not include motion settings. No game preset was added to the APK.

## Sensor path

`SensorManager` prefers `TYPE_GAME_ROTATION_VECTOR`, with `TYPE_ROTATION_VECTOR` as fallback. Availability is checked at runtime. The manifest's gyroscope feature is optional, so devices without a compatible sensor can still install NOVA and use touch controls. The requested sample period is 10,000 µs with no batching; actual rates depend on the device. No high-rate sensor permission is requested.

The dedicated `NOVA-steering` handler thread normalizes the quaternion and captures a stable neutral pose over at least 180 ms and eight samples. Device-local Z swing/twist decomposition measures wheel rotation relative to that pose, independent of world north and the two landscape orientations. A time-based 12 ms filter and separate turn/return thresholds suppress chatter. Defaults are a 12° turn threshold and 4° center dead zone.

The hot path reuses its sensor arrays, sends only press/release transitions, and uses the independent `gyro-steering` input owner. Existing desktop action ownership keeps a gyro release separate from a finger-held key. UI state is published at most 20 Hz, except immediate direction/calibration changes. There is no per-sample Compose redraw or sensor packet stream.

Samples older than 100 ms are discarded. A sensor timestamp gap above 250 ms invalidates calibration. A 100 ms watchdog releases steering if fresh readings stop for 250 ms; scheduling can add up to the watchdog interval. Mode changes, recenter and shutdown release the gyro owner and unregister listeners as appropriate. These are configured bounds, not measured end-to-end game latency claims.

Android references: [game rotation vector](https://developer.android.com/develop/sensors-and-location/sensors/sensors_position#sensors-pos-gamerot), [motion sensors](https://developer.android.com/develop/sensors-and-location/sensors/sensors_motion), [quaternion conversion](https://developer.android.com/reference/android/hardware/SensorManager#getQuaternionFromVector(float[],%20float[])).

## Verification

- `SteeringTest`: stable calibration, arbitrary neutral poses, both landscape orientations, clockwise/counterclockwise direction, pitch/yaw rejection, quaternion sign changes, hysteresis, inversion, invalid/out-of-order samples, stalls, preview isolation, transition-only output, rebinding and settings validation.
- `SteeringHardwareTest`: foreground motion readings from a real phone, preview sends no PC input, listeners stop updating after OFF, preference round-trip and corrupt preference fallback.
- Existing Android touch tests and APK checks remain applicable. Physical tilt direction, on-device layout and game behavior are checked separately before claiming those outcomes.

Verified on the connected Samsung SM-M176B: 48 JVM tests, 10 on-device tests (two steering/sensor/preference checks plus eight touch regressions), and zero Android lint errors. The user also tested the live preview and confirmed that its wheel and Left/Right labels follow the correct physical direction. End-to-end behavior in a particular racing game has not yet been confirmed.

Introduced in Android `0.3.0-beta.3`, code `5`. The APK update must use the same signing key as the existing installation. The development phone's debug installation is updated with the debug key; public downloads use the existing private release key.
