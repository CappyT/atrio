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
- An equalizer. Handheld Settings has the code, but it never runs on this console. The owner asked for it when it works for games.

Out of scope, decided by the owner on 2026-12-23: the remap of external controllers, and the resolution and audio of the video output.

Out of scope, because they are not for the owner of a console: the factory tests, the log copy, the Google registration, the SELinux switch, the boot music, the whitelist of the framework.

## Capabilities

### New Capabilities

- `vendor-parity`: the functions above, and when each one applies.

### Modified Capabilities

- None. The rows are new, and the rows that open a vendor screen keep their rule.

## Impact

- New permission `MODIFY_AUDIO_SETTINGS`, for the equalizer.
- New keys of Atrio in `Settings.System`: `atrio_fan_curve`, `atrio_mouse`, `atrio_gyro`, `atrio_equalizer`, `atrio_keep_awake`.
- With Handheld Settings installed, the rows that need the driver of Atrio do not show.
