# Design

## Context

This change is phase 2 of `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. Repository paths in this file start at the repository root. A path on the device starts with `/`.

- Phase 1 is the base: one activity, the page stack, the Root Helper client, the device readings, the design system and the input actions. Its design is `openspec/changes/add-home-hub/design.md`. This file names only what changes or is new.
- The Root Helper is the vendor binder service that runs a shell command as root. `docs/device/root-helper.md` holds its protocol and each measured limit.
- The vendor mechanism of each Device Function is in `docs/device/handheld-settings.md` and `docs/device/system-ui.md`. The measured write paths are in the section "Write paths" of `docs/device/device-facts.md`.
- Handheld Settings (`com.rp.settings`) and the System UI stay enabled. They apply a vendor setting to the hardware. The Hub writes vendor settings and never writes a sysfs node. ADR `docs/adr/0003-atrio-drives-the-hardware.md` gives the node writes to phase 6.
- The approved renders are `docs/design/screens/3-device-panel.png` and `docs/design/screens/4-device-page.png`, with their sizes in `docs/design/README.md`.
- The Hub is the home app of the owner. `CLAUDE.md` holds the rule for the end of a device script.

Terms of this file:

- Atrio and the Hub name the same app. `Hub` in code font is the class of the base package that holds the state of one activity.
- A vendor setting is a key of `Settings.System` that a vendor app applies, as in phase 1.
- A surface with Device Functions is the Device Panel or the Device Page.
- The start value of a setting is the value that the device holds before a device check starts.
- The fan speed is the measured speed of the fan in turns per minute. The Custom speed is the vendor setting `fan_speed`, from 0 to 100.
- A function tile is a tile of the Device Panel that switches a Device Function. A Quick Settings tile is a tile of the vendor System UI.
- An options panel is the list panel that opens for one app. The Device Panel is never called "the panel" where an options panel is near.
- A shared package is a row of the import table of phase 1. A page package is `home`, `library`, `settings` or `devicepage`. The base types are `Hub`, `Page` and `PageStack`.

## Goals / Non-Goals

**Goals:**

- One place in the code for each Device Function: its vendor settings, its values, its write command and its read.
- A Device Panel that does not depend on the activity or on the class `Hub`, so phase 3 can draw it over a running app.
- A control that shows the value of the device, also after a failed write and after a change by a vendor screen.
- No read and no observer for the Device Functions while no surface with Device Functions is in front. A Command Tile that runs is the one work that goes on: it ends within 30 s.
- A Command Tile that runs never delays a Device Function.

**Non-Goals:**

- A write to a sysfs node, a fan loop or a boot service: phase 6.
- An editor for the Smart fan curve, the dead zones, the calibration or the key mapping: rows open the vendor screens.
- The controller style "Disconnect". It removes the built-in controller, and the owner drives the Hub with that controller. The vendor screens keep it.
- An undo of a Command Tile, or a check of its command.

## Decisions

### Packages

The module and the import test of phase 1 stay. The import table gains the shared packages `commands` and `panel` and the page package `devicepage`.

| Package | Kind | Holds | May import |
|---|---|---|---|
| `device` | Shared | As in phase 1, and: the Device Functions with their writes, the volume, the two new readings | `root` |
| `commands` | Shared | Command Tiles: the model, the store, the runner | `root` |
| `panel` | Shared | The Device Panel and the interface `PanelHost` | `device`, `commands`, `design`, `input`, `feedback` |
| `devicepage` | Page | The Device Page | Each shared package and the base types |

- `panel` is a shared package, so the import test refuses a base type in it. It gets what it needs through the interface `PanelHost`, which it declares. The class `Hub` implements it. Phase 3 gives the panel another host.
- `devicepage` does not import `panel`. The controls that both surfaces use are components of `design`.
- `Page` gains the value `Device`.
- A file of the base package, the manifest and the Gradle files have one owner at a time: the wiring task of `tasks.md`.
- The version catalog gets no new entry. The text field of a Command Tile is `BasicTextField` of Compose foundation.

### Reuse of phase 1

- `device` declares the interface `VendorSource`: the read of the text of a setting, and the observe of a setting. `VendorSettings` implements it and keeps its functions of phase 1. `DeviceFunctions` takes a `VendorSource`, so a JVM test gives a fake.
- `VendorKeys`, `VendorModes` and `ModeValue` keep their names and their members. This change adds the keys of the new functions.
- `VendorModes` gains the string resource of each mode name, from the strings `hub_fan_*` and `hub_performance_*` of phase 1. The readings row, the panel and the Device Page use that one map. The functions `fanModeText` and `performanceModeText` of the base package call it.
- The Device Page uses `MenuPage`, `OptionRow`, `Switch`, `ListPanel` and the scroll helpers of `design`, as the settings page does.
- The glyphs of the mock exist in `design/Glyphs.kt`: `Bolt`, `Fan`, `Led`, `Battery`, `Pad`, `Screen`, `Hz`, `Terminal`, `Shield`, `Sync`, `Speaker`, `Temp`. New glyphs are `Power`, `Network` and `Rocket`, with their shapes in the glyph table of `docs/design/README.md`.
- The start of the "App info" screen moves from `home` to `apps`, so the Library can use it.

### Device Functions in `device`

`device` holds one description of each Device Function and one class that reads and writes them, `DeviceFunctions`. The class `Hub` builds it, so it lives as long as one activity.

| Function | Vendor settings | Values | Read |
|---|---|---|---|
| Performance mode | `performance_mode`, and the system property `persist.vendor.debug.mode` | 0 Standard, 1 Performance, 2 High Performance | The number of `performance_mode` |
| Fan mode | `fan_mode` | 0 Off, 1 Quiet, 4 Smart, 5 Sport, 6 Custom. The vendor has no value 2 or 3 | The number. Not set means 1 |
| Custom speed | `fan_speed` | 0 to 100 | The number. Not set means 0. A number over 100 is a raw duty: the value is (number - 25000) / 250, kept from 0 to 100 |
| Temperature source of the fan | `fan_thermal_management_area` | `CPU`, `GPU` | The text. Not set means `CPU` |
| Stick LEDs | `joystick_light_enabled` | `1,1` on, `0,0` off | On when the text holds a `1` |
| Colour of the stick LEDs | `joystick_led_light_picker_color` | `#ffrrggbb,#ffrrggbb` in lower case, both sticks the same. Any colour: a colour of the vendor set, or a colour from a hue and a saturation | The last six hex digits of the first colour, with no regard to case |
| Brightness of the stick LEDs | `led_light_brightness_percent` | A decimal number from `0.00` to `1.00` | The number. Two numbers are equal when they differ by less than 0.01 |
| Charge limit | `percent_80_charge_limit` | 1 on, 0 off | The number |
| Charge separation | `is_charging_separation` | 1 on, 0 off | The number |
| Refresh rate | `min_refresh_rate` and `peak_refresh_rate`, both with one value | `60.0`, or the highest rate of the display as the system gives it | The number of `peak_refresh_rate`, rounded: 60, or the high rate |
| Controller style | `temp_abxy_layout_mode`, `flip_button_layout`, `no_create_gamepad_button_layout` | Xbox: 0, 1, 0. Retro: 1, 0, 0 | The number of `temp_abxy_layout_mode` |
| Trigger mode | `trigger_input_mode` | 0 Analog, 1 Digital, 2 Both | The number. Not set means 2 |
| Screen brightness | `screen_brightness` | 1 to 255. The display ignores a write of 0 (measured) | The number |

The seven colours of the stick LEDs are those of the vendor screens: white `ffffff`, yellow `ffff00`, orange `ff6700`, pink `ff008c`, red `ff0000`, blue `0000ff`, green `00ff00`.

Write:

- Android refuses a write of a vendor setting from a normal app, also with the permission to write system settings (measured). The Hub writes with `settings put system <key> <value>` through the Root Helper. One call takes about 50 ms (measured).
- The command comes from the table and a value of a closed set. The colour of the stick LEDs is six hex digits that the code builds from three numbers. No text of the owner reaches these commands.
- A function with more than one setting writes them in one command, joined with `&&`, in the order of the table.
- The command of the performance mode is `settings put system performance_mode <n> && setprop persist.vendor.debug.mode <n> && getprop persist.vendor.debug.mode`. The firmware applies the mode from the property. The vendor performance tile sets the property only while it is in the Quick Settings panel, so the Hub sets it too (measured).
- Each command fits in one inline call of the Root Helper: the longest has about 145 bytes, and an inline command can have 180.
- The highest rate of the display comes from the display modes of the system. On the device it is `120.00001`, and the controls show it as "120 Hz".
- A write is a suspend function with a time limit of 5 s. It runs the command, reads the settings again, and returns the result.
- The write fails when the helper fails, when the exit code is not 0, or when the read does not equal the asked value under the rule of the column "Read". For the performance mode, the output of the command must also equal the asked number.
- Each function keeps at most one write that waits. A new value replaces the value that waits. A write that waits also runs after the surface closes.
- The Hub writes nothing at start, at resume or when a surface opens.

Read and show:

- Each function exposes the value of the device as a state flow. The value comes from a read of the setting and from a `ContentObserver`, as the readings of phase 1 do.
- The observers and the reads run only while a surface with Device Functions is in front. When a surface comes to the front, each function reads its settings once.
- A control shows the state flow. A failed write therefore leaves the old value in the control, and the Hub shows a message that names the function: "The fan mode did not change". The class `Hub` shows it for each failed write, so the message also shows after the surface closes.
- One exception: while the owner moves a slider with a finger or with a held direction, the slider shows the place of that move. 500 ms after the last move it shows the state flow again. This holds for each slider of this change.
- A step starts from the value that waits in the function, when one waits, and from the state flow when none waits. Two quick presses therefore move two steps.
- A value that is not in the table shows as its text, and the control selects nothing. From such a value, left and right select the first value of the order. An on or off function has no text to show: a charge limit or a charge separation that is not 0 or 1 counts as a value that the Hub cannot read, and a text of the stick LEDs with no `1` counts as off.
- A step on a value that the Hub cannot read writes nothing, with no sound.
- After a write of the performance mode, the vendor fan tile can write the fan mode within 0.1 s (measured). The Hub does not copy that rule. The observer of `fan_mode` shows what the device holds.
- A change of the controller style replaces the input device of the controller under a new device id (measured). The key map of phase 1 uses the key code only and keeps no device id, so it needs no change. When an input device goes away, the activity resets its stick drivers, so a held direction does not repeat.

Controller style and key codes:

- In the Xbox style the vendor driver sends, for each face button, the code of its place on an Xbox controller: the button with the printed A sends `BUTTON_B`, B sends `BUTTON_A`, X sends `BUTTON_Y` and Y sends `BUTTON_X` (measured in the owner session, `docs/device/input.md`). Each other button sends the same code in both styles.
- The Hub follows the key codes in each style (owner decision): the button that sends `BUTTON_A` confirms, and the legend shows "A" for it. The Hub does not map the buttons back to their printed letters, because the owner of a device can change the caps of the buttons. So the key map is the same for each style.
- The platform turns a click of a stick that an app does not handle into `DPAD_CENTER`, which confirms (measured). The activity takes `BUTTON_THUMBL` and `BUTTON_THUMBR` with no action, so a click of a stick does nothing (owner decision).

Rejected:

- One write through the vendor binder `SettingsController` of Handheld Settings: it covers only the fan.
- A direct write of the sysfs nodes: Handheld Settings writes them again, and phase 6 owns that work.
- A control that shows the asked value at once and corrects it later: a failed write then shows a value that the device does not hold, against the `device-functions` spec. A write takes about 0.1 s, so the wait is short.
- A write of `screen_brightness` from the app with the permission to write system settings. It works (measured), but it needs a manifest permission, a grant through the Root Helper and a failure of its own. The write through the Root Helper works for 1 to 255 in 62 to 87 ms (measured, `docs/device/device-facts.md`).
- A key map for each style that keeps the action of each printed letter: the Xbox style then does not act as an Xbox controller, and the printed letters are not a fact of the device.

### Volume in `device`

- The Hub sets the media volume with `AudioManager.setStreamVolume` for the music stream, with no flag, so the system shows no volume window.
- The range is 0 to the highest index of the stream, 15 on the device. One press moves the slider by one index.
- The Hub follows a change by another writer with the broadcast `android.media.VOLUME_CHANGED_ACTION` for the music stream (measured). The receiver runs only while a surface with Device Functions is in front: the class `Hub` gives the surfaces the volume as a flow that stops when the activity is not in front, also when the panel is still drawn.

### Sliders

- The brightness slider has 21 places. Place n writes the value 1 + 254 x n / 20, rounded. The screen stays on at 1, the lowest brightness (measured). The Hub never writes 0: the display then keeps its brightness. The device ignores `screen_brightness_mode` (measured), so the Hub does not write it.
- The Custom speed slider and the slider of the LED brightness have 21 places, from 0 to 100 and from `0.00` to `1.00`.
- A slider shows the place that is nearest to the value of the device.
- A percent text on the screen has no space before the sign, as the battery reading of phase 1: "45%".
- A held direction repeats with the repeat limit of phase 1 (`RepeatLimit`).
- The rule for the place that a slider shows during a move is one state holder of `design`. The Device Panel and the Device Page both use it.
- The label of a segmented control never ends with an ellipsis. A mode name that does not fit gets a short text for the control.

### Live readings

- `DeviceReadings` gains two values: the fan speed, and the power of the battery in watts. One function turns both on and off: `setFunctionReadings(on)`.
- The fan speed comes from `/sys/class/gpio5_pwm2/speed`, read from the app process (measured).
- The power is the current times the voltage of the battery, from `/sys/class/power_supply/battery/current_now` (in uA) and `voltage_now` (in uV), read from the app process (measured). The current is negative while the battery gives power.
- The text of the power has one decimal, in the format of the locale: "6.2 W" for a draw and "+6.2 W" for a charge. The Hub rounds first, and it shows "+" only when the rounded number is over zero and the battery takes power.
- The two values are read every 3 s with the temperature, and only while a surface with Device Functions is in front.
- The readings of phase 1 (temperature, battery, fan mode, performance mode) run while the home screen, the Library or the Device Page is in front.
- A value that the Hub cannot read is hidden. A slider whose value the Hub cannot read shows "-" and no thumb.

Rejected: the node `power_now`. Its value is constant on the device (measured).

### Root Helper clients

The process has two clients of the Root Helper, both in `ProcessWide`. The helper runs two calls at the same time (measured, section "Parallel calls" of `docs/device/root-helper.md`).

| Client | Callers | Folder for script files |
|---|---|---|
| `root` | The Device Functions, the home role steps, the start of a vendor screen | `/data/user/0/sh.cappyt.atrio/files/root/functions/` |
| `commandRoot` | The Command Tiles | `/data/user/0/sh.cappyt.atrio/files/root/commands/` |

- Each client sends one command at a time, as in phase 1. At most two calls are in flight. A Command Tile therefore never takes the slot of a Device Function.
- The folder is a parameter of the constructor of `RootShell`. Its default is the folder of the client `root`, so each caller of phase 1 compiles with no change. A test gives a temporary folder.
- When the process builds a client, the client deletes each file in its folder: a process that died left them.

The client has two functions:

- `run(command, limit)` is the function of phase 1. When the wrapped form of the command has at most 255 bytes, the client sends it inline. The limit is a limit of the client only: when it passes, the caller gets a timeout, and the client is busy until the call returns.
- When the wrapped form is longer, `run` calls `runScript` with its limit, rounded up to whole seconds. No command is refused for its length, so the failure "too long" of phase 1 and its message leave the code.
- `runScript(command, limit)` runs the command from a script file, and the device ends the command and its children at the limit. A limit of zero or less gives the failure "timeout" with no call. The probe rule of phase 1 holds for `runScript` too: when the client has not verified the helper, it sends the probe first.

`runScript`:

- The client writes the command to `<n>.sh` in its folder. The app owns the file, and root reads it (measured). The name `<n>` starts with a token of the process, so two processes never use one file name. A watchdog that a dead process left can therefore not end or mark a run of the next process.
- The client sends `cd <folder> && sh limit.sh <n>.sh <seconds>`, with no wrapper of phase 1. The folder is in the command once. The limit script is the file `limit.sh` in the same folder. When the command is longer than 255 bytes in UTF-8, the client sends nothing and returns the failure "not available". The client writes it when the file is missing.
- The limit script follows the measured recipe of the section "Time limit of a command" of `docs/device/root-helper.md`. It starts the command in a process group of its own, with the output in the file `<n>.sh.out`. A watchdog process ends the whole group with `kill -9` at the limit. `timeout` alone does not end a script and its children (measured).
- The watchdog creates the file `<n>.sh.end` before it ends the group. The limit script reads that file to know that the limit ended the command.
- The limit script prints one line in the reply form of phase 1: `<code>|<output>`, with the lines of the output joined by the byte 0x1E. The code is the exit code of the command, or the letter `T` when the limit ended it.
- The limit script prints only the last 4000 bytes of the output file. A large output therefore never reaches the binder. The client drops a first character that the cut broke.
- The client turns the code `T` into the failure "timeout". The helper is then free for the next command.
- The limit of the client for the call is the device limit plus 2 s. When it passes, the caller gets the failure "timeout" too, and the client is busy until the call returns.
- When the call returns, the client deletes the script, the output file and the end file. The app owns the folder, so it can delete a file of root (measured).

Rejected:

- One client with one slot: a tile then holds the slot for up to 30 s, and each Device Function write fails in that time. Phases 3 and 4 write Device Functions with no owner at the control.
- Rows that are off while a tile runs: each surface then needs the state "a tile runs".
- `timeout <seconds> sh <file>`: the script and its children stay alive (measured).

### Command Tiles in `commands`

- A Command Tile has an id, a name, a glyph name and a command.
- `commands` imports no `design`. The model keeps the glyph as a name from a closed set: `terminal`, `shield`, `sync`, `power`, `network`, `speaker`, `screen`, `rocket`. `design` gives the glyph of a name, and the terminal glyph for a name that it does not know.
- The store refuses a tile with a blank name or a blank command. A name has at most 24 characters. A command has no length limit and can have several lines.

The store is the SharedPreferences file `commands`:

| Key | Type | Meaning |
|---|---|---|
| `ids` | String | The ids in the order of the tiles, joined with `,`. An id is a positive number. A new tile gets the value of the key `next` |
| `next` | Int | The id of the next new tile. It starts at 1 and only grows, so the store never gives an id again. A result of a tile that the owner removed during its run is dropped |
| `name.<id>` | String | The name |
| `glyph.<id>` | String | The glyph name |
| `command.<id>` | String | The command |
| `result.<id>` | String | The result of the last run: `done`, `failed:<exit code>`, `long` or `unstarted`. No key: the tile never ran |
| `output.<id>` | String | The output of the last run, at most 4000 characters |

- A pure codec turns the stored map into the list of tiles and back. It skips an id that is not a positive number, and a tile with no name or no command. A tile with no glyph key gets `terminal`. A file with no key `next` starts at the highest id plus 1.
- The store also refuses a glyph name outside the set, and a change of a tile that is gone. It saves the name with no space at its start and its end. It does not change the command.
- A change of a tile keeps its last result and output. A run that ends after a change saves its result on the changed tile, and its message has the name from the start of the run.
- The runner sends the event of a run also when the owner removed the tile during the run, so the message still shows.
- The runner and the store are one object for the process, in `ProcessWide`. The process builds it with the application context when the first `Hub` starts. A run therefore goes on, and its result reaches the store, when the activity is created again or the panel closes.
- One run is in flight at a time. While a tile runs, a confirm on that tile does nothing, and a confirm on another tile shows "Another command runs". The runner exposes the id of the tile that runs.
- A run calls `commandRoot.runScript` with the command and a limit of 30 s.
- A run starts only from a confirm on the tile. Nothing runs a tile at start.

| Result of the client | Stored result | Message |
|---|---|---|
| Exit code 0 | `done` | "<name>: done" |
| Another exit code | `failed:<n>` | "<name>: failed with code <n>" |
| Failure "timeout" | `long` | "<name>: took too long" |
| Failure "busy" or "not available" | `unstarted` | "<name>: did not start" |

- The message "took too long" also shows when the helper gave no answer 2 s after the limit. The Hub cannot know if that command still runs.
- The class `Hub` exposes that object to the pages. The Device Page saves and removes a tile through it, and reads the result and the output of a tile from it.
- The runner sends each result as an event. The live `Hub` shows the message on its page, also while its activity is not in front. With no `Hub`, the result is in the store only.

Rejected: Jetpack DataStore for the tiles. Phase 1 rejected it for the `hub` store for the same reason: one small file with one writer.

### Device Panel in `panel`

The panel is one composable, `DevicePanel(host)`. It is a layer over the home screen or the Library, outside the page stack.

- The class `Hub` holds the state "Device Panel open". The default of the secondary action (Y) opens the panel while the home screen or the Library is in front. A default runs only when the page does not handle the action, as in phase 1.
- While the panel is open, its handler gets each action, and the page behind gets none. The page keeps its state, so its focus is the same after the panel closes.
- The panel uses up, down, left, right, confirm, back, the secondary action and the options action. Each other action does nothing and gives no sound.
- Back and the secondary action close the panel. The options action (X) closes it and opens the Device Page. A `HOME` intent closes it and resets the stack. The panel also closes when the activity stops.
- The base package draws the layer: the panel slides in and out over 150 ms. The class `Hub` exposes the state "Device Panel open", and the home screen and the Library hide their legend and their readings row while it is true. The header of the panel shows the readings. The open gives the page-open sound, and the close gives the back sound.
- In the panel, each action reports its outcome to the host: a move for a focus move and for a new slider place, a confirm for a new mode or a tile, or a refusal. The Device Page reports the same outcomes. The host gives the sound and the haptic of phase 1 for that outcome. A value row at the end of its values refuses the move, with no sound.
- Layout, as in `docs/design/screens/3-device-panel.png`. The sizes are in the section "Device Panel" of `docs/design/README.md`.

| Row | Content | Left and right | Confirm |
|---|---|---|---|
| Header | The title "Device", and the temperature, the fan speed and the power | None | None |
| Performance | A value row | The mode before or after, in the order of the table | None |
| Fan | A value row | The mode before or after, in the order of the table | None |
| Brightness | A slider row with its percent | One place | None |
| Volume | A slider row with its percent | One index | None |
| Tiles | Rows of five tiles: stick LEDs, refresh rate, charge limit, then the Command Tiles | The tile before or after | Switches a function tile, runs a Command Tile |
| Footer | The legend of the panel: the Device Page, close | None | None |

- The focus starts on the performance row at each open of the panel, also when the panel opens again during its slide. Up and down move between the rows. Up from the first row of tiles goes to the volume row. Down from the last row of tiles does nothing.
- The function tile of the stick LEDs is active when the LEDs are on. The function tile of the refresh rate shows the rate, "60 Hz" or "120 Hz", and is active at the high rate. The function tile of the charge limit shows "80%", in the form of the battery reading of phase 1, and is active when the limit is on.
- A Command Tile that runs shows a ring that turns.
- When the content is taller than the panel, the part between the header and the footer scrolls, with the scroll helpers of phase 1.
- Touch: a tap on an arrow of a value row changes the value. A drag on a slider sets it. A tap on a tile switches or runs it. A tap on a footer entry runs its action. A tap outside the panel closes it, and the page gets nothing from that tap.

`PanelHost` gives the panel:

- The `DeviceFunctions`, the volume and the readings.
- The list of the Command Tiles, the id of the tile that runs, and the function that runs a tile.
- The registration of the action handler of the panel.
- The letter of the legend for an action.
- The report of an outcome, for the sound and the haptic.
- The function that shows a message.
- Nothing to close the panel or to open the Device Page. The panel does not handle back, the secondary action and the options action: its handler answers "not handled" for them. The host then closes the panel, and opens the Device Page for the options action. The host of phase 3 handles these three actions itself.

New components in `design`: the value row with its arrows, the slider, the tile, the segmented control in two sizes, the colour row and the card. The tile has the states focus, no focus, active and running. The sizes of the colour row and of the ring of a tile that runs are in `docs/design/README.md`. The gallery of the debug build shows each one.

Rejected: the panel as a page of the stack. A page replaces the page under it, and the window of phase 3 has no page stack.

### Device Page in `devicepage`

The page uses `MenuPage`, as in `docs/design/screens/4-device-page.png`. The title is "Device". The page opens with the first section of the menu in focus. Where the render and the section table differ, the section table wins: the render shows the item "Profili app" of phase 4 and a card for the fan curve.

| Section | Content |
|---|---|
| Performance | A segmented control: Standard, Performance, High Performance. The label of the third mode is the string of phase 1: "Maximum", in Italian "Massima" |
| Fan | The header shows the fan speed and the temperature. A segmented control: Off, Quiet, Smart, Sport, Custom. A slider for the Custom speed. A small segmented control for the temperature source, in an option row with the label "Temperature from": CPU, GPU. A row that opens the vendor screen of the Smart curve |
| Lights | A switch for the stick LEDs. The colour row with the seven colours. A slider for the hue. A slider for the saturation. A slider for the brightness |
| Battery | The header shows the level and the power. A switch for the charge limit, with the line "Stops the charge at 80%". A switch for the charge separation, with the line "Runs from the charger and does not charge the battery" |
| Controller | A segmented control for the style, in a card with the label "Style": Xbox, Retro. A segmented control for the trigger mode, in a card with the label "Triggers": Analog, Digital, Both. Rows that open the vendor screens: controller test, key mapping, other controller settings |
| Screen | A segmented control for the refresh rate: 60 Hz, 120 Hz. The brightness slider |
| Commands | One row for each Command Tile, with its glyph, its name and the result of its last run. A row "Add a command". With no tile, the text "Add a command to run it from the Device Panel" |

- In the menu, the rules of the settings page of phase 1 hold. In the content, up and down move between the controls.
- Left and right change a segmented control, a slider or the colour row. At the first value, left does nothing. On a switch or a row, left returns to the menu. Back returns to the menu from each control.
- A change applies at once, as in the panel.
- The Custom speed slider takes no change while the fan mode is not Custom: it is dim, and a move on it gives no sound.
- A colour that is not one of the seven shows no selected colour. The hue slider and the saturation slider show each colour, also a colour of the seven.
- Legend: in the menu, Select and Back. On a switch, Change and Back. On a row, Open and Back. On a segmented control, a slider or the colour row, Back. In the commands list, Edit or Add, and Back.

The rows that open a vendor screen:

| Row | Start |
|---|---|
| Smart curve | `com.rp.settings/com.ro.settings.activity.fan.FanTempControlCurveConfigActivity`, action `action_fan_temp_control_curve_config` |
| Controller test | `com.rp.gameassistant/com.ro.gameassistant.activity.GamepadTestActivity`, action `settings.atcion.start.gamepad.test` (the spelling of the vendor) |
| Key mapping | `com.rp.settings/com.ro.settings.activity.MainSettingsActivity`. The key mapping is a part of this screen, and no extra selects it |
| Other controller settings | `com.rp.settings/com.ro.settings.activity.InputControlActivity`. It is not exported: the Hub runs `am start -n` for it through the client `root` (measured) |

- When a start fails, the page shows "This cannot be opened". A start through the client fails when the exit code is not 0 or when a line of the output starts with `Error`.

The editor of one Command Tile shows in the content area:

- Its rows: the name, the glyph, the command, "Save", and "Remove" for a tile that exists. Under the command row, a box that scrolls shows the output of the last run.
- The glyph row is a value row: left and right select the glyph before or after.
- Confirm on the name row or the command row gives it the text focus and shows the keyboard of the system. The command row shows several lines. The name field takes no new line and keeps the first 24 characters, so a save never meets the refusal of a long name.
- While a row has the text focus, the activity gives each key event to the text field. Only the back action stays with the Hub: it ends the text focus. The click of a stick is the exception: the activity takes it with no action, also in that state. Enter therefore makes a new line in the command row, and the arrow keys move the cursor. The stick drivers make no move in that state.
- "Save" with a blank name or command keeps the editor open and names what is missing: "Enter a name", "Enter a command", or "Enter a name and a command".
- After a save, the list shows with the row of the saved tile in focus.
- Back with no text focus returns to the list and drops the changes of the editor.
- "Remove" opens a `ListPanel` with the question "Remove this command?" and the rows "Remove" and "Keep". The focus starts on "Keep". Back answers "Keep". The Home action keeps the default of the Hub while the question is open. The title of the panel is the name of the tile, and the question is its subtitle. A tap outside the panel answers "Keep".
- A touch on another row of the editor ends the text focus first, and then acts on that row. A tap on "Save" during a text edit therefore saves the tile.
- Legend of the editor: on a text row, Edit and Back. With the text focus, Done for the back action. On "Save" and "Remove", Select and Back. On the glyph row, Back. With the remove question open, Select and Back.

Rejected: a keyboard of the Hub for the gamepad. The owner types a Command Tile once, and touch works on the keyboard of the system.

### Library page

Phase 1 uses X to pin and Y to hide on the Library page. The Device button is the same on each page (owner decision), so both move to an options panel.

- Options (X) opens the options panel for the app in focus, a `ListPanel` as on the home screen: the name of the app, then the rows "Pin to Home", "Hide" and "App info". Confirm runs the row, and back closes the options panel with no change.
- A long press on a plate opens the same options panel.
- The Library page does not handle the secondary action (Y), so the default opens the Device Panel. While the options panel is open, the page takes Y and does nothing.
- Legend: Open, Options, Device, Home, Back. With the options panel open: Select, Close.

### Home screen

- The home screen does not handle the secondary action (Y), so the default opens the Device Panel. The start of the vendor Handheld Settings leaves the home screen.
- While the options panel or the move mode of the home screen is active, the home screen takes Y and does nothing.

### Owner feedback after the first use

The owner used the release candidate on 2026-12-18 and named three points. Tasks 6.1 to 6.5 of `tasks.md` cover them.

Fast presses:

- With fast presses of a button or fast pushes of the stick, the animations and the sounds skip, and the focus seems to wait for the end of an animation.
- The key press rule and the stick driver of phase 1 run each new press: only a held direction passes the repeat limit.
- The cause is the sound (measured): the restart of a static fast `AudioTrack` (`stop`, then `play`) blocks its thread for 20 to 95 ms about once in four restarts at presses 50 to 60 ms apart. Phase 1 made these calls on the main thread, so the frames and the next key events waited. With the sounds off the fault is gone.
- The class `Feedback` makes each track call and each vibrator call on one thread of its own, in the order of the presses. No call of the feedback takes more than 4 ms on the main thread.
- The focus move sound has two tracks, used in alternation: `Feedback.play` takes the tracks of the sound in turn: it stops the other track, which played two presses before, and starts it, so the track that still plays is never restarted and no restart blocks. Each other sound has one track, because it does not repeat fast. The device gives the Hub five fast tracks (measured), and the four sounds use them: the focus move has two tracks and each other sound has one.
- The fast mixer of the device goes idle about 0.3 s after the last sound, and its wake costs about 100 ms until the output goes to standby 2 s later (measured). That pace is the normal pace of the owner. So a silent loop keeps the output awake for 10 s after each sound and after the Hub comes to the front. The loop asks for a fast track and gets a normal track, because the five tracks of the sounds take the five fast tracks: that is enough (measured). After that time the loop stops, and the output goes to standby.
- A sound starts within 20 ms of its press while the loop runs. The first press after more than 10 s with no sound can start its sound up to 150 ms late.
- The loop does not run while the sounds are off or while the Hub is not in front.

Rejected: a loop that runs for as long as the Hub is in front. The output then never goes to standby on the home screen, which costs battery. Rejected: no loop. Most sounds then start about 100 ms late.

Colour of the owner for the stick LEDs (owner decision: a hue and a saturation):

- The lights section has two sliders between the colour row and the brightness slider: the hue and the saturation.
- The hue slider has 36 places, from 0 to 350 degrees in steps of 10. Its value text is the degrees: "320". Its track shows the hues from 0 to 350 degrees, with no fill, so the thumb of the last place sits on the colour of 350 degrees.
- The saturation slider has 21 places, from 0 to 100 % in steps of 5. Its track goes from white to the full colour of the hue of the device, with no fill.
- The Hub reads the colour of the device as a hue, a saturation and a value. Each slider shows the place that is nearest to the colour of the device.
- A change of a slider writes the colour of the hue place and the saturation place, at the value 1. The brightness slider sets how bright the LEDs are, so the Hub writes no darker colour.
- A grey has no hue. The lights section keeps the last hue place: the place of the last colour of the device that had a saturation over 0, or the place of the last move of the hue slider. It keeps it while the page is open, also across a turn of the screen or a new activity. When the page opens with a grey, the place is 0.
- When the saturation of the device is 0, the hue slider shows the last hue place, the saturation track goes from white to the full colour of that place, and a rise of the saturation writes a colour of that place. A fall of the saturation to 0 and a rise therefore give the same hue again.
- When the saturation place is 0, a move of the hue slider also sets the saturation to 100 %.
- Both sliders follow the rules of each slider of this change: the hold of 500 ms, the step from the value that waits, the stop at each end, the move feedback.
- The conversion between a colour and its hue, saturation and value is pure code in `device`, with JVM tests.

Rejected: the hue alone (it cannot give a pale colour, as the colour of the owner `e051bc`), three sliders for red, green and blue (hard to reach a colour), and a text field for the hex digits (the keyboard of the system covers the screen).

Legend key caps:

- A face button (A, B, X, Y) keeps the round cap of phase 1.
- A shoulder button (L1, R1) has a bumper cap, as on an Xbox controller: 24 dp high, at least 34 dp wide, corners of 7 dp, and the outer top corner of 12 dp (top left for L1, top right for R1).
- Start keeps the cap of phase 1, which grows with its text.
- `KeyMap` gives each legend entry the kind of its button. The legend, the footer of the Device Panel and the gallery use the same cap.

### Languages

- Each new package has its English and Italian string files. The mode names come from the strings of phase 1.
- The page and the panel keep the name "Device" in both languages, as the renders do.

### Checks

The kinds of evidence of the section "Checks" of the phase 1 design hold. Rules for this change:

- A device check that changes a setting reads the start value first, and sets the start value again in the same script. A setting that was not set (`settings get` prints `null`) gets `settings delete` at the end.
- A device check reads the result of a write from the device, not from the screen: `settings get`, `getprop`, `dumpsys display`, or the node that Handheld Settings writes.
- A check of the charge separation runs with the device on the charger and the charge limit off, so the battery takes current before the check. It ends with the start values of both settings. When the device is not on the charger, the result is "not checked" with that reason.
- A check that changes the performance mode sets the start values again in this order: `performance_mode`, the property, then `fan_mode`. The vendor fan tile writes `fan_mode` after a change of the performance mode.
- A check of a Command Tile uses a command that writes a marker file under `/data/local/tmp/`, and removes that file at its end.
- A check that pins or hides an app sets the Pinned Apps and the Hidden Apps of the owner again with the debug option `atrio.set`.
- The owner checks in the owner session what a script cannot see: the colour of the stick LEDs, the sound of the fan, the volume keys.
- The frame check of phase 1 runs again with the Device Panel open over the built-in landscape Backdrop: 20 moves in the panel, and at most 5 % on the line "Janky frames".

## Risks / Trade-offs

- [A write leaves a vendor setting at a value that the vendor screens do not know] -> Each command comes from the table of this file, and each value from a closed set. JVM tests check each command text.
- [A write of several settings stops in the middle] -> The control shows what the read setting holds, and the message names the function. The next change of the owner writes each setting again.
- [The fan stays off or slow after a failed write] -> The control shows the value of the device, and a message shows. Handheld Settings still runs the fan modes.
- [A fan change within 0.1 s of a performance change is lost to the vendor fan tile] -> The fan row shows the mode that the device holds, and the owner sets it again.
- [The vendor fan tile is not in the Quick Settings panel, so the fan mode does not follow the performance mode] -> The owner sets the fan mode in the fan row.
- [After a change to the Xbox style, the printed letters of this device do not match the legend] -> That is the meaning of the style: the buttons act by their place, as on an Xbox controller. The Retro style matches the printed letters.
- [A Command Tile breaks the device] -> ADR `docs/adr/0001-unrestricted-root-helper.md` accepts a helper with no limit on one device with one owner. A tile runs only on a confirm on that tile.
- [A Command Tile and a Device Function write one setting at the same moment] -> The last writer wins. The control shows the value of the device, and the write of the function can report a failure.
- [A Command Tile never ends] -> The device ends it after 30 s. The Device Functions use the other client and do not wait.
- [A Device Function command never returns] -> The client `root` is busy until the call returns, as in phase 1. Each write fails with its message in that time.
- [The charge separation stays on] -> The vendor apps set it off at each boot and at shutdown (`docs/device/handheld-settings.md`). The battery section shows its state.
- [The keyboard of the system is hard to use with the gamepad] -> The owner types a Command Tile once. Touch works on the keyboard.
- [The keyboard of the system takes the whole screen in landscape, so the owner sees the text in the box of the keyboard and not in the row (measured)] -> The text field asks for no full screen, and the keyboard of the device ignores it. The typed text, Enter and the back action work.
- [A vendor update renames a setting or a screen] -> The row shows "This cannot be opened", or the write fails with its message. `docs/device/device-facts.md` names the firmware of each measurement.

## Migration Plan

- This change keeps `versionCode` 1. Install the release build over the installed one with `adb install -r`. The store and the home role stay.
- The store of phase 1 does not change. The file `commands` is new and starts empty.
- Rollback: install the release build of phase 1 with `adb install -r`. The Device button then opens the vendor Handheld Settings. The vendor settings keep the values of the owner. The file `commands` and the folder `files/root/` stay with no user.

## Open Questions

- A confirm before a Command Tile runs: decide after a week of use.
