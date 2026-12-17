# Proposal

## Why

The owner sets the fan, the performance mode, the stick LEDs and the charge limit in two vendor places today: the Quick Settings tiles of the System UI, and the Handheld Settings app. Both break the look of the Hub, and neither fits a gamepad well. This change is phase 2 of `docs/roadmap.md`: the Hub gets its own Device Panel and Device Page, so the owner sets each Device Function without leaving the Hub.

## What Changes

- A Device Panel: a compact panel at the right side of the home screen and of the Library. It sets the performance mode, the fan mode, the brightness and the volume, and it has tiles for the stick LEDs, the refresh rate and the charge limit. It shows the temperature, the fan speed and the power draw.
- A Device Page: a page with a side menu that holds every Device Function of this phase, in sections: performance, fan, lights, battery, controller, screen, commands.
- Command Tiles: tiles that run a shell command of the owner as root. The owner creates, edits and removes them on the Device Page, and runs them from the Device Panel.
- The Device button of the home screen opens the Device Panel. It no longer opens the vendor Handheld Settings.
- The Hub writes the vendor settings keys through the Root Helper. The vendor apps stay installed and enabled: Handheld Settings and the System UI still apply each value to the hardware.
- The Root Helper client runs a command of any length, through a script file.
- The owner session of phase 1 moves here: the owner presses each button of the controller, and the key map follows what the session measures.

Out of scope:

- The Overlay over a running app: phase 3. The Device Panel is built so that the Overlay can show it.
- App Profiles: phase 4.
- The curve of the Smart fan mode and the fan behaviour while the device charges: phase 6. They are preferences inside the vendor app, not settings keys. Until then, one row opens the vendor curve screen.
- Dead zones, stick calibration and button remap: they stay in the vendor screens, and one row opens them.
- Tuning of CPU and GPU limits: phase 7.
- No Vendor App is disabled in this phase.

## Capabilities

### New Capabilities

- `device-functions`: which Device Functions the Hub sets, how it applies a value, how it shows a value that another writer changed, and what it does when a write fails.
- `device-panel`: the compact panel: how it opens and closes, what it holds, and how the gamepad and touch drive it.
- `device-page`: the page with every Device Function of this phase, by section.
- `command-tiles`: how the owner creates, edits, removes and runs a Command Tile, and how the Hub shows the result of a run.

### Modified Capabilities

- `home-screen`: the Device button opens the Device Panel.
- `root-helper`: a command of any length runs through a script file.
- `gamepad-navigation`: the key map follows the measured codes of each controller style.

## Impact

- New code in the app: the packages for the Device Panel, the Device Page, the Command Tiles and the writes of the Device Functions. The `device` package gains the writes next to the reads of phase 1.
- The Hub gives itself one Android permission through the Root Helper: the permission to write system settings, for the brightness.
- On the device: the Hub changes vendor settings and one system property when the owner uses the panel. Each value stays reachable from the vendor screens.
- A Command Tile runs the text that the owner wrote, as root, with no check. ADR 0001 accepts this.
