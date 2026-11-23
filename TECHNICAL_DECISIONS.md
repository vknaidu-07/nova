# Technical decisions

- WinForms plus ASP.NET Core on .NET 10: a native Windows shell and supported TLS/WebSocket implementation without a browser server UI.
- Kotlin/Compose with a native View for controller pointer processing: stable pointer IDs and a small high-frequency drawing/input path. Canvas explicitly clips to its own bounds.
- Certificate pinning establishes PC identity from the trusted PC display. Each launch gets a new identity; no permanent pairing credentials yet. Windows Schannel needs an OS-backed key container, so the generated PFX is imported without PersistKeySet and its temporary byte buffer is cleared. The certificate is disposed at shutdown.
- SQLite stores validated versioned profile JSON on both platforms. Imports and transfers create new IDs to preserve layouts. Database version 1 creates the initial schema; future versions must supply explicit migrations without destructive fallback.
- Keyboard/mouse only initially. SendInput is subject to Windows privilege and game restrictions. Gamepad drivers, kernel development, stealth injection, and anti-cheat bypasses are excluded from the current backend.
- Manual contexts remain reliable without claiming gameplay-state detection. Profile executable fields reserve process association, not automatic in-game understanding.
- Official references used: https://learn.microsoft.com/windows/win32/api/winuser/nf-winuser-sendinput ; https://developer.android.com/build/releases/agp-8-9-0-release-notes ; https://learn.microsoft.com/dotnet/api/system.security.cryptography.x509certificates.x509certificateloader.loadpkcs12 .
