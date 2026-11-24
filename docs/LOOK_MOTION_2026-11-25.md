# Look movement refinement — 2026-11-25

User reported intermittent/sticky camera movement in Minecraft compared with the laptop touchpad. This is a scoped Android input improvement, not a claim that all observed stutter has been diagnosed.

## Findings and change

Hot path: native touch / Look-stick callback → Android WebSocket send → pinned TLS → host validation → armed InputEngine → Windows relative SendInput → game camera.

- Trackpad previously rounded each individual delta before sending. Repeated 0.125 px movements at 1.5 sensitivity produced no output at all. Per-pointer fractional accumulation now preserves total distance; a synthetic 200-sample sweep produces 37 units against an ideal 37.5, versus zero previously. No smoothing filter or delayed movement queue is added.
- Look stick previously emitted a fixed displacement from `postDelayed(16)`, independent of actual elapsed time. It now runs on display animation frames and integrates monotonic elapsed time while retaining the original 18 units / 16 ms nominal speed. A 32 ms integration cap prevents replaying large camera movement after a UI stall.
- Trackpad consumes the final lift coordinates. Cancellation, removal and detach discard per-pointer state; a released Look stick stops its scheduled frame callback.

The MOVE stick dead zone/bindings, buttons, profiles, UI theme, protocol, pairing, host, Windows injection and emergency-stop architecture remain unchanged. The circular LOOK stick remains velocity-based; the touchpad remains displacement-based.

## Verification and limits

- 22 Android JVM tests passed (eight new movement cases). Covers fractional swipes, reversal, independent pointers, event batching, steady 60/90/120 Hz, uneven intervals, tiny stick output, neutral stop and stall capping.
- All seven device tests passed: slow native trackpad movement/final lift and cancellation between gestures, plus the five existing pointer/clipping checks.
- Android debug app and instrumentation APK built successfully and were installed on the connected Samsung phone with app data preserved. Updated APK: `artifacts/android/NOVA-look-motion-debug.apk`.
- No end-to-end camera latency, Wi-Fi p50/p95/p99 or subjective Minecraft smoothness has been measured in this pass. Network jitter or game settings could still contribute. Do not infer a measured latency improvement from the synthetic arithmetic tests.

Android's frame callback semantics: [View.postOnAnimation](https://developer.android.com/reference/android/view/View#postOnAnimation(java.lang.Runnable)).
