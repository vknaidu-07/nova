# NOVA protocol v1

TLS WebSocket `/controller`, maximum UTF-8 text message 4096 bytes, maximum JSON depth 8. Binary frames, invalid JSON, duplicate properties, unsupported versions, invalid ranges, stale sessions, non-increasing sequence numbers and unknown types terminate the session. Maximum 1000 messages/second per session. TCP is ordered; input transitions are never silently discarded.

First client message: `{"v":1,"type":"pair","code":"12345678","name":"My phone"}`. Code expires after 120 seconds; five bad attempts invalidate it. PC explicitly approves a matching request. Host returns `{"v":1,"type":"welcome","session":"random GUID"}`. Every session starts disarmed. PC must arm input separately.

Subsequent messages include `v:1`, `seq` (positive, strictly increasing, <= 2^53-1), `session`, `type`. Types:

- `press`: `control` (1–64 chars), `action` (`key:8` through `key:254`, `mouse:left/right/middle`).
- `release`: `control`. Releases the action captured on press.
- `move`: integral `dx`, `dy` in -2000..2000.
- `scroll`: integral `amount` in -1200..1200, Windows wheel units (120 = one detent).
- `reset`: release all held controls, retain arming state.
- `heartbeat`: host replies `{"v":1,"type":"pong","seq":N,"armed":false}`. Client measures RTT locally and displays the host arming state; propagation takes up to the next heartbeat (about one second).

Phone sends heartbeat every second. Five seconds without a valid application message closes the connection and disarms/releases all input. Invalid messages do not renew liveness. On overload or send failure the client aborts and host watchdog releases. No cross-session replay. One active connection; four pending handshake slots maximum; five-second initial message deadline; 30-second approval deadline.

Trust: PC displays the SHA-256 hash of its persistent, current-user DPAPI-protected DER certificate. Phone pins exactly that certificate for the entered host, validates its validity dates, and never falls back to a trust-all connection. Optional remembered credentials allow reconnection after companion restart; see the additive handshake below. The certificate pin is imported by scanning the QR on the trusted PC display or pasting its single invitation; it is never obtained from unauthenticated discovery.


## QR invitation (preview 0.2)

A local QR contains JSON with `type: "nova-pair"`, `v: 1`, `host: "address:port"`, `pin` (64 uppercase SHA-256 hex characters), `code` (eight digits), and `expires` (Unix seconds). It is a short-lived credential: never commit, log, or publish a real invitation. The Android parser limits length/depth, validates the endpoint without userinfo/path/query/fragment injection, checks expiry, and passes the exact pin to the existing TLS verification. The host still enforces single use, five-attempt limit and explicit PC approval. The QR disappears when consumed/expired; refreshing rotates the invitation. QR contents and codes are not saved to preferences.

## Additive layout fields (preview 0.2)

Profile version remains 1. Controls optionally include `shape` (`rounded` default, `circle`) and `kind` (`button` default, `moveStick`, `lookStick`, `trackpad`). Both current apps preserve and validate these fields; older layout files default correctly. Use 0.2 or newer on both devices for these controls; older apps cannot implement the new kinds.

Movement stick produces independently owned WASD transitions with a radial 20% dead zone and diagonal input. Look stick emits relative mouse deltas while deflected. Trackpad emits relative deltas on drag. L3/R3 are separate buttons on the touchscreen. Circle rendering and hit testing use the same physical radius across aspect ratios. These fields do not introduce a native gamepad wire protocol or analog trigger output.

## Remembered handshake (0.3.0-beta.5)

Original `pair` remains compatible. An updated client may add `remember:true` and `clientId` (32 lowercase GUID hex characters). After the same code and PC approval checks, welcome may add `pcName`, `credentialId` (32 lowercase GUID hex) and `token` (64 random hex). Only a successful pinned welcome is saved. Non-remembered/legacy pairings receive null credential fields and continue normally.

A remembered client sends `v:1,type:"resume",name,clientId,credentialId,token` as the first message over the previously pinned TLS connection. The host checks a constant-time hash match, the stored client ID and its reconnect permission. It then issues a fresh welcome/session with input disarmed. It never restores the previous sequence or armed state. Denial uses `v:1,type:"reconnect-denied",reason:"paused"|"pair-again"` and closes the connection. Credentials never appear in normal status logs or input packets.

LAN UDP 47778: bounded JSON request `v:1,type:"nova-discover",pin,nonce` (fresh 32-hex nonce) receives `v:1,type:"nova-found",pin,nonce,port` only for a matching saved pin. Replies merely locate a TLS endpoint; they cannot enroll a new identity. Input packet v1 and the existing encrypted WebSocket endpoint are unchanged.
