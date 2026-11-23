# NOVA protocol v1

TLS WebSocket `/controller`, maximum UTF-8 text message 4096 bytes, maximum JSON depth 8. Binary frames, invalid JSON, duplicate properties, unsupported versions, invalid ranges, stale sessions, non-increasing sequence numbers and unknown types terminate the session. Maximum 1000 messages/second per session. TCP is ordered; input transitions are never silently discarded.

First client message: `{"v":1,"type":"pair","code":"12345678","name":"My phone"}`. Code expires after 120 seconds; five bad attempts invalidate it. PC explicitly approves a matching request. Host returns `{"v":1,"type":"welcome","session":"random GUID"}`. Every session starts disarmed. PC must arm input separately.

Subsequent messages include `v:1`, `seq` (positive, strictly increasing, <= 2^53-1), `session`, `type`. Types:

- `press`: `control` (1–64 chars), `action` (`key:8` through `key:254`, `mouse:left/right/middle`).
- `release`: `control`. Releases the action captured on press.
- `move`: integral `dx`, `dy` in -2000..2000.
- `scroll`: integral `amount` in -1200..1200, Windows wheel units (120 = one detent).
- `reset`: release all held controls, retain arming state.
- `heartbeat`: host replies `{"v":1,"type":"pong","seq":N}`. Client measures RTT locally.

Phone sends heartbeat every second. Five seconds without a valid application message closes the connection and disarms/releases all input. Invalid messages do not renew liveness. On overload or send failure the client aborts and host watchdog releases. No cross-session replay. One active connection; four pending handshake slots maximum; five-second initial message deadline; 30-second approval deadline.

Trust: PC displays the SHA-256 hash of its ephemeral DER certificate. Phone pins exactly that certificate for the entered host, validates its validity dates, and never falls back to a trust-all connection. No persistent pairing secrets; pair after companion restart. Fingerprint must be copied from the trusted PC display, not from network discovery.
