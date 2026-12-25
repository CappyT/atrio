# Proposal

## Why

An owner who removes Handheld Settings loses screens that Atrio does not have. This change is phase 8 of `docs/roadmap.md`: Parity. After it, the removal costs nothing that the Retroid Pocket 6 really offered.

## What Changes

- An editor for the Smart fan curve.
- The buttons M1, M2 and Back get their mapping from the Device Page.
- Dead zones for the sticks and the triggers, and a row that opens the calibration screen of the factory test.
- A mouse mode: the left stick moves a pointer.
- The gyroscope as a stick.
- Switches: vibration strength, swap file, charge power, network speed in the status bar, forced landscape, screen always on.
- A section for the TV: the resolution, the sound, the internal screen, no standby, and the landscape while a display is connected.
- Switches: OLED Ultra Black, the home bar, the smart fan while charging, the sticks off, the limit of cached apps, the music at startup.
- An equalizer. Handheld Settings has the code, but it never runs on this console. The owner asked for it when it works for games.

Out of scope, decided by the owner: the remap of external controllers and the takeover mode.

Out of scope, because they are not for the owner of a console: the factory tests, the log copy, the Google registration, the SELinux switch, the whitelist of the framework.

## Capabilities

### New Capabilities

- `vendor-parity`: the functions above, and when each one applies.

### Modified Capabilities

- `touch-schemes`: the mouse mode goes before the scheme of the app.

## Impact

- New permission `MODIFY_AUDIO_SETTINGS`, for the equalizer.
- One key of System UI in `Settings.Global`: `hide_nav_bar`.
- New keys of Atrio in `Settings.System`, listed in `design.md`.
- The guard at 90 C and the watchdog also read the GPU.
- With Handheld Settings installed, the rows that need the driver of Atrio do not show.
