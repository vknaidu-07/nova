# Input safety evidence

RED checkpoint: 728ee3a, eight executed checks failed with NotImplementedException. An earlier unused-parameter build warning was fixed before recording RED; that build error is not counted as test evidence.

GREEN checkpoint: 71b0311, the same eight checks passed after implementing per-control/per-action ownership and explicit release/disarm behavior.

The suite subsequently expanded to 37 passing checks. TLS tests initially failed because Schannel could not use ephemeral keys; importing a temporary OS-backed key fixed real handshakes, with wrong-pin rejection still verified. A later regression check proves emergency stop cancels pending pairing approval. Native Android tests separately cover touch ownership/cancellation and the observed canvas clipping defect.

Coverage and target evidence are in TESTING.md. No game compatibility, sensor, signing, battery, or universal latency claims follow from these tests.
