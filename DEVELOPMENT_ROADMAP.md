# Construction plan

1. Core ownership and contracts. Test disarming, duplicate events, shared bindings, remapping, cancellation, parser limits. Exit: core checks pass.
2. Secure host and desktop shell. Ephemeral certificate pin, expiring pairing, PC approval, one session, watchdog, emergency stop. Exit: real TLS integration checks pass.
3. Android landscape controller. Pin validation, pairing fields, multi-touch buttons, touchpad, lifecycle disconnect. Exit: debug APK builds and domain checks pass; physical checks separately recorded.
4. Profiles and customization. Versioned shared layouts, persistence, import/export, editors and context switching. Exit: round-trip and migration checks pass.
5. Release preparation and extensions. Hardware/security/compatibility checks, installers and signing; evaluate gamepad, USB, sensors and advanced editors. Exit: release checklist fully verified.

Dependencies: 1 → 2 → 3; shared layout contracts precede editors. Keep implementation sequential until a concrete independent workstream warrants delegation. Rollback: keep each stage separable; never overwrite user layouts during format changes.
