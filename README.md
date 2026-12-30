# Veilleuse

A realistic notification LED for AMOLED Android displays. Veilleuse draws a small, glowing hardware-style LED diode, not a camera-cutout ring, and includes the customization and reliability features expected from a notification light app.

> **Status:** Early development. The features below are implemented but not yet tested on many devices. The specification is in [led.md](led.md).

## Features

**Visual modes**
- **Hardware diode (default):** a small glowing LED (3–14 dp) in the status bar or freely placed on screen, with radial-gradient bloom that avoids lighting surrounding AMOLED pixels.
- **Camera cutout ring:** a ring around the front camera hole. Its place comes from the display and can be adjusted while the light shows live around the camera: shape (circle, pill or notch), width, height, distance and thickness, and its position in steps of one pixel.
- **Edge or corner dot:** a minimal top-corner or edge glow, or a line around the whole screen.

**Blink patterns**
- Classic hardware pulse, breathing sine, double-blink heartbeat, and custom duty cycle (for example, 200 ms on and 2500 ms off for low battery drain).
- Steady, spinner, twin orbit, sparkle and rainbow. The moving ones run along the camera ring or around the screen.
- Up to five more colors for every pattern except the rainbow, for example green chased by red and blue. The app's own color always comes first. The diode, the top glow and the corner dot change color with every blink instead.

**Colors and rules**
- Colors extracted from each app's icon, with per-app color and pattern overrides.
- Contact and keyword rules, matched against notifications in memory only.
- Several unread apps at once, each on its own part of the camera ring or the line around the screen. They can also take turns, as they always do with the other lights, or only the most important one shows.
- Optional low-battery and charging indicators, and rings that fill up with the battery level or a download.
- Optionally also above your apps while you use the phone, and again for a moment when you pick it up.

**Messages on the dark screen (optional)**
- The icons of the waiting apps below the camera.
- Tap an icon to read the message, reply or mark it as read. This is off by default, because it also works while the phone is locked. Replying always needs the phone to be unlocked.

**Battery and burn-in protection**
- Pixel shifting to reduce AMOLED burn-in, and optionally a new random place for the diode every minute while the screen is dark.
- Maximum blink timeouts and a low-battery auto-disable.
- Pocket and face-down detection, Do Not Disturb support and bedtime schedules.
- Pure black overlay on the lock screen and AOD, with double-tap to wake.

**Setup**
- An event log that explains why the light did or didn't come on. It contains app names but no messages, and stays in memory.
- A guided checklist for notification access, accessibility overlay, turning the screen on, battery optimization exemption, and OEM-specific settings.
- A test button that shows the light at once, in its real place above the app. Any change to the look shows it as well. If the phone is locked during the test, the light also shows on the dark screen.

**App theme and icon**
- OLED black (default), dark, light, or following the system. The light itself is always shown on pure black.
- Five launcher icons to choose from, all with support for themed icons.

**Backup**
- Saves all settings and rules as a JSON file in a folder you choose. Older backups are kept.
- Restores a backup from that folder, or imports one from anywhere. Broken or foreign files change nothing.

## Privacy

- No `INTERNET` or `ACCESS_NETWORK_STATE` permission is declared.
- Notification text, titles and contact names are never logged, saved or transmitted. They are processed in memory only. If you switch on reading messages on the dark screen, a message is read when you tap its icon and forgotten when it closes.
- The contact and keyword rules you type yourself are saved on the device, so that they survive a restart.
- Backups contain those rules, including contact names, as readable text. If the backup folder is synced, for example with a cloud service, they are uploaded with it.
- The accessibility service cannot read screen content (`canRetrieveWindowContent="false"`).
- No Google Play Services or Firebase dependencies.

## Requirements

- An Android device with notification access and accessibility overlay permission. On Android 14 and later, also allow "Turn screen on" if the light doesn't appear.
- Minimum Android version: Android 13.
- Target Android version: Android 17, with overlay and foreground service behavior designed for Android 13+.

## Building

Builds run in CI/CD (for example, GitHub Actions) for reproducible results. Do not build locally as part of the normal workflow.

## Contributing

Follow the commit, branch and release rules in [../git_rules.md](../git_rules.md). Commits use Conventional Commits.

## Credits

The moving patterns and the split ring are modelled on [Glow LED](https://github.com/ankitchanki/LED) (MIT License).

## License

Licensed under the GNU General Public License v3.0. See [LICENSE](LICENSE).

---

Disclaimer: AI-assisted tools were used during the development and documentation of this project.
