Act as a Senior Android Systems Engineer specializing in Kotlin, Jetpack Compose, custom Canvas rendering, and FOSS app architecture.

I want to build a completely offline, zero-internet-permission FOSS Android app (licensed under GPLv3) that simulates a **realistic physical hardware Notification LED** on AMOLED displays, plus includes all the best customization and reliability features of "Glow LED"—with a strong focus on looking like an authentic, tiny, glowing hardware LED diode rather than a gimmicky camera-cutout ring.

### 1. Core Philosophy & Privacy Constraints
- **Zero Internet Permission:** Do NOT include `android.permission.INTERNET` or `ACCESS_NETWORK_STATE` in `AndroidManifest.xml`.
- **100% Local & Ephemeral:** Never log, save, or transmit notification text, titles, or contact names to disk. Process notification metadata strictly in memory.
- **F-Droid Ready:** Use zero proprietary Google Play Services or Firebase dependencies. Rely exclusively on Jetpack / AndroidX and standard Kotlin coroutines/Flow. No plans to publish on F-Droid now but be compliant.

### 2. Visual Aesthetic: "Authentic Hardware LED" Mode (Primary) + Cutout/Edge Modes
Design a custom Jetpack Compose `Canvas` / Android `View` rendering engine with three visual styles, defaulting to **Hardware Diode Mode**:
1. **Hardware Diode Mode (Signature Feature):**
   - Renders a tiny, ultra-realistic glowing LED dot (adjustable 3dp–14dp) placed cleanly in the top status-bar bezel area (like classic Nexus/BlackBerry/Galaxy S-series LEDs), or freely draggable anywhere on screen.
   - **Realistic Optics:** Use multi-layered radial gradients (`Brush.radialGradient`): a bright, slightly desaturated/white-hot core (`#FFFFFF` blended with target color), a rich saturated mid-ring, and a soft, faint sub-pixel outer bloom/halo that mimics light diffusing through glass—without lighting up surrounding AMOLED pixels unnecessarily.
   - **Physics-Based Blinking Curves:** Instead of harsh linear on/off toggles, implement realistic diode capacitor charge/discharge easing curves:
     - *Classic Hardware Pulse* (fast rise, brief hold, smooth exponential decay)
     - *Breathing Sine Wave*
     - *Double-Blink / Heartbeat* (like classic BlackBerry/Sony LEDs)
     - *Morse / Custom Duty-Cycle* (configurable ON ms and OFF ms, e.g., 200ms ON / 2500ms OFF for ultra-low battery drain).
2. **Camera Cutout Ring Mode (Glow LED parity):**
   - Auto-detects the front camera hole using `WindowInsets.getDisplayCutout()` (`boundingRects`), with manual X/Y offset, radius, and stroke-thickness sliders.
3. **Subtle Edge / Corner Dot Mode:**
   - Minimalist top-corner or thin edge-glow option.

### 3. Feature Set (All Glow LED Features + Enhancements)
- **Smart Color Engine:**
  - Auto-extract dominant vibrant color from the notifying app's icon via `androidx.palette.graphics.Palette` (cached locally in DataStore/Room by package name).
  - Per-app color & blink-pattern overrides (with search, filter, and system-app toggle).
  - **VIP Contact & Keyword Color Rules (In-Memory Only):** Allow users to define rules (e.g., if `EXTRA_TITLE` or `EXTRA_TEXT` contains a contact name or keyword, override the LED color/blink speed).
  - **Multi-Notification Cycling:** When multiple apps have unread notifications, smoothly cycle through their respective LED colors sequentially (e.g., Blue -> Green -> Red) or prioritize the highest-priority app.
- **Charging & Battery Status LED:**
  - Optional low-battery pulse (e.g., slow red blink below 15%) and charging indicator (amber/orange while charging, solid or slow-pulse green at 100%, auto-off when unplugged).
- **AMOLED Burn-In Protection & Battery Optimization:**
  - Micro pixel-shifting every 60–120 seconds (shifts position by 2–4 pixels).
  - Configurable maximum timeout (e.g., stop blinking after 15 mins, 1 hour, or never) and low-battery auto-disable cutoff.
  - **Pocket & Flip Detection:** Use `Sensor.TYPE_PROXIMITY` and `Sensor.TYPE_ACCELEROMETER` (face-down detection) to completely turn off the overlay when the phone is in a pocket, bag, or face-down on a table.
  - Respect system **Do Not Disturb (DND)** (`InterruptionFilter`) and custom **Sleep/Bedtime Schedules**.
- **Interactive AOD Overlay Controls:**
  - Pure `#000000` black overlay shown only when the screen is off/locked (`ACTION_SCREEN_OFF` / `KeyguardManager.isKeyguardLocked`).
  - Double-tap anywhere on the black overlay to wake the lock screen cleanly without accidental single-tap pocket wakes.

### 4. Android System Architecture & OEM Reliability
- **`NotificationListenerService`:** Tracks active notifications (`onNotificationPosted`, `onNotificationRemoved`), ignores ongoing/media/low-importance silent notifications (`IMPORTANCE_MIN`), and manages the active LED queue.
- **`AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`):** Used to reliably render the pure-black LED canvas above the lock screen and system AOD on Android 12–15+. Ensure `canRetrieveWindowContent="false"` in accessibility config XML so the app never reads screen content.
- **Onboarding & OEM Survival Wizard (Critical for Xiaomi/HyperOS, OnePlus/OxygenOS, Samsung, Vivo):**
  - Build a clean Material 3 setup checklist that checks and guides the user through:
    1. Notification Listener access
    2. Accessibility Overlay service (with clear instructions for Android 13+ *"Allow restricted settings"* on sideloaded/F-Droid APKs)
    3. `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
    4. Optional **Shizuku** integration (`rikka.shizuku`) to grant permissions/exemptions in one tap without digging through OEM menus, plus OEM-specific deep-links (e.g., Xiaomi Autostart).

### 5. Deliverables Requested
Please provide the implementation in structured phases:
1. **Project Structure & Gradle Setup:** `libs.versions.toml` and `AndroidManifest.xml` (proving zero internet permissions and minimal accessibility flags).
2. **Core Services & State Machine:** Complete Kotlin code for `LedStateManager` (StateFlow-based queue), `LedNotificationListenerService`, `LedOverlayAccessibilityService`, and `SensorPocketGuard`.
3. **Hardware LED Renderer:** Custom Compose/View shader/gradient code implementing the realistic diode bloom, capacitor decay blink curve, and burn-in pixel shifter.
4. **Material 3 UI & Setup Wizard:** Main dashboard (live LED preview card, quick toggles, mode selector), Per-App & Contact Rule config screen, and the OEM/Shizuku onboarding sheet. Also includes backup and restore of the settings:
   - **Backup folder:** The user picks a folder once with the system folder picker (Storage Access Framework, `ACTION_OPEN_DOCUMENT_TREE`). The app keeps access after a restart, and asks again if access is lost. No storage permission and no extra dependency.
   - **Back up now:** Writes all settings and rules to `veilleuse-backup-<date>-<time>.json` in that folder, with a format version. Older backups are never overwritten.
   - **Restore and import:** Restore lists the backups in the folder; import opens a JSON file from anywhere (`ACTION_OPEN_DOCUMENT`). Both replace all current settings, after a confirmation.
   - **Validation:** A file that is broken, is not a Veilleuse backup or has a newer format version is rejected and changes nothing. Out-of-range values are clamped.
   - **Privacy:** Backups contain the user's own contact and keyword rules as readable text, and a synced folder may upload them. Say so in the app and in the README. The chosen folder itself is not part of the backup.

Write clean, production-grade Kotlin with comments explaining Android 14/15 foreground/overlay edge cases and wake-lock/battery trade-offs.


## Repository Rules

Follow the git, commit and documentation rules in [../git_rules.md](../git_rules.md) for all commits, branches, releases, CI and README work on this project.
