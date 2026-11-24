# NOVA input benchmarks

These tools are opt-in development diagnostics. They do not change the app's UI or connection methods. **All desktop network benchmarks use a sink backend and cannot move the Windows cursor, press a key or hold a real mouse button.** ADB deploys/starts the phone tests; benchmark input travels over Wi-Fi, never USB.

From the repository root in PowerShell:

```powershell
. ./scripts/env.ps1
dotnet run --project benchmarks/Nova.InputBench -c Release -p:RestoreConfigFile="$PWD/NuGet.Config" -- loopback out=artifacts/input-performance/desktop.json
```

`micro` measures parser/serializer and Windows marshalling overhead. The Windows marshalling probe deliberately passes **zero events** to SendInput: it cannot measure actual event delivery or a game's rendering latency. `loopback` additionally exercises the real pinned-TLS host, protocol validation and armed engine against a sink. Its move-then-heartbeat acknowledgment measures RTT, not one-way latency.

The Android `InputPerformanceTest` methods skip unless explicitly enabled with instrumentation arguments. Build and install matching app **and** test APKs before running them. Unit and normal touch regression checks remain separate.

- `serializationBenchmark`, `novaPerf=1`: alternating JSONObject/direct JSON rounds on the physical phone.
- `physicalTouchSamplingCapture`, `novaTouch=1`: 45-second capture of real touch-event timestamps after opening a controller. `novaUnbuffered=1` enables the candidate for comparison; omit it to measure buffered delivery. It records timing only, no coordinates. It fails rather than inventing a rate if physical samples are missing.
- `wifiProductionPipelineBenchmark`: requires the ephemeral host/pin/code produced by the isolated `serve` command. Use the runner below.
- `isolatedTransportFloorProbes`: raw pinned-TLS fixed-size binary echo and AES-GCM UDP echo. Requires the short-lived probe invitation. These omit production pairing, validation and input execution and therefore are **transport floors, not equivalent app implementations**. They are never installed as production connection methods.

Publish a receiver, then run a Wi-Fi case (replace address/device):

```powershell
dotnet publish benchmarks/Nova.InputBench -c Release -o .local/input-bench
python benchmarks/run-wifi.py --server .local/input-bench/Nova.InputBench.dll --host YOUR_WIFI_ADDRESS --device YOUR_ADB_DEVICE --label candidate --no-delay 1 --encoding direct
python benchmarks/run-wifi.py --server .local/input-bench/Nova.InputBench.dll --host YOUR_WIFI_ADDRESS --device YOUR_ADB_DEVICE --label stream --no-delay 1 --encoding direct --stream --count 10800 --load 2
```

The second case streams at a nominal 11 ms period for roughly two minutes, with two bounded CPU spin workers in the sink process. Actual sender intervals, queue peak, acknowledgment RTT and CPU/heap snapshots are reported. The runner checks movement count and final button release against the sink. A max of two workers is recommended for an interactive laptop; these are not an assertion of whole-system CPU saturation. Termination is scoped to the receiver process the runner created. Invitations stay under ignored artifacts and are removed after each run.

For controlled A/B tests, publish the baseline before editing, retain its binaries in `.local`, and alternate A/B/B/A. Do not compile other projects during timing comparisons. Preserve raw successful and failed logs. Do not treat empty UDP results, stale replies or failed assertions as successful performance measurements.

```powershell
python benchmarks/pointer-models.py
```

This last script compares **synthetic** traces for per-event rounding, fractional linear mapping, an exploratory adaptive gain, EMA and short-horizon prediction. The adaptive curve is not a calibrated libinput implementation, and these arithmetic tests establish neither human preference nor finger-to-screen latency.

Limits: no unsynchronized Android/Windows clock subtraction, no RTT/2 latency claim, no inferred wire-packet loss from TCP delivery, and no assumed equivalence between display refresh and touch sampling. Hardware finger-to-photon latency, game raw-input acceptance, controlled radio interference, power/thermal certification and multi-hour operation require additional measurement.
