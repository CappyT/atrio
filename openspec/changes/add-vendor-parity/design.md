# Design

The vendor behaviour is in `docs/device/vendor-parity.md` and `docs/device/vendor-driver-behaviour.md`.

## Decisions

### Defaults that the owner can change

| Point | Default | Why |
|---|---|---|
| A falling fan curve | Not possible. The vendor allows it | A hotter chip must not get less air |
| The point at 105 C | 70% at least. The vendor allows 20% | The guard at 90 C gives only half of the duty |
| Buttons of the mouse mode | Fixed. The vendor lets the owner choose each one | One set covers all eight functions |
| Mouse mode in the Hub, and after a restart | Off | The Hub is made for the buttons, and a forgotten mouse mode looks like a broken gamepad |
| Start of the mouse mode | A tile in the Device Panel and a row on the page. No button combination | Holding Home is already the way in and out |
| Offsets and minimum of the gyroscope | Not shown, kept at their stored values | The vendor offset is wrong for one axis |
| App Profiles | They hold none of the new values, and do not change them | A profile holds what differs for a game, and these are habits of the owner |

### Rows, keys and who applies them

"Driver" is a row that shows only while the driver of Atrio owns the hardware: `vendorInstalled` is false. A disabled Handheld Settings counts as installed, because its process runs. The existing set `missing` stays for the rows that open a vendor screen.

| Section | Row | Key and values | When absent | Shows | Applied by |
|---|---|---|---|---|---|
| Fan | Fan curve | `atrio_fan_curve`: five shares, `20,20,45,70,100` | the default | Driver | `HardwareDriver` |
| Controller | M1, M2, Back | `remap_custom_to_{m1,m2,back}_value`: a key code | 98, 101, 4 | Driver | `HardwareDriver` |
| Sticks | Left stick, right stick | `{left,right}_joystick_dead_zone_radius`: 0.00 to 0.50, step 0.05 | 0.05 | Driver | `HardwareDriver` |
| Sticks | L2, R2 | `{l2,r2}_dead_zone_radius`: 0.05 to 0.50, step 0.05 | 0.15 | Driver | `HardwareDriver` |
| Sticks | Calibration | none | | The factory test has the screen | the factory test |
| Sticks | Gyroscope: switch, button, stick, sensitivity, dead zone | none: the Controller Driver stores them | off, L1, left, 50, 1 | Driver | `HardwareDriver` |
| Mouse | Mouse mode | `atrio_mouse`: `1 <boot id>` or `0` | off | Driver | `SchemeDriver` |
| Mouse | Pointer speed, scroll speed | `atrio_mouse_speed`, `atrio_mouse_scroll`: 20 to 100, step 10 | 50, 100 | Driver | `SchemeDriver` |
| Mouse | Pointer stick | `atrio_mouse_stick`: 0 left, 1 right | left | Driver | `SchemeDriver` |
| Battery | Charge slowly | `charging_limit_power_limit`: 0 or 1 | 0 | Driver | `HardwareDriver` |
| Screen | Keep the screen on | `atrio_keep_awake`: `1 <boot id>` or `0` | off | always | the Overlay service |
| Screen | Force landscape | `force_landscape`: 0 or 1 | 0 | Driver | the Overlay service |
| Screen | Network speed in the status bar | `status_bar_network_speed`: 0 or 1 | 0 | always | System UI |
| Sound | Vibration strength | `vibrate_strength_value`: 0.2, 0.6, 0.9, 1.0 | 0.6 | Driver | `HardwareDriver` |
| Sound | Equalizer, preset | `atrio_equalizer`: 0 or 1. `atrio_equalizer_preset`: 1 to 7 | 0, 1 | always | the Overlay service |
| Sound | Own curve, for preset 7 | `atrio_equalizer_curve`: ten gains from -10 to 10 | zeros | always | the Overlay service |
| Performance | Swap file | `virtual_memory_mode`: 0 or 1 | 0 | Driver | `HardwareDriver` |
| Performance | Apps kept in the background | `process_limit`: -1 to 4 | -1 | Driver | `HardwareDriver` |
| Fan | Smart fan while charging | `atrio_charge_fan`: 0 or 1 | 1 | Driver | `HardwareDriver` |
| Sticks | Turn off the sticks | `atrio_sticks_off`: `1 <boot id>` or `0` | off | Driver | `HardwareDriver` |
| Screen | Hide the home bar | `hide_nav_bar` in `Settings.Global`: 0 or 1 | 0 | always, with gestures | System UI |
| Screen | Ultra black | `atrio_ultra_black`: 0 or 1 | 0 | Driver, with the node | `HardwareDriver` |
| TV | Resolution | `atrio_tv_mode`: 0 to 7 | 0 | Driver | the command |
| TV | Sound | `atrio_tv_audio`: 0 or 1 | 1 | Driver | `HardwareDriver` |
| TV | Internal screen off, no standby | `close_screen_when_output_video`, `no_auto_sleep_when_output_video` | 1 | Driver | `HardwareDriver` |
| TV | Force landscape | `force_landscape_when_output_video` | 1 | Driver | the Overlay service |
| Sound | Music at startup | `atrio_boot_music`: 0 or 1 | 0 | Driver | the command |

The first press of a switch whose key is absent changes the value of "When absent".

### Page

- The order of the sections is Performance, Fan, Lights, Battery, Controller, Sticks, Mouse, Screen, Sound, Commands, App Profiles. A section with no row does not show, so the menu works on the list of the visible sections.
- `MenuPage` gets a menu that scrolls and keeps the selected entry in view. This changes the settings page too.
- New `Kind.Choice`: one line with the value between two arrows (`ValueRow`). It steps as a `Segment`.
- The fan curve and the own curve of the equalizer are one component, `CurveEditor` in `design`: columns with a value. Left and right choose the column, up and down change it, Y restores the default, Back leaves.

### Packages

`FanCurve` and the function list of the buttons are in `device`, because `device` can import only `root` and the page writes through `DeviceFunctionTable`. `MouseScheme`, `GyroConfig` and `EqualizerRules` are in `driver`.

### Fan curve

- The points are 25, 45, 65, 85 and 105 C. The shares are 20 to 100 in steps of 5, and 70 at least at 105 C. A text with another count, a value out of range or a falling step gives the default.
- `FanRules.smart` takes the curve. Below 25 C the fan is off, and above 105 C it has the full duty, as today.
- A raise lifts the later points that are lower. A fall lowers the earlier points that are higher.
- The guard at 90 C takes the higher of the CPU mean and the GPU mean, in `FanMachine` and in `watchdog.sh`. The script gets version 2, so the new loop replaces the running one.

### Buttons

- The functions are the vendor list: Default, Mode 110, recent apps 187, Home 3, SELECT 109, START 108, Back 4, A 96, B 97, X 99, Y 100, L1 102, L2 104, L3 106, R1 103, R2 105, R3 107, the D-pad 20, 19, 21, 22, and none 0. The row of Back has no entry Back, because its default is Back.
- The step that leaves the default of Back asks for a confirm, once.

### Mouse mode

- `atrio_mouse` is not the vendor key: Game Assistant stops its own schemes while the vendor key is 1. Atrio counts `global_gamepad_to_mouse_mode` only while Handheld Settings is installed, and the driver writes it to 0 at its start. Else a key that the removed app left at 1 would stop every scheme with no screen to clear it.
- `schemeFor` gets the mode and `vendorInstalled`. The order: nothing to send while the vendor mode is on, the empty scheme for the Overlay, the lock screen, the Hub, an unknown front and the factory test, the mouse scheme, the scheme of the app, the empty scheme.
- `SchemeTarget` gets a `SchemeHeader`. The mouse scheme has the fixed id `atrio:mouse`, so Game Assistant sees an id that is not its own.
- `release()` sends the empty scheme also with Game Assistant on when the last scheme was the mouse scheme.
- The mode goes to 0 when Game Assistant goes on and when Handheld Settings comes back.
- The service reads the first app in front also when the mouse mode is on.

| Element | Type | Values |
|---|---|---|
| Pointer stick | 3001 | centre 5000, 7500, radius 1500, `mouseMode` 2, sensitivity from the pointer speed |
| Other stick | 3003 | centre 2500, 5000, radius 1500, sensitivity from the scroll speed |
| A click | 3015 | centre 4200, 3800, target 0 |
| B back, X recent apps, Y Home, L2 and R2 volume | 2001 | centre 0, targets 4, 187, 3, 25 and 24 |
| R1 zoom in, L1 zoom out | 4019, 4020 | centres 4200, 1550 and 5800, 1550 |

Each element is hidden. Each key has radius 850, width 1500, duration 300 and `followIndicator`. A sensitivity is the percent times 10001.

### Tile

The tile of the mouse mode is always in the Device Panel, so the focus of the panel does not depend on the state. `Tile` gets `enabled`. The tile is dimmed while Game Assistant or Handheld Settings is on. A tile that is on always turns the mode off, also when it is dimmed.

### Gyroscope

- `InputConnection` gets `gyro()` and `setGyro()`, the codes 28 and 29. Code 29 is the token, an int 1 and the config. The reply of code 28 has the exception header, an int 1 and the config. The config is a byte (on), the name of the button, and the ints target, sensitivity, dead zone, minimum X, minimum Y, offset X, offset Y.
- The Controller Driver stores the config. The page reads it when it opens, and a change of the owner writes it. Atrio stores no copy.
- The sensitivity is 5 to 100 in steps of 5, and the dead zone 1 to 35. With more, the formula of the driver turns the direction around. The buttons are the ones of a Touch Scheme.

### Swap file

- `HardwareDriver` follows the key. With 1 it runs `swap.sh on` and with 0 `swap.sh off`, at each start and each change. A key that is absent changes nothing: the owner did not decide. So a removal that stopped half way ends at the next start.
- `swap.sh` prints `done`, `no space` or `failed`. `off` runs `swapoff` when `/proc/swaps` lists the file, and removes the file only when it is not listed any more.
- No space writes the key back to 0 with the message `parity_swap_no_space`, and another failure with `parity_swap_failed`. A `swapoff` that fails writes it back to 1 with `parity_swap_busy`. No answer changes nothing, and the next start tries again.

### Keep the screen on, landscape, equalizer

- They live in the Overlay service and end with it. The page shows the service notice when the service is off.
- The wake lock is a new one: `video()` releases the lock of the external display. A screen off releases it in memory first and does not take it again, and then writes the key.
- The landscape is a window of 0 x 0 pixels with `screenOrientation` landscape, while the key is 1 and Handheld Settings is not installed.
- `Equalizer(-1, 0)`, the priority of the vendor, so an equalizer app of the owner wins. Atrio writes all bands at each change and when it gets the control back, makes the effect again after an error, and releases it at off and at the stop of the service. Without control the page says that another app has the sound.
- A band takes the gain of the nearest of the ten frequencies from 32 Hz to 16 kHz. Gain 10 is the limit that the effect reports.

### External display

- `force_landscape_when_output_video`, `close_screen_when_output_video` and `no_auto_sleep_when_output_video` are the vendor keys. An absent key is on, as in Handheld Settings.
- The landscape is `VideoRules.landscape`: the key `force_landscape`, or a connected display with the switch on. The vendor writes `force_landscape` at the cable and restores it later. Atrio derives it, so a stop with the cable in leaves no wrong key.
- The sound is the node `extcon-demo/state`: 0 for the display, 1 for the console. The vendor keeps the choice in its app, so Atrio has the key `atrio_tv_audio`.
- The resolution is a place in `TvMode.All`, the list of the vendor. The command writes `persist.vendor.dp.*` and then `atrio_tv_mode`, so the key never names a mode that is not written. The console reads the properties at the cable. A mode that the display does not have can give no picture, and the row says how to go back.

### Panel, sticks and background

- Ultra Black is the node `enhance_color`, written again 0.5 s after each screen on. The row shows only when the node exists.
- The home bar is `Settings.Global` `hide_nav_bar`, which System UI observes. `VendorKeys.HideHomeBar` has the prefix `global:`. The row shows only with the gesture navigation.
- The sticks off are a listener at the Controller Driver, code 2, which takes each event of `LEFT_JOYSTICK` and `RIGHT_JOYSTICK`. The Controller Driver drops the listener of a process that died. The key has the boot id, as the screen that stays on, so an owner cannot lose the sticks for good.
- The limit of cached apps is `device_config` `activity_manager/max_cached_processes`. The vendor calls `setProcessLimit`, which a shell command does not reach. An absent key changes nothing, and -1 deletes the flag.
- The music at startup is `persist.sys.bootanimation.audio`, with the copy `atrio_boot_music` for the page.
- The smart fan while charging is `FanMachine.chargeSmart`, with the key `atrio_charge_fan`.

## Device checks

1. The equalizer with a track of low latency, with headphones and with Bluetooth. When it does not reach a track of low latency, the page says that some games do not use it.
2. The pointer, the click and each button of the mouse mode in the stand-in game, and the end of the mode in the Overlay, in the Hub and at a stop of the service.
3. M1, M2 and Back with 3, 4, 110 and 187. The dead zones with a virtual pad.
4. The gyroscope: the owner turns the console.
5. The fan with a changed curve, with a stop at 70 C.
6. Swap off and on. Forced landscape over a portrait app. The screen that stays on past its timeout.
7. The memory of Atrio before and after this phase.
8. Back from the calibration screen to Atrio.
9. The screen that stays on after a screen off and after a restart.
10. The list of the effects of the system with the equalizer off.
11. The mouse mode on the lock screen and after a restart.
12. Ultra Black: the node after the switch and after a screen on.
13. The home bar: gone and back.
14. The limit of cached apps: the flag, and no flag after the default.
15. The sticks off with a virtual pad, and back.
16. With a display: each switch of the TV, the resolution, the sound and the landscape.

## Risks

- The Back button without its function can lock an owner out of an app. The confirm covers the choice, and the Overlay closes an app without Back.
- The mouse scheme takes all buttons. The Overlay is the way out, because Home is never part of the scheme.
