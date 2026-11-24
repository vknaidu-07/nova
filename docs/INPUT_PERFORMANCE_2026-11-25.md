# NOVA input performance engineering — 2026-11-25

## Result and scope

The largest reproducible improvements came from **Android TCP small-packet handling** and **Android touch delivery**, without replacing the architecture. The existing v1 pinned-TLS WebSocket, manual PC approval, ordered reliable input, layout contract and safety gates remain intact. No USB input transport, drivers, administrator requirement, UI redesign, new connection flow or new user setting was introduced. ADB was used only for deployment and test orchestration; live input benchmarks used Wi-Fi.

All measurements below came from this laptop and the connected Samsung SM-M176B. Raw local logs are under `artifacts/input-performance`; the sanitized numeric evidence is committed-ready at [benchmarks/results/2026-11-25.json](../benchmarks/results/2026-11-25.json). Repeatable tools and their limits are described in [benchmarks/README.md](../benchmarks/README.md).

**This does not establish finger-to-photon latency or certify every game's input compatibility.** No cross-device timestamp subtraction or RTT/2 estimate is used. The user subsequently accepted the resulting input feel, describing it as perfect. This is subjective acceptance, not an additional instrumented latency measurement.

## 1. Existing architecture and measurement coverage

| Stage | Existing implementation / observation | Measurement and limitation |
| --- | --- | --- |
| Finger / touchscreen scan | Samsung touchscreen produces physical samples | Hardware contact-to-sensor delay is unmeasured; no high-speed camera or electrical trigger |
| Android hardware timestamps | MotionEvent uptime time base | Observed median inter-sample interval 6 ms, with 1 ms timestamp resolution; not a claim about maximum hardware sampling capability |
| Android delivery / batching | Native View receives MotionEvents on UI thread | Physical captures measured sample age at callback and historical/current counts |
| Coordinate extraction | Pointer IDs, normalized layout geometry, native hit tests | Multitouch regressions retained; historical trackpad reversals now tested |
| Movement mapping | Fixed sensitivity; circular LOOK is velocity based; trackpad is displacement based | Repeatable slow/fast/micro/reversal/circle/stop arithmetic traces; no claim of human preference |
| Frame scheduling | Previously fixed displacement on postDelayed(16) | Elapsed-time integration on animation frames; nominal speed retained, 32 ms stall cap |
| Send / serialization | Synchronized ControllerConnection.send, JSONObject, OkHttp writer | On-device serializer A/B; synthetic sender enqueue timings include harness and scheduling overhead, not isolated production UI blocking time |
| Buffering | OkHttp writer queue, then TCP/TLS buffers | Queue peak measured during stream; existing 64 KiB overload stop retained. Kernel/NIC queues not individually measured |
| Network | Persistent WebSocket over pinned TLS on local Wi-Fi | Phone-local move + heartbeat barrier RTT; raw TLS / authenticated UDP floor probes; no unsynchronized one-way latency calculation |
| Desktop reception | Kestrel async receive; per-message buffer/copies and linked timeout source | Loopback full-host baseline/candidate, allocation/CPU measurements and fragmentation tests |
| Decode / validation | Protocol v1, JSON depth/size/range/duplicate checks, session/sequence validation | Existing malformed cases also tested through new memory overload; all checks remain enabled |
| Execution scheduling | Network worker → session lock → engine lock; no UI dispatch in input execution | Existing direct scheduling retained; UI status reporting is asynchronous and rate-limited |
| Windows injection | Relative SendInput; scan-code keyboard and mouse flags | Zero-event marshalling experiment only; actual event-delivery latency is unmeasured |
| Game / compositor / panel | Game-specific raw input and rendering | Not captured by sink benchmarks; display presentation and game camera timing remain unmeasured |

The device reported an active **90 Hz display**, with 60/90 Hz display modes. Its measured touch sample timing is a separate observation. The callback observer records timestamps only, is null by default and adds no diagnostic data collection in ordinary use.

## 2. Original baseline

Baseline Windows production sources correspond to UI checkpoint `6db036d`; their SHA-256 values were saved before editing. The original Android wire path was recreated in the benchmark with its original JSONObject encoding and default socket factory. The prior, uncommitted fractional-motion draft was retained and explicitly tested against the original per-event rounding/fixed-tick behavior.

| Baseline measurement | P50 | P95 | P99 | Scope |
| --- | ---: | ---: | ---: | --- |
| Physical touch delivery age, 391 samples | 9 ms | 11 ms | 12 ms | Android-provided sample time to View callback |
| Initial Wi-Fi move + barrier RTT, 600 samples | 70.15 ms | 146.18 ms | 240.25 ms | Includes two client packets, host dispatch and acknowledgment |
| Final original-setting Wi-Fi repeat, 200 samples | 72.03 ms | 148.31 ms | 179.00 ms | Same benchmark form as selected-setting repeat |
| Desktop loopback A1, 1,000 samples | 0.333 ms | 0.578 ms | 0.807 ms | Production TLS receiver to recording sink, plus acknowledgment |
| Desktop loopback A2, 1,000 samples | 0.322 ms | 0.632 ms | 0.943 ms | Reverse-order repeat |

Observed Wi-Fi jitter is substantial. It cannot be assigned entirely to NOVA, TCP, Wi-Fi interference or power management from these measurements alone. TCP application delivery success does not prove zero wire-level packet loss or retransmission.

## 3. Selected optimizations and evidence

### Android TCP_NODELAY — selected

Kestrel already defaults to TCP_NODELAY, but NOVA's OkHttp 4.12 raw socket path did not explicitly configure it. A socket factory now disables Nagle batching before connect, preserving TLS, exact certificate pinning, URLs, pairing, state messages, sequencing and reliability.

An A/B/B/A experiment held JSON encoding and the baseline receiver constant:

| Run | Android setting | P50 RTT | P95 RTT | P99 RTT |
| --- | --- | ---: | ---: | ---: |
| A1 | Original socket | 69.64 ms | 132.36 ms | 159.16 ms |
| B1 | TCP_NODELAY | 13.97 ms | 99.82 ms | 123.74 ms |
| B2 | TCP_NODELAY | 12.74 ms | 20.91 ms | 68.07 ms |
| A2 | Original socket | 68.84 ms | 144.80 ms | 172.64 ms |

Each run used 200 measured samples after warm-up. The median reduction repeated when returning to A; tail variability remained. Final full-candidate Wi-Fi repeat measured **12.17 / 20.01 / 59.88 ms P50/P95/P99**, against **72.03 / 148.31 / 179.00 ms** for original settings. These are RTT measurements, not total input latency. They do not prove identical performance on other networks/devices.

### Unbuffered touch delivery — selected for Look gestures

`requestUnbufferedDispatch` is requested on Look/trackpad gesture capture, while editing and other mappings retain their behavior. Unsupported/ignored requests fall back to normal Android delivery; meaningful historical samples are still handled.

| Capture | Samples | Historical samples | P50 age | P95 age | P99 age | Maximum |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Buffered | 391 | 194 | 9 ms | 11 ms | 12 ms | 13 ms |
| Unbuffered requested | 3,134 | 25 | 2 ms | 3 ms | 8 ms | 32 ms |

These were separate physical swipe sessions with different durations and gestures, not identical prerecorded hardware trajectories. The higher-sample run had a larger absolute maximum despite better typical age. The observed improvement and much lower batching support selection; they are not a guarantee of a 2 ms acquisition bound. Higher input frequency can cost additional radio/CPU power; battery and thermal effects have not been certified.

### Precise movement and historical samples — selected

- Fractional movement is retained independently per pointer. In a synthetic 200 × 0.125 px sweep at sensitivity 1.5, old rounding emitted zero units against an ideal 37.5. The selected mapping emitted 37, a 0.5-unit endpoint error.
- LOOK-stick displacement uses actual elapsed monotonic time on display frames. Unit cases cover steady 60/90/120 Hz, uneven intervals, small deflections, neutral stop and stalled callbacks. A 32 ms cap prevents large catch-up jumps after a UI stall; it intentionally discards excess stalled time instead of replaying stale motion.
- Trackpad history is consumed chronologically before current coordinates. A device test verifies a +30/-30 reversal in one batched MotionEvent is not lost when the final position matches the start.
- Final lift coordinates are consumed; cancel, detach, profile changes and pointer removal discard captured state. There is no prediction tail, delayed smoothing queue or movement replay after release.

### Serialization — selected

The v1 packet format is unchanged. Direct JSON encoding avoids constructing a map/JSONObject for each input. Quotes, slashes, all control characters, Unicode and randomized strings are round-trip tested; existing integer clamps and optional-field semantics remain intact.

Four alternating rounds on Android, 10,000 samples per variant per round:

| Encoder | P50 range | P95 range | P99 range |
| --- | ---: | ---: | ---: |
| JSONObject | 14.77–15.69 µs | 20.50–22.77 µs | 30.46–37.50 µs |
| Direct JSON | 5.38–8.27 µs | 7.81–11.31 µs | 12.12–17.46 µs |

ART allocation-counter estimates also decreased, but include timing-collector and other-thread allocations; they are not presented as exact encoder-only bytes. An initial serialization run used a mismatched target APK and failed class loading. It was excluded, the matching APKs installed, and the successful comparison rerun.

### Desktop allocation reduction — selected with a documented tradeoff

The receiver reuses one bounded buffer per connection, parses memory without copying the packet, and reuses its linked read deadline. The public Receive helper and existing span/string parsing entry points remain available. Message strings remain independent of buffer reuse. Size/depth/duplicate/session/sequence/range/rate gates, five-second watchdog, release ordering and emergency stop remain active.

For the same 1,100-movement / 2,200-message loopback workload (client and host in one process):

| Variant | Allocations | Process CPU | P50 RTT | P95 RTT | P99 RTT |
| --- | ---: | ---: | ---: | ---: | ---: |
| Original A1/A2 | 18.50–18.51 MB | 3.02–3.06 s | 0.322–0.333 ms | 0.578–0.632 ms | 0.807–0.943 ms |
| Candidate B1/B2 | 7.96–8.02 MB | 1.89–1.92 s | 0.336–0.341 ms | 0.642–0.670 ms | 0.848–0.902 ms |

Allocation fell about 57% and measured CPU about 37%; **latency did not improve**. Median/P95 shifted upward by small absolute amounts (roughly 0.01/0.05 ms), while P99 ranges overlapped. This is an explicit resource-efficiency tradeoff, not a claimed latency win. It was retained because the allocation/CPU reduction was repeatable and the absolute timing difference was below 0.1 ms, small relative to measured Wi-Fi variation. Re-evaluate if a stricter local timing budget is required.

### Windows marshalling — selected

Single-event SendInput now passes a blittable input by readonly reference rather than allocating a one-element array. In the zero-event probe, median wrapper overhead changed from about 0.7 to 0.5 µs, P99 from 4.5 to 0.8 µs, and measured allocation from 64 to approximately zero bytes/call. The probe passes count=0 and injects nothing. **It does not measure count=1 kernel delivery, cursor presentation or game camera latency.** Relative movement flags, error handling, scan-code mappings and button flags are unchanged.

## 4. Competing approaches

| Experiment / proposal | Evidence | Decision |
| --- | --- | --- |
| Existing secure WebSocket with TCP_NODELAY | Repeated large median RTT reduction with original receiver/encoding held constant | Ship; no connection-method or wire-contract change |
| Raw pinned-TLS fixed 32-byte binary echo | 300 valid echoes: 4.77 / 97.43 / 117.25 ms P50/P95/P99 | Transport-floor experiment only. Omits production pairing/validation/execution and had worse tails than final WebSocket repeat; not a justified replacement |
| AES-GCM UDP echo, unique nonces and sequence checks | Corrected probe: 300 valid echoes, 3.40 / 52.19 / 99.01 ms; zero echo timeouts in this run | Do not ship. Does not test a secure production handshake, congestion/loss recovery or reliable critical-event coexistence; no consistent tail advantage established |
| Hybrid UDP motion + reliable buttons | Would require authenticated channel negotiation, state/reordering/freshness rules and compatibility work | Defer; no production architecture change without a comparable measured benefit |
| Binary production packets / timestamp reconstruction | Lower echo payload overhead is visible, but small JSON encode cost is already measured in µs; one-way clock synchronization absent | Keep compatible v1 JSON; no cross-device time subtraction |
| Intentional batching / interpolation | Would add a waiting window; unbuffered acquisition measured better here | Keep immediate events; no extra smoothing queue |
| Adaptive acceleration / nonlinear gain | Established flat/adaptive models researched; exploratory synthetic gain changes traversal and endpoint mapping | Keep current sensitivity/linear mapping and user experience; no calibrated, user-accepted benefit established |
| EMA smoothing (exploratory α=0.35) | Synthetic stop trace continued emitting for four 8 ms samples | Reject added tail for game aiming |
| 8 ms velocity prediction | Synthetic trace showed up to 3 units of lead and a corrective sample after stop | Reject without a measured finger-to-screen model and overshoot acceptance |
| Dedicated threads, lock-free/ring queues, high priorities | Current host dispatch is direct; loopback P99 below 1 ms; extra scheduling would add complexity/queueing | No measurable justification; retain locks and direct dispatch |
| Absolute cursor positioning / coalescing flags | Would change relative FPS semantics or legacy mouse-message behavior; no measured game benefit | Retain relative SendInput and existing monitor behavior |

The first UDP harness consumed only one datagram per request and could let a stale reply desynchronize later samples. Those results were marked invalid. The corrected harness discards stale replies and waits for the matching sequence under a deadline; only the final valid probe is in the selected comparison. Zero echo timeouts in 300 requests is not a general packet-loss guarantee.

## 5. Sustained/load verification

A synthetic stream sent **10,800 movement messages in 130.18 seconds**, with periodic barriers, a held mouse button in the **sink only**, and two CPU spin workers in the receiver process. The sender requested an 11 ms period but achieved roughly **83 moves/s**; this is measured test-loop throughput, not the phone's maximum touch rate.

- Sink: 10,800 moves, one press, one release, zero held inputs at completion; no application-message loss observed.
- Periodic barrier RTT, 121 samples: P50 13.01 ms, P95 37.37 ms, P99 89.55 ms, max 111.92 ms.
- Sender interval: P50 11.92 ms, P95 12.80 ms, P99 14.35 ms; standard deviation 0.72 ms.
- Maximum sampled OkHttp queue: 293 bytes, below the existing 65,536-byte stop threshold.
- Sender test-thread CPU: 8.01 s over 130.18 s; excludes other client threads.
- Sink process CPU included two busy workers (about two logical cores of load). Final working set was 68.96 MB, not a measured peak or isolated production-app footprint.

This checks a bounded two-minute synthetic stream under CPU load, not a multi-hour physical gaming session. No global network settings, Wi-Fi interference generators, kernel drivers or elevated thread/process priorities were used. Real radio congestion and wire retransmissions were not isolated or controlled.

## 6. Compatibility, verification and changed files

- 42 desktop protocol/input/safety checks passed. Added memory-buffer lifetime and fragmented movement/button-order coverage; malformed packets are tested through memory parsing too.
- 26 Android JVM checks passed. Eight native device input checks passed, including historical reversal, slow motion/final lift, cancellation, independent pointers, circle hit areas and clipping.
- Android lint: zero errors, ten warnings. Windows self-contained publish and Android app/test builds succeeded.
- UI checkpoint files for desktop and mobile and ControllerSurface drawing code match `6db036d`; layouts, colors, typography and hit geometry were not redesigned.
- Existing devices keep the same protocol. Unbuffered delivery uses an API older than NOVA's minimum Android version; historical processing remains a fallback. Existing sensitivity and profile formats are preserved.

Production input files changed:

- Android `ControllerSurface.kt`, new `domain/LookMotion.kt`: acquisition, history, fractional movement and frame pacing.
- Android `data/ControllerConnection.kt`, new `InputPacketEncoder.kt` and `LowLatencySocketFactory.kt`: same connection/wire contract with measured send-path improvements.
- `src/Nova.Core/Protocol.cs`: compatible memory parsing.
- `src/Nova.Host/ControllerHost.cs`: bounded receive-buffer/deadline reuse.
- `src/Nova.Desktop/WindowsInputBackend.cs`: allocation-free single-input marshalling.

Tests and diagnostics: `ControllerSurfaceTest.kt`, `InputPerformanceTest.kt`, `LookMotionTest.kt`, `InputPacketEncoderTest.kt`, `tests/Nova.Core.Tests/Program.cs`, `benchmarks/` and input performance reports. Performance tests are opt-in; normal use has no telemetry capture enabled.

## 7. Artifacts and remaining limits

Android is updated on the connected phone with app data retained. APK: `artifacts/android/NOVA-input-performance-debug.apk`. Companion package: `artifacts/windows-input-performance`, launched successfully and listening on the existing port. The real phone QR request reached the new companion; final approval remains a user action. Reconnect using the existing QR flow after restarting the apps. The old companion remains wire-compatible with the new phone build; the new package includes the desktop resource improvements.

Still unmeasured: physical finger-to-photon latency, sensor firmware/contact delay, per-stage kernel/NIC queues, actual count=1 SendInput delivery, game's raw-input handling, presentation latency, battery/thermal cost, multi-monitor physical acceptance and multi-hour stability. No claim is made that all possible stutter or game/cloud incompatibility is eliminated. The user subsequently confirmed satisfaction with the resulting input feel. Broader game/device acceptance and the unmeasured stages above remain separate from that confirmation.

## Primary technical references

- Android [MotionEvent batching and sample timestamps](https://developer.android.com/reference/android/view/MotionEvent), [unbuffered View delivery](https://developer.android.com/reference/android/view/View#requestUnbufferedDispatch(android.view.MotionEvent)) and [frame callbacks](https://developer.android.com/reference/android/view/View#postOnAnimation(java.lang.Runnable)).
- [Kestrel socket defaults](https://github.com/dotnet/aspnetcore/blob/main/src/Servers/Kestrel/Transport.Sockets/src/SocketTransportOptions.cs) and [OkHttp 4.12 connection implementation](https://github.com/square/okhttp/blob/parent-4.12.0/okhttp/src/main/kotlin/okhttp3/internal/connection/RealConnection.kt).
- Microsoft [SendInput](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-sendinput) and [relative mouse input/coalescing semantics](https://learn.microsoft.com/en-us/windows/win32/api/winuser/ns-winuser-mouseinput).
- libinput [flat/adaptive pointer-acceleration models](https://wayland.freedesktop.org/libinput/doc/latest/pointer-acceleration.html). The exploratory synthetic gain in this repository is not a libinput implementation.
