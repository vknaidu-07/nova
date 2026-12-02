# Remembered PC reconnection

## Native Xbox private preview — December 2, 2026

The updated private receiver keeps the PC-selected output when the same authenticated remembered phone resumes that running receiver. Xbox stays selected through background/network reconnects, including when its provider is temporarily unavailable; input is always paused and held controls are released. It does not automatically re-arm. Another phone, fresh pairing, incompatible client or PC restart starts in keyboard/mouse. An explicit PC change back to keyboard/mouse remains selected. This is an in-memory choice scoped to the receiver and phone, not a credential or saved-input grant.

The phone keeps its native pad screen while reconnecting or after STOP, with disconnected/provider/input status displayed. STOP still suppresses retries until requested; Forget PC or pairing a new PC clears the selection. If Xbox support stops, the PC page now preserves a predefined failure reason for queue backlog, acknowledgment timeout or helper connection loss. Restart Xbox support there, then explicitly enable input. No watchdog, trust validation or emergency stop was weakened. Public beta 6 is unchanged; this receiver/phone pair must be updated together from the private preview.

## Remembered pairing baseline

Beta 5 adds an optional remembered pairing. Scan a QR once with Remember this PC enabled and approve it on PC. That approval issues a random 256-bit credential over pinned TLS. Windows stores only its hash, device ID and name, encrypted with current-user DPAPI; the private PC certificate is separately protected by DPAPI. Android encrypts its saved credential with an AES-GCM key in Android Keystore. Backups remain disabled.

Opening both apps on the same Wi-Fi reconnects the last remembered PC. Returning from the background also reconnects. Network failures retry at 1/2/4/8/15-second intervals, capped at 15 seconds, only while foregrounded. A fresh session ID and sequence start are used every time. Input is always disarmed on connection; a previously held button/gyro direction is not restored.

Local UDP discovery on port 47778 asks only for the already saved certificate fingerprint with a fresh nonce. Replies contain address/port information, no credentials. The endpoint must still complete TLS with the saved pin before the credential is sent. Bounded messages/rate/candidates/timeouts limit discovery work. Discovery is an optional locator, never a trust source. TCP 47777 remains the encrypted input transport. Private-network firewall/AP isolation or blocked broadcasts can prevent address discovery; reconnect at the cached address or scan the new QR.

PC Stop input / Ctrl+Alt+F12 pauses reconnect authorization in memory and releases input. Choose Allow reconnect on PC and Reconnect on the phone to resume after a denial. Phone STOP suppresses automatic retries until Reconnect is chosen (or a fresh app launch). Backgrounding closes the session; no background control is enabled. Opening the pairing screen pauses automatic attempts while the user scans/pastes another invitation.

Forget PC removes the phone's saved credential. Forget remembered phones on PC revokes all saved phone credentials and the active session. The next connection needs QR + approval. If the protected PC identity is unreadable/expired, the host fails closed; Connection exposes Reset saved connections, which requires confirmation and changes the identity without deleting layouts. A moved/reinstalled Windows user profile or Android Keystore loss may require pairing again. The certificate currently lasts two years, after which an explicit reset/re-pair is required.

The normal touch encoder, ordered input packets, low-latency socket, relative mouse dispatch, five-second watchdog and emergency release path retain their existing behavior. Storage/crypto/discovery run during connection establishment, outside the established input loop.

## Beta 6 validation (2026-12-01)

49 C# core/storage/TLS/discovery/update checks, 53 Android JVM checks, three Windows DPAPI checks and 22 on-device tests passed. Physical Samsung tests: pair once with remember enabled; restart the companion completely and reconnect automatically; leave and return to the phone app; PC STOP produces the explicit paused reason; Allow reconnect + Reconnect resumes in diagnostic mode. Windows native Connection/Updates screens were checked through accessibility actions, with input off.

CI exposed that immediately aborting after a denial could reset TCP before its message arrived. Beta 6 sends a bounded close handshake; the test acknowledges closure and waits for the exclusive connection slot to be released. Published beta 5 versioned binaries remain retained; beta 6 has new filenames rather than overwriting them.
