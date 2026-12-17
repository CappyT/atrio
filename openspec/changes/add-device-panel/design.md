# Design

## Context

This change is phase 2 of `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. Paths in this file start at the repository root.

- Phase 1 is the base: one activity, the page stack, the `Hub` object, the Root Helper client, the device readings, the design system and the input actions. Its design is `openspec/changes/add-home-hub/design.md`. This file names only what changes or is new.
- The Hub is the home app of the owner. Every check on the device starts and ends with the release build of `main`, the home role with Atrio and each device setting at its first value. `CLAUDE.md` holds the rule.
- The vendor mechanism of each Device Function is in `docs/device/handheld-settings.md` and `docs/device/system-ui.md`. The measured write paths are in the section "Write paths" of `docs/device/device-facts.md`, and the measured limits of the Root Helper in `docs/device/root-helper.md`.
- The approved renders are `docs/design/screens/3-device-panel.png` and `docs/design/screens/4-device-page.png`, with their sizes in `docs/design/README.md`.
- Handheld Settings and the System UI stay enabled. They apply each settings key to the hardware. The Hub writes the keys and never writes a hardware node.

## Goals / Non-Goals

**Goals:**

- One place in the code for each Device Function: its key, its values, its write command and its read.
- A Device Panel that does not depend on the activity or on the `Hub` class, so phase 3 can draw it over a running app.
- A screen that always shows the value of the device, also after a failed write and after a change by a vendor screen.
- No work while no surface with Device Functions is in front.

**Non-Goals:**

- A write to a sysfs node, a fan loop or a boot service: phase 6.
- An editor for the Smart fan curve, the dead zones, the calibration or the key mapping: rows open the vendor screens.
- The controller style "Disconnect". It removes the built-in gamepad, and the Hub is driven by it. The vendor screens keep it.
- An undo of a Command Tile, or a check of its command.

## Decisions

### Packages

The module and the import test of phase 1 stay. The table gains these rows, and `device` changes.

| Package | Holds | May import |
|---|---|---|
| `device` | Device readings, names of the vendor values, the Device Functions with their writes, the live readings | `root` |
| `commands` | Command Tiles: the model, the store, the run | `root` |
| `panel` | The Device Panel | every shared package. No base type, no page |
| `devicepage` | The Device Page | every shared package, `panel` for the shared rows, and the base types `Hub`, `Page` and `PageStack` |

- `panel` imports no base type. It gets what it needs from the `Hub` through one interface that it declares, `PanelHost`. Phase 3 gives it another host.
- `Page` gains the value `Device`.
- The shared files of phase 1 keep one owner at a time: the wiring task of this change owns the base package, the manifest and the Gradle files.
- The version catalog stays closed. This change needs no new dependency: the text field for a Command Tile is `BasicTextField` of Compose foundation.

### Device Functions in `device`

`device` holds one description of each Device Function and one class that reads and writes them, `DeviceFunctions`.

| Function | Keys in `Settings.System` | Values | Write |
|---|---|---|---|
| Performance mode | `performance_mode`, and the property `persist.vendor.debug.mode` | 0 Standard, 1 Performance, 2 High Performance | Root Helper: the key, then the property |
| Fan mode | `fan_mode` | 0 Off, 1 Quiet, 4 Smart, 5 Sport, 6 Custom | Root Helper |
| Fan speed of the Custom mode | `fan_speed` | 0 to 100 | Root Helper |
| Temperature source of the fan | `fan_thermal_management_area` | `CPU`, `GPU`. A key that is not set means `CPU` | Root Helper |
| Stick LEDs | `joystick_light_enabled` | `1,1` on, `0,0` off | Root Helper |
| Colour of the stick LEDs | `joystick_led_light_picker_color` | `#ffrrggbb,#ffrrggbb`, both sticks the same | Root Helper |
| Brightness of the stick LEDs | `led_light_brightness_percent` | A number from 0 to 1 | Root Helper |
| Charge limit | `percent_80_charge_limit` | 1 on, 0 off | Root Helper |
| Charge separation | `is_charging_separation` | 1 on, 0 off | Root Helper |
| Refresh rate | `min_refresh_rate` and `peak_refresh_rate`, both with one value | `60.0`, or the highest rate of the display | Root Helper |
| Controller style | `temp_abxy_layout_mode`, `flip_button_layout`, `no_create_gamepad_button_layout` | Xbox: 0, 1, 0. Retro: 1, 0, 0 | Root Helper, the three keys in one command |
| Trigger mode | `trigger_input_mode` | 0 Analog, 1 Digital, 2 Both. A key that is not set means Both | Root Helper |
| Screen brightness | `screen_brightness` | 0 to 255 | The app, with the permission to write system settings |
| Media volume | The media stream of the audio service | 0 to the highest index of the stream, 15 on the device | The app |

Rules:

- Android refuses a write of a vendor key from a normal app, also with the permission to write system settings (measured, `docs/device/device-facts.md`). The Hub writes these keys with `settings put system <key> <value>` through the Root Helper. One such call takes about 50 ms (measured). Each command is built from the table and a value of a closed set: no text of the owner reaches these commands.
- A function with more than one key writes all of them in one command, joined with `;`, in the order of the table.
- Each function exposes its value as a state flow of the value that the device holds. The value comes from a read of the key and from a `ContentObserver`, the read path of phase 1.
- A write is a suspend function: it runs the command with a time limit of 5 s, reads the keys again, and returns the result. The state flow gets the value of that read. The write returns a failure when the helper fails or when the read differs from the value that was asked.
- The screen shows only the state flow. A failed write therefore leaves the old value on the screen, and the surface shows a message that names the function: "The fan mode did not change".
- A value that is not in the table shows as its text, and the control selects nothing. The next change of the owner writes a value of the table.
- The Root Helper runs one command at a time. Each function keeps at most one write in wait: a new value replaces a value that waits. A held direction on a slider then sends only the last value.
- After a write of the performance mode, the fan mode can change: the vendor fan tile writes it within 0.1 s (measured). The Hub does not copy that rule. The observer of `fan_mode` shows what the device holds.
- The vendor performance tile also sets the property (measured). The Hub sets it too, so the mode applies when the tile is not in the Quick Settings panel.
- A change of the controller style replaces the input device of the controller under a new device id (measured). The input code of the Hub uses the key code and the source of an event, and keeps no device id.
- The observers and the reads run only while a surface with Device Functions is in front: the Device Panel or the Device Page. At that moment each function reads its keys once.
- The Hub writes nothing at start, at resume or when a surface opens.

Rejected: one settings write per key through the vendor binder `SettingsController`. It covers only the fan. Rejected: a direct write of the sysfs nodes. Handheld Settings would write them again, and phase 6 owns that work.

### Screen brightness and volume

- The manifest requests `android.permission.WRITE_SETTINGS`. Without that line the system ignores the grant (measured). When the first surface with Device Functions opens and `Settings.System.canWrite` is false, the Hub runs `appops set sh.cappyt.atrio WRITE_SETTINGS allow` through the Root Helper, once in a process.
- The Hub writes `screen_brightness` with `Settings.System.putInt`, from 0 to 255. The screen stays on at 0 (measured). The slider shows the value as a percent of 255.
- The device ignores `screen_brightness_mode` (measured), so the Hub does not write it.
- The Hub sets the media volume with `AudioManager.setStreamVolume` and no flag, so no system panel shows. It follows a change from outside with the broadcast `android.media.VOLUME_CHANGED_ACTION` for stream type 3 (measured).
- Both sliders show the value under the finger or the stick during a change, and the value of the device 500 ms after the last change.
- One press moves the brightness slider and the sliders of the Device Page by 5 % of their range. One press moves the volume slider by one index of the stream. A held direction repeats with the repeat limit of phase 1.

### Live readings

- `DeviceReadings` of phase 1 gains two values: the speed of the fan in turns per minute, and the power of the battery in watts.
- The fan speed comes from `/sys/class/gpio5_pwm2/speed`, read from the app process (measured).
- The power is the current times the voltage of the battery, from `/sys/class/power_supply/battery/current_now` (in uA) and `voltage_now` (in uV), read from the app process (measured). The current is negative while the battery gives power. The surface shows "6.2 W" for a draw and "+6.2 W" for a charge.
- Both are read every 3 s with the temperature, and only while a surface with Device Functions is in front. The home screen and the Library keep the readings row of phase 1.
- A value that cannot be read is hidden.

### Root Helper client: script file and the end on the device

- `run` gains one parameter: `endOnDevice`.
- The script folder is `/data/user/0/sh.cappyt.atrio/files/root/`, a constant of `root` that a test can replace. The process builds the client before an activity exists, so the client takes no context.
- A command whose wrapped form is longer than 255 bytes, and each command with `endOnDevice`, runs through a script file. The client writes the command to `files/root/<n>.sh`, sends `sh <path>` in the wrapper of phase 1, and deletes the file when the call returns. The app owns the file, so it needs no root to delete it.
- With `endOnDevice`, the client runs the script through the recipe of `docs/device/root-helper.md`, section "Time limit of a command": the script runs in its own process group, and a second process ends the whole group at the limit. `timeout` alone does not end a script and its children (measured). The recipe is a second file in the script folder.
- The recipe prints the exit code and the output in the reply form of phase 1, and it marks an end by the limit. The client turns that mark into the failure "timeout". The helper is then free for the next command.
- The output of such a command goes through a file that root owns. The app cannot read it, so the recipe prints it into the reply. The client deletes the script, the recipe and the output file when the call returns: the app owns the folder (measured).
- The Kotlin time limit of such a call is the device limit plus 2 s. If it passes, the rule of phase 1 holds: the client is busy until the call returns.
- At its creation the client deletes each file that a dead process left in `files/root/`.
- The failure "too long" is gone: no command is too long. The output keeps its phase 1 form.

Rejected: a second binder call that kills the first command. The helper does run two calls at once (measured), but the rule of one call at a time keeps the client simple, and the recipe needs no second call.

### Command Tiles in `commands`

- A Command Tile has an id, a name, a glyph and a command. The glyph is one of a closed set of line glyphs in `design`: terminal, shield, sync, power, network, speaker, screen, rocket.
- The store is the SharedPreferences file `commands`: the ids in order, and the name, the glyph, the command, the last output and the last exit code of each id. A pure codec turns the stored map into the list of tiles and back, and a JVM test covers it.
- The store refuses a tile with a blank name or a blank command. A name has at most 24 characters. A command has no length limit.
- A run calls the Root Helper client with the command, a limit of 30 s and `endOnDevice`. The client runs it through a script file, so the command can hold several lines.
- While a tile runs, its state is "running": a second confirm on it does nothing, and the tile shows a moving mark.
- After the run the Hub shows one message: "<name>: done", "<name>: failed with code <n>" or "<name>: took too long". The store keeps the output of the run, cut to its last 4000 characters, and the exit code.
- A run starts only from a confirm on the tile. Nothing runs a tile at start.
- A run goes on when the owner closes the panel. Its message shows on the page that is in front.

### Device Panel in `panel`

The panel is one composable, `DevicePanel(host)`. It is not a page of the stack: it is a layer over the home screen or the Library.

- The `Hub` holds the state "panel open". The secondary action (Y) opens the panel from the home screen and from the Library, as the default of that action. The home screen and the Library handle the action no more.
- While the panel is open, its handler gets every action, and the page behind gets none. The readings row of the page stays, and the legend of the page fades out.
- Back and the secondary action close the panel. The options action (X) closes it and opens the Device Page. A `HOME` intent closes it and resets the stack. The panel also closes when the activity stops.
- Open and close slide the panel over 150 ms and give the page-open and the back sound.
- Layout, as in `docs/design/screens/3-device-panel.png` and the section "Device Panel" of `docs/design/README.md`: 348 dp wide, 12 dp from the top, the right and the bottom edge.

| Row | Content | Left and right | Confirm |
|---|---|---|---|
| Header | The title "Device", and the temperature, the fan speed and the power | None | None |
| Performance | A value row | The mode before or after, in the order Standard, Performance, High Performance | None |
| Fan | A value row | The mode before or after, in the order Off, Quiet, Smart, Sport, Custom | None |
| Brightness | A slider row with its percent | One step | None |
| Volume | A slider row with its percent | One step | None |
| Tiles | Rows of five tiles: stick LEDs, refresh rate, charge limit, then the Command Tiles | The tile before or after | Switches a function tile, runs a Command Tile |
| Footer | The legend of the panel: Device Page, close | None | None |

- The focus starts on the performance row. Up and down move between the rows. In the tiles, down from the last row of tiles does nothing, and up from the first row of tiles goes to the volume row.
- A value row at its first or last value does not change, and the move is silent.
- The tile of the stick LEDs is active when the LEDs are on. The tile of the refresh rate shows the rate, "60 Hz" or "120 Hz", and is active at the high rate. The tile of the charge limit shows "80%" and is active when the limit is on.
- When the content is higher than the panel, the part between the header and the footer scrolls, with the helpers of phase 1.
- Touch: a tap on an arrow of a value row changes the value. A drag on a slider sets it. A tap on a tile switches or runs it. A tap on a footer entry runs its action. A tap outside the panel closes it, and the page gets nothing from that tap.
- `PanelHost` gives the panel: the registration of its action handler, the legend entries for the current controller style, the report of an outcome from a touch, the message, the open of the Device Page and the close.
- New shared components in `design`: the value row with its arrows, the slider, the tile, the segmented control, the small segmented control and the card. Their sizes are in `docs/design/README.md`. The gallery of the debug build shows each one.

### Device Page in `devicepage`

The page uses the page layout with a side menu of phase 1, as in `docs/design/screens/4-device-page.png`. The title is "Device".

| Section | Content |
|---|---|
| Performance | A segmented control: Standard, Performance, High Performance |
| Fan | The head shows the fan speed and the temperature. A segmented control: Off, Quiet, Smart, Sport, Custom. A slider for the speed of the Custom mode. A small segmented control for the temperature source: CPU, GPU. A row that opens the vendor screen of the Smart curve |
| Lights | A switch for the stick LEDs. A row of colour dots: white, yellow, orange, pink, red, blue, green. A slider for the brightness |
| Battery | The head shows the level and the power. A switch for the charge limit, with one line: "Stops the charge at 80 %". A switch for the charge separation, with one line: "Runs from the charger and does not charge the battery" |
| Controller | A segmented control for the style: Xbox, Retro. A segmented control for the trigger mode: Analog, Digital, Both. Rows that open the vendor screens: controller test, key mapping, other controller settings |
| Screen | A segmented control for the refresh rate: 60 Hz, 120 Hz. The brightness slider |
| Commands | One row for each Command Tile, with its glyph, its name and the result of its last run. A row "Add a command". With no tile, the text "Add a command to run it from the Device Panel" |

- In the menu, the rules of phase 1 hold. In the content, up and down move between the controls. Left and right change a segmented control or a slider. On a control with no left and right function, left returns to the menu. Back returns to the menu from every control.
- A change applies at once, as in the panel.
- The speed slider of the fan takes no change while the fan mode is not Custom: it is dimmed, and a move on it is silent.
- A colour that is not one of the seven shows no dot as selected.
- The rows that open a vendor screen start these components. When the start fails, the page shows "This cannot be opened".

| Row | Component |
|---|---|
| Smart curve | `com.rp.settings/com.ro.settings.activity.fan.FanTempControlCurveConfigActivity`, action `action_fan_temp_control_curve_config` |
| Controller test | `com.rp.gameassistant/com.ro.gameassistant.activity.GamepadTestActivity`, action `settings.atcion.start.gamepad.test` |
| Key mapping | `com.rp.settings/com.ro.settings.activity.MainSettingsActivity` |
| Other controller settings | `com.rp.settings/com.ro.settings.activity.InputControlActivity`. It is not exported: the Hub starts it with `am start -n` through the Root Helper |

- The commands section has an editor for one tile, in the content area: a text row for the name, a row for the glyph, a text row for the command, "Save", and "Remove" for a tile that exists.
- Confirm on a text row gives it the text focus and shows the keyboard of the system. Back leaves the text focus. The command row shows several lines.
- "Save" with a blank name or command keeps the editor open and shows "Enter a name and a command".
- "Remove" asks once: "Remove this command?" with the rows "Remove" and "Keep". Back answers "Keep".
- Confirm on a tile row of the list opens the editor. The legend names it "Edit".
- The row of a tile shows the last output of its run in the editor, under the command, in a box that scrolls.

### Library page

- Options (X) opens a list panel over the grid, as on the home screen: the name of the app, then the rows "Pin to Home", "Hide" and "App info". Confirm runs the row, and back closes the panel.
- A long press on a plate opens the same panel.
- The secondary action (Y) opens the Device Panel.
- Legend: Open, Options, Device, Home, Back. With the panel open: Select, Close.

### Home screen

- The secondary action (Y) no longer starts the vendor Handheld Settings. It opens the Device Panel, from the default of the action.
- While the options panel or the move mode of the home screen is active, the secondary action does nothing, as before.

### Languages

- Each new package has its English and Italian string files. The Italian names of the modes are those of the mock: Spenta, Piano, Smart, Sport, Manuale, and Standard, Performance, Massima.
- The page and the panel keep the name "Device" in both languages, as the mock does.

### Checks

The kinds of evidence of phase 1 hold. Rules for this change:

- A device check that changes a Device Function sets the first value again in the same script, and the script prints the value before and after.
- A device check reads the result of a write from the device, not from the screen: `settings get`, `getprop`, `dumpsys display`, or the node that the vendor driver writes.
- A check of the charge separation runs with the device on the charger, and ends with the charge on.
- A check of a Command Tile uses a command that writes a marker file under `/data/local/tmp/`, and removes that file at its end.
- The owner checks in an owner session what a script cannot see: the colour of the stick LEDs and the sound of the fan.
- The frame check of phase 1 runs again with the panel open over the landscape: 20 moves in the panel, and at most 5 % on the line "Janky frames".

## Risks / Trade-offs

- [A write leaves a vendor key at a value that the vendor screens do not know] -> Each command comes from the table of this file, and each value from a closed set. JVM tests check each command text.
- [The fan stays off or slow after a failed write] -> The Hub shows the value of the device and a message. Handheld Settings still runs the fan modes.
- [The vendor fan tile is not in the Quick Settings panel, so the fan mode does not follow the performance mode] -> The Hub shows the fan mode that the device holds, and the owner sets it in the row below.
- [A Command Tile breaks the device] -> ADR 0001 accepts it. A tile runs only on a confirm on that tile.
- [A command that never ends holds the Root Helper] -> The device ends it after 30 s.
- [The charge separation stays on] -> The vendor apps set it off at each boot and at shutdown. The battery section shows its state.
- [The keyboard of the system is hard to use with the gamepad] -> A Command Tile is typed once. Touch works on the keyboard.
- [The permission to write system settings is refused] -> The brightness slider shows the value of the device, and the message names the brightness.
- [A vendor update renames a key or a screen] -> The row shows "This cannot be opened", or the write fails with its message. The device documents name the firmware.

## Migration Plan

- Install the release build over the installed one with `adb install -r`. The store and the home role stay.
- The store of phase 1 does not change. The file `commands` is new and starts empty.
- Rollback: install the release build of phase 1 again. The Device button then opens the vendor Handheld Settings, and the file `commands` stays unused.

## Open Questions

- More colours for the stick LEDs, or a free colour: decide after use.
- A confirm before a Command Tile runs: decide after use.
