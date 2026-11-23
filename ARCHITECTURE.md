# NOVA architecture

Android Compose controller → pinned TLS WebSocket → Windows ASP.NET Core host → validated session → input ownership engine → replaceable SendInput backend.

Windows uses a WinForms shell on .NET 10. Android uses Kotlin/Compose, OkHttp, and structured coroutines. Pure input/protocol/profile logic lives in Nova.Core and the Android domain package. No cloud services or accounts.

Each host launch creates an in-memory TLS certificate. The PC displays its SHA-256 certificate fingerprint and a short-lived pairing code. The phone must pin that exact certificate before sending the code. The PC approves the request locally. One active session, initially disarmed. No persistent pairing credentials in the first slice; pair again after restarting the companion.

Keyboard and mouse input use documented SendInput. No driver install. Virtual gamepad support requires a separate maintained-driver evaluation. Process detection identifies executables, never gameplay context.

Risks: no Android device initially available; toolchains must be downloaded; LAN/firewall behavior and game input compatibility require target testing. Synthetic tests cannot establish hardware latency, game compatibility, or release readiness.
