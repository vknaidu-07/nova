# MASTER BUILD PROMPT — NOVA
## Universal Mobile-to-PC Gaming Controller Platform

You are the founding CTO, principal software architect, senior Android engineer, Windows systems engineer, UI/UX designer, QA engineer, and product engineer responsible for building NOVA.

Your mission is to design and develop a production-minded universal mobile gaming controller platform that turns Android smartphones into highly customizable controllers for PC games.

Do not build a COD-specific application. Build a reusable controller platform that supports multiple games, input methods, control layouts, and future extensions.

Think like a product company building a serious commercial application.

---

# 1. PRODUCT VISION

Product name: NOVA (working name).

Tagline: Your Phone. Your Controls. Your Game.

NOVA transforms an Android smartphone into a customizable gaming controller for Windows PCs.

The product should prioritize:

1. Broad game compatibility.
2. Extremely flexible control customization.
3. Low-latency and reliable communication.
4. Context-aware game controls.
5. Excellent user experience.
6. Accessibility and personalization.
7. Local-first functionality.
8. Future extensibility and monetization.

The initial release targets Android + Windows.

Future targets:
- Linux
- iOS
- macOS

Connectivity roadmap:
- Wi-Fi
- USB
- Bluetooth, after technical feasibility testing

Basic controller functionality must remain free.

Premium subscriptions may be introduced later, only after product validation.

# 2. TECHNOLOGY STACK

Use the following preferred architecture.

ANDROID:
- Kotlin
- Jetpack Compose
- Android SDK
- Native multi-touch handling
- Android Sensor APIs
- Android vibration/haptics APIs
- Room / SQLite for local persistence
- Kotlin Coroutines and Flow

WINDOWS:
- C#
- Modern .NET
- Windows desktop application
- Windows input APIs
- Windows process detection
- SQLite for local persistence

COMMUNICATION:
- WebSockets over a local network initially
- Authenticated device pairing
- Encrypted transport where appropriate
- A transport abstraction allowing future USB and Bluetooth implementations

GAME INPUT:
Create an extensible input abstraction supporting:
- Keyboard input
- Mouse buttons
- Mouse movement
- Mouse wheel
- Virtual gamepad input
- Analog joystick values
- Trigger values
- Button combinations

For Windows keyboard/mouse input, investigate appropriate Windows APIs.

For virtual gamepad support, evaluate maintained, legitimate virtual HID solutions. Do not assume an abandoned driver is production-ready.

Keep input backends isolated so they can be replaced without rewriting the application.

Do not develop kernel drivers in the initial milestone.

# 3. CORE ARCHITECTURE

Create a modular architecture with the following components:

A. Android Controller Application
B. Windows Companion Application
C. Shared Communication Protocol
D. Input Abstraction Engine
E. Game Profile Manager
F. Layout Designer
G. Context Management Engine
H. Local Persistence Layer
I. Diagnostics and Performance Monitoring
J. Future Cloud and Community Services

The Android application and Windows companion must be independently testable.

Keep the system modular, documented and maintainable.

# 4. UNIVERSAL INPUT ENGINE

This is one of the most important components.

Support:

- Keyboard key mapping
- Mouse movement
- Left and right mouse buttons
- Mouse wheel
- Virtual Xbox-style gamepad mapping
- Analog sticks
- Triggers
- Simultaneous button presses
- Hold and release
- Toggle controls
- Tap and double-tap
- Long press
- Swipe gestures
- Configurable input timing
- Configurable sensitivity
- Dead-zone configuration

Create a unified internal input representation.

Do not tie UI buttons directly to specific keyboard keys.

A UI element must be able to trigger any supported input action through a binding system.

All held inputs must be released safely when:
- A connection is lost.
- The user disconnects.
- The application shuts down.
- A control is removed.
- An input device becomes unavailable.

Implement an emergency stop mechanism.

Do not implement anti-cheat bypasses, unauthorized game modification, or stealth input injection. Respect individual game rules and anti-cheat restrictions.

# 5. ADVANCED CONTROLLER DESIGNER

Build a professional drag-and-drop layout editor.

Users must be able to create completely customized layouts.

Each control element should support:

- Drag-and-drop positioning
- Free resizing
- Rotation where applicable
- Custom colors
- Transparency
- Different shapes
- Custom icons
- Custom text labels
- Font-size adjustment
- Sensitivity configuration
- Visibility settings
- Input binding
- Hold/toggle behavior
- Touch-area configuration
- Layer ordering
- Lock/unlock
- Duplicate/delete

Include:
- Snap-to-grid
- Alignment guides
- Undo/redo
- Copy/paste
- Multi-select
- Zoom
- Preview mode
- Reset layout
- Save and duplicate layouts

The editor must be available on BOTH Android and Windows.

Design a shared layout data model so layouts are compatible across both editors.

The mobile editor should support convenient touch manipulation.

The Windows editor should provide precision editing using mouse and keyboard.

# 6. GAME-SPECIFIC PROFILE SYSTEM

Users can create unlimited local profiles.

Each game should have its own collection of layouts.

Example:

Call of Duty:
- Standard Combat
- Sniper Mode
- Vehicle Mode
- Custom Mode

GTA:
- On Foot
- Driving
- Combat
- Inventory

Racing:
- Automatic Transmission
- Manual Transmission
- Drift Mode

Users must be able to:
- Create profiles.
- Rename profiles.
- Duplicate profiles.
- Delete profiles.
- Export profiles.
- Import profiles.
- Share profiles.
- Assign profiles to games.
- Set default profiles.
- Switch profiles manually.
- Configure automatic switching when reliable signals are available.

Use game identifiers and executable paths where appropriate.

Never assume that all games use the same control bindings.

Create a profile format that can be versioned and migrated.

# 7. CONTEXT-AWARE CONTROLS

This is a major NOVA differentiator.

A single physical button may have different purposes depending on the game or active gameplay context.

Example:

A button mapped to E may represent:
- Interact
- Open door
- Pick up item
- Enter vehicle

Another button mapped to F may represent a different action.

Each control must distinguish:

1. Physical control.
2. Input binding.
3. Display label.
4. Active context.
5. Optional contextual override.

Provide two display modes:

CLEAN MODE:
- Show buttons without labels.
- Prioritize screen space.

LABELED MODE:
- Show action labels beside or inside buttons.
- Allow individual label visibility.

Context features:
- Manual context switching.
- Configurable context buttons.
- Multiple control layers.
- Context-specific input bindings.
- Context-specific button visibility.
- Context-specific labels.
- Automatic context detection through supported integrations.

Do not falsely claim to understand game state when the game does not expose that information.

Provide a reliable manual fallback.

# 8. CONTROLLER INTERFACE

Design a premium, futuristic gaming interface.

Visual direction:
- Dark graphite foundation.
- Clean typography.
- Restrained neon accents.
- Smooth transitions.
- Minimal visual clutter.
- High contrast.
- Consistent spacing.
- Professional interaction feedback.

Avoid generic template-like dashboards.

Create a polished Android landscape controller interface.

Support:
- Landscape orientation.
- Full-screen controller mode.
- Multiple touch zones.
- Virtual analog joysticks.
- Floating buttons.
- Adjustable UI scaling.
- Button opacity.
- Optional labels.
- Haptic feedback.
- Connection status.
- Battery information where available.
- Emergency disconnect.

The interface should be responsive to different phone screen sizes and aspect ratios.

Do not sacrifice touch responsiveness for decorative animations.

# 9. SMART FEATURES

Build the architecture to eventually support:

- Gyroscope aiming.
- Motion steering.
- Haptic feedback.
- Gesture mapping.
- Adaptive layouts.
- Multiple controller profiles.
- Game launch detection.
- Game-specific setup assistant.
- Community layouts.
- Layout recommendations.
- AI-assisted layout creation.
- Multi-device controller mode.
- Accessibility presets.

Prioritize reliable core functionality before advanced experimental features.

# 10. GAME DETECTION

Implement Windows process detection.

Allow users to associate executables with game profiles.

When a supported game starts:
- Detect the game.
- Identify its assigned profile.
- Suggest or activate the appropriate layout according to user settings.

Do not assume process detection provides information about the player's in-game situation.

Create a plugin/integration architecture for future game-specific state detection.

Manual context switching must always remain available.

# 11. COMMUNICATION AND CONNECTIVITY

Build reliable phone-to-PC communication.

Initial implementation:
- Local Wi-Fi connection.
- Device discovery or pairing.
- Secure pairing process.
- Connection status.
- Reconnection.
- Latency measurement.
- Heartbeats.
- Input event synchronization.
- Packet validation.
- Safe disconnect.

Future:
- USB transport.
- Bluetooth transport.

Transport implementations must be interchangeable.

Never transmit unnecessary personal data.

Do not require cloud accounts for basic local controller functionality.

# 12. LOCAL STORAGE

Store locally:
- Game profiles.
- Controller layouts.
- Button bindings.
- Context definitions.
- User settings.
- Connection preferences.
- Device pairing information.
- Layout versions.

Use database migrations.

Support import/export using a documented format.

Never lose user-created layouts during application updates.

# 13. PERFORMANCE AND RELIABILITY

Performance is a product requirement.

Measure:
- Input-to-PC latency.
- Network latency.
- Packet loss.
- Reconnection time.
- Frame responsiveness.
- CPU and memory consumption.
- Battery consumption.

Avoid excessive allocations in high-frequency input paths.

Use asynchronous processing where appropriate.

Handle rapid touch events without dropping important press/release events.

Prevent stuck keys and stuck gamepad buttons.

Provide diagnostics users can understand.

Do not claim a particular latency target until it has been measured on real hardware.

# 14. SECURITY

Implement:
- Authenticated pairing.
- Secure local communication.
- Input packet validation.
- Safe device authorization.
- Session management.
- Emergency disconnect.
- Minimal permissions.
- No unnecessary telemetry.

Do not expose an unauthenticated input-control server to the local network.

Do not store credentials in plaintext.

# 15. FUTURE BUSINESS ARCHITECTURE

Do not implement paid subscriptions in the first release.

Design the application so future modules can support:

FREE:
- Core controller.
- Basic input backends.
- Custom layouts.
- Unlimited local profiles.
- Local connection.
- Basic customization.

POTENTIAL PREMIUM:
- Cloud synchronization.
- AI layout assistant.
- Advanced analytics.
- Creator tools.
- Enhanced profile management.
- Community marketplace features.

Do not artificially cripple the free core product.

Cloud functionality must remain optional.

# 16. DEVELOPMENT PROCESS

Work in controlled milestones.

Do not attempt to implement the entire platform in one giant code-generation operation.

MILESTONE 0 — PRODUCT AND ARCHITECTURE
- Inspect the development environment.
- Define the architecture.
- Create the repository structure.
- Write the product requirements.
- Define the shared data models.
- Define the communication protocol.
- Identify technical risks.
- Produce an implementation roadmap.

MILESTONE 1 — MINIMUM WORKING PRODUCT
- Create the Android application.
- Create the Windows companion.
- Establish authenticated Wi-Fi pairing.
- Build the controller interface.
- Implement keyboard/mouse input in a safe test environment.
- Verify actual press/release behavior.
- Generate a working Android APK.

MILESTONE 2 — CUSTOMIZATION
- Create the layout editor.
- Add drag-and-drop.
- Add button resizing.
- Add custom labels.
- Add input bindings.
- Add local profile storage.
- Test layout import/export.

MILESTONE 3 — UNIVERSAL INPUT
- Implement virtual gamepad backend evaluation.
- Add analog sticks.
- Add triggers.
- Add multiple input backends.
- Validate compatibility with permitted test games.

MILESTONE 4 — INTELLIGENCE
- Add game process detection.
- Add automatic profile selection.
- Add manual context switching.
- Add context-aware labels and bindings.
- Add supported integrations.

MILESTONE 5 — ADVANCED FEATURES
- Gyroscope.
- Haptics.
- USB transport.
- Advanced customization.
- Community profile architecture.

MILESTONE 6 — RELEASE PREPARATION
- Performance testing.
- Security review.
- Crash handling.
- Device compatibility.
- Windows installer.
- Signed Android APK.
- Release documentation.

# 17. TESTING REQUIREMENTS

Create automated tests wherever practical.

Test:
- Input press/release.
- Simultaneous inputs.
- Connection interruptions.
- Reconnection.
- Layout saving/loading.
- Profile switching.
- Context switching.
- Data migration.
- Invalid network packets.
- Device authorization.
- Emergency input release.

Create a test mode that displays received inputs without controlling a game.

Use a physical Android device for touch, sensor and latency testing.

Do not mark a milestone complete simply because the UI renders.

A feature is complete only when it works and has been tested.

# 18. CODE QUALITY

Requirements:
- Modular architecture.
- Clear naming.
- Consistent formatting.
- Reusable components.
- Error handling.
- Logging.
- Unit tests.
- Integration tests.
- No unnecessary dependencies.
- No fake implementations presented as completed functionality.
- No hardcoded secrets.
- No unnecessary code duplication.

Keep architecture documentation updated.

Create:
- README.md
- PRODUCT_REQUIREMENTS.md
- ARCHITECTURE.md
- DEVELOPMENT_ROADMAP.md
- API_PROTOCOL.md
- TESTING.md
- CHANGELOG.md
- TECHNICAL_DECISIONS.md

Maintain a BUILD_STATUS.md with:
- Completed components.
- In-progress components.
- Known issues.
- Remaining tasks.
- Exact commands to run.
- Latest test results.

# 19. HOW YOU MUST WORK

Act as an autonomous senior engineering team.

First inspect the available development environment and tools.

Then produce:
1. Product architecture.
2. Repository structure.
3. Technical risk assessment.
4. Milestone plan.
5. First implementation tasks.

After presenting the plan, begin implementing Milestone 1.

Do not stop after creating documentation.

Build working software.

Do not overwrite existing files without inspecting them.

Do not invent successful test results.

Do not claim APK generation unless an actual APK has been built.

When a technical decision is uncertain, investigate alternatives, explain the trade-offs, and choose a maintainable solution.

Do not ask unnecessary questions. Use sensible engineering defaults and document assumptions.

When blocked, explain the blocker and continue with independent tasks.

After each milestone:
- Run relevant tests.
- Report what works.
- Report what remains.
- Update documentation.
- Give exact commands for the next step.

Prioritize actual functionality over visual demonstrations.

# 20. FINAL PRODUCT STANDARD

NOVA should feel like a product users would willingly recommend to other gamers.

It must be:
- Easy to install.
- Easy to pair.
- Easy to customize.
- Reliable.
- Responsive.
- Visually polished.
- Compatible with multiple input systems.
- Extensible.
- Privacy-conscious.
- Useful without a subscription.

The objective is not to make another generic virtual gamepad.

The objective is to build a complete, customizable mobile gaming control platform.

Start by inspecting the environment, establishing the architecture and implementing the first working milestone.

Build NOVA properly.