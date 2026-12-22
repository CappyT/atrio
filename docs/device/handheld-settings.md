# Handheld Settings (`com.rp.settings`)

This Vendor App is the hardware driver of the stock firmware. It observes `Settings.System` keys and applies them. Atrio takes over this work and then disables the app. See [ADR 0003](../adr/0003-atrio-drives-the-hardware.md).

Source: decompiled `RPSettings.apk`, version `2.0(20260615_184725)`, firmware `RP6_V1.0.0.406`. A line marked "measured" was read on the device on 2026-12-17.

## How it works

- The app has `sharedUserId=android.uid.system` and `persistent=true`. The system starts it and restarts it.
- Each observer registers a `ContentObserver` on a `Settings.System` key and runs once at registration. Every key is applied again when the app starts.
- The app applies a value with a direct file write, or with the [Root Helper](root-helper.md) when the file is not writable.
- On the RP6, `ro.vendor.retro.name` is empty (measured). The product checks select the fan class for the model "Retroid Pocket 6".

## Keys and actions on the RP6

| Key | Action |
|---|---|
| `fan_mode`, `fan_speed`, `fan_thermal_management_area` | Fan controller, see below |
| `percent_80_charge_limit` | `echo 1\|0 > /sys/class/qcom-battery/limit_capacity_charge` |
| `charging_limit_power_limit` | 0: `force_5v=0`, `soh_protect=1`. 1: `soh_protect=0`, `force_5v=1` |
| `is_charging_separation` | `echo 0\|1 > /sys/class/qcom-battery/usb_charge_now` (0 cuts charging). Screen off resumes charging. Power-off resets the key |
| `vibrate_strength_value` | `/d/haptics/user_vmax_mv`: 0.2 -> 700, 0.6 -> 1000, 0.9 -> 1300, 1.0 -> 1600 |
| `joystick_light_enabled`, `joystick_led_light_picker_color`, `led_light_brightness_percent` | `/sys/class/sn3112l/led/` and `/sys/class/sn3112r/led/`: `enable`, and `brightness` as `1-R:G:B` scaled by the brightness. Screen off turns the LEDs off, screen on restores them after 500 ms |
| `left_joystick_dead_zone_radius`, `right_joystick_dead_zone_radius`, `l2_dead_zone_radius`, `r2_dead_zone_radius` | Sent to the [Controller Driver](controller-driver.md) at boot (codes 12 and 14). No observer |
| `trigger_input_mode` | Controller Driver codes 32 (analog) and 33 (digital). 0 analog, 1 digital, 2 both |
| `flip_button_layout`, `no_create_gamepad_button_layout`, `remap_custom_to_m1_value`, `remap_custom_to_m2_value`, `remap_custom_to_back_value` | Controller Driver codes 6 (fallback config) and 27 (gamepad name) |
| `remap_start_app_to_m1_value` | Starts a package on the M1 key |
| `prevent_press_home_accidentally` | Ignores the first Home press unless a second one comes in 2 s |
| `process_limit` | `ActivityManager.setProcessLimit` |
| `keep_screen_on` | Screen-bright wake lock |
| `close_screen_when_output_video`, `no_auto_sleep_when_output_video`, `force_landscape_when_output_video` | Video output handling: `/sys/class/backlight/panel0-backlight/bl_power`, `/sys/class/gpio5_pwm2/en_backlight`, wake lock, a 1x1 landscape window |
| `auto_clean_processes` and its three companions | Alarm after screen off, then a process cleaner |
| `virtual_memory_mode` | Applied 10 s after boot: 1 creates `/data/swap.img` (4 GB) and runs `swapon` |
| `my_equalizer_*` | A global `Equalizer` audio effect that lives in the app process |
| `performance_mode` | Not applied by this app. The performance tile of the System UI applies it: see [System UI](system-ui.md) |

Values on the device (measured): `fan_mode=4`, `performance_mode=1`, `percent_80_charge_limit=1`, `virtual_memory_mode=1`, `joystick_light_enabled=0,0`, `led_light_brightness_percent=0.5`.

Value names: `fan_mode` 0 Off, 1 Quiet, 4 Smart, 5 Sport, 6 Custom. `performance_mode` 0 Standard, 1 Performance, 2 High Performance. The Quick Settings panel showed "Fan: Smart" and "Performance: Performance" for 4 and 1 (measured).

## Fan

- Nodes: `/sys/class/gpio5_pwm2/duty` (0 to 50000), `/sys/class/gpio5_pwm2/state` (1 on, 0 off), `/sys/class/gpio5_pwm2/speed` (RPM, read only use). Measured: `duty=10000`, `state=1`, `speed=3900`. `duty`, `state` and `speed` are world-writable.
- Duty per mode: Off writes state 0 and then duty 0. Quiet 12000. Sport 25000. Custom writes `fan_speed`: a value from 0 to 100 gives `25000 + 25000 * value / 100`, any other value is written as it is.
- Smart runs a loop every 4000 ms. The temperature is the mean of the thermal zones whose `type` contains `cpu` (or `gpu` when `fan_thermal_management_area` is `GPU`), read from `/sys/devices/virtual/thermal/thermal_zone*/temp`.
- Default Smart curve, linear between points: 25 C 20 %, 45 C 20 %, 65 C 45 %, 85 C 70 %, 105 C 100 %. Below 25 C the duty is 0. Duty is `50000 * percent / 100`. A user curve is stored in the app preferences.
- Charging: on a plug event the app sets `fan_mode=4`, remembers the mode before, and restores it on unplug. A preference turns this off.
- Screen off: if the device does not charge, the app stops the loop and writes mode 0. Screen on: it applies the mode again after 500 ms.
- Shutdown: it writes mode 0.

## Boot work

- Sends the dead zones to the Controller Driver.
- Creates the swap file (see `virtual_memory_mode`). Measured: `/dev/block/zram0` and `/data/swap.img` are both active swap areas.
- Applies charge limit, LEDs and haptic strength, because every observer runs once at start.
- Starts a native monitor for HDMI and DisplayPort. It sets `persist.sys.hdmiisconnect` and `sys.dp.isconnect` and sends the broadcasts `com.ro.action.HDMI_STATUS_CHANGED` and `HDMI_OR_DP_STATUS_CHANGED`.

## Binder service `SettingsController`

- Interface `com.ro.settings.IExternalControlManager`: code 1 returns a sub-binder by name.
- Sub-binder `FanProvider` (`com.ro.settings.IFanControlProvider`): codes 4 and 5 set the mode, 6 reads `fan_mode`, 8 sets the state, 9 writes a raw duty, 10 reads the speed. The service ignores fan setters while the screen is off.
- Game Assistant is a client of `FanProvider`. Handheld Settings exits when the Controller Driver binder dies.

## Fan keys

Classes: `n1.b` (fan classes, file `p054n1/b.java`, RP6 class `k`), `com.ro.settings.trigger.l` (fan trigger), `com.ro.settings.activity.fan.FanTempControlCurveConfigActivity`. The app reads and writes every key with `Settings.System.*ForUser(..., -2)`, the current user.

- `fan_mode` is an int. The fan trigger observes it and `fan_speed`, and applies the mode. Default on the RP6 is 1 (Quiet) when the key is not set.
- `fan_speed` is an int. The Handheld Settings app never writes it. Only the System UI fan dialog writes it (see [System UI](system-ui.md)). Its default is 25000 in this app and 0 in the System UI. Not set on the device (settings dump).
- Custom with `fan_speed` 0 to 100 gives duty `25000 + 25000 * value / 100`. The class `k` range is 25000 to 50000. A value above 100 is a raw duty. Measured 2026-12-17: `fan_speed` 0, 50 and 100 give duty 25000, 37500 and 50000, 1 s after the write.
- `fan_thermal_management_area` is a string, `CPU` or `GPU`. The default is `CPU`. Not set on the device (settings dump).
- Only the curve activity writes `fan_thermal_management_area`: a radio group, `CPU` or `GPU`. No observer watches the key. The Smart loop reads it at each tick, every 4000 ms, so a new value works at the next tick. After the change the activity applies Smart again when `fan_mode` is 4, and shows a hint when the mode is not Smart (`t0`).
- The Smart curve points are not a settings key. They are in `/data/user_de/0/com.rp.settings/shared_prefs/config.xml`, key `fan_temp_control_curve_point_key` (`W0/d.java:19-25`, `FanTempControlCurveView.java:197`). The same file holds `custom_equalizer_config`, `customized_key_map`, `customized_kl_file_name_map` and `forbid_device_list_obj`. The shell cannot read the folder, the Root Helper can.
- The other file, `com.rp.settings_preferences.xml`, held `VirtualJoystickPref`, `DPAudioOutputSwitchPreference` and `OLEDMuraFilterPreference` (measured 2026-12-17).
- Fan while charging: the shared preference `ChargingToAutoOpenFanPref` (class `com.ro.settings.preference.usb.ChargingToAutoOpenFanPref`), default true. It lives in the default `SharedPreferences` of the app (the file above), not in a settings key. The key is absent on the device, so the default `true` applies. The shell cannot read the file (measured 2026-12-17).
- With the preference true, a plug event writes `fan_mode` 4 and the unplug event writes the old mode back (class `trigger.l`, `onReceive`). Not measured: that `fan_mode` changes on a real plug event.
- Game Assistant reads `performance_mode` and `fan_mode` when the screen turns on, and sets the fan mode of the foreground app through `FanProvider` (class `ScreenStateReceiver`, `x0.a`). Not measured: whether that call stores `fan_mode`.

## Fan curve screen

- Component `com.rp.settings/com.ro.settings.activity.fan.FanTempControlCurveConfigActivity`. It is exported, `launchMode=singleTask`, `screenOrientation=landscape`, with its own task affinity.
- Intent action `action_fan_temp_control_curve_config`, category `DEFAULT`. The activity reads no intent extra.
- Manifest: `.scratch/re/jadx/RPSettings/resources/AndroidManifest.xml` lines 65 to 76.
- It edits the Smart curve and the temperature source (CPU or GPU). It has a reset action.

## Stick LED keys

Classes: `p057o1.c` (the applier), `J1.c` (the observer of the three keys), `LightTile` and `JoystickLightDetailView` in the System UI.

- `joystick_light_enabled`: a string with two numbers, `left,right`. Each is `0` or `1`. The applier writes each one as it is to `/sys/class/sn3112l/led/enable` and `/sys/class/sn3112r/led/enable`. The System UI tile writes both numbers the same, or one number for one stick in the colour dialog.
- `joystick_led_light_picker_color`: a string with two colours, `left,right`. The System UI writes `#` plus `Integer.toHexString(argb)`, so `#aarrggbb` in lower case, for example `#ffe051bc` (measured). The applier uses `Color.parseColor`, which accepts `#rrggbb` and `#aarrggbb`. It ignores the alpha byte.
- `led_light_brightness_percent`: a float from 0 to 1, written with `putFloat`. The System UI slider writes `progress / 100`. The default is 0.5 (measured).
- The applier writes `brightness` as `1-R:G:B`. Each channel is `(int) (channel * brightness)`. It runs again after a change of any of the three keys.
- The System UI colour dialog offers seven preset colours and a free colour wheel. The presets are `#ffffffff` (white), `#ffffff00` (yellow), `#ffff6700` (orange), `#ffff008c` (pink), `#ffff0000` (red), `#ff0000ff` (blue), `#ff00ff00` (green). Source: resources `qs_joystick_light_item_1_color` to `_7_color` of `SystemUI.apk`. The default colour `#2BE0D8` is not a preset.
- The Handheld Settings app has no screen that writes the colour. The System UI is the only vendor writer of the colour and of the brightness.
- No vendor code writes a breath mode or an effect. The string `breath` appears in no decoded source. The node `breath` is in [device facts](device-facts.md), and the video output code writes `vled_enable` 0 and 1. The node `breath` has mode 0220 and cannot be read, and the nodes `enable` and `brightness` return EIO on a read. Not measured: what the `breath` node does, and the values of the other nodes (a direct write to a node is out of scope).
- The keys `joystick_handle_light_enabled` and `joystick_handle_light_picker_color` (four values) exist in the app but the RP6 observer does not use them.

## Charge keys

Classes: `trigger.C0186b` (charge limit), `trigger.C0187c` (charge separation), `p084x1.a` (the charge dialog of Handheld Settings).

- `percent_80_charge_limit`: int, `1` limits to 80 %, `0` removes the limit. The trigger writes `limit_capacity_charge`. Measured: the value is 1.
- `charging_limit_power_limit`: int, `0` or `1`. The dialog radio buttons are named `v9_a3` (0) and `v5_a3` (1) in the layout ids. The effect on the sysfs nodes is in the table above.
- `is_charging_separation`: int, `1` cuts charging (`usb_charge_now` 0). The trigger writes the node on each change of the key.
- Reset rules of `is_charging_separation`: the app writes the key to 0 on `ACTION_SHUTDOWN` and `REBOOT`. The System UI writes it to 0 when the boot completes. On `SCREEN_OFF` the app sets the node to charge again and leaves the key at 1. On `SCREEN_ON` and on a change of the battery level it applies the key again. The receiver has no filter for the plug and unplug broadcasts.
- Automatic cut: if the property `persist.is.auto.charging.separate` is true, the trigger cuts charging when the level reaches `set_value_to_auto_charging_separate` (default 80). The property is not set on the device (`getprop` returns an empty string, measured 2026-12-17), so the automatic cut is off.
- No vendor code reads battery current or voltage.

## Controller keys

Classes: `ControllerStylePreference`, `ControllerStyleTileService`, `ExternalGamepadConnectTrigger`, `TriggerInputModePreference`, and `com.ro.mapping.core.AppMapping` in the [Controller Driver](controller-driver.md).

- `temp_abxy_layout_mode`: int. The stored choice of the style. 0 is XBox, 1 is Retro, 2 is Disconnect (no gamepad). The names come from the System UI strings `text_xbox`, `text_odin` ("Retro") and `text_None` ("Disconnect").
- The key alone changes nothing. The applied state is two other keys: `flip_button_layout` and `no_create_gamepad_button_layout`. The Controller Driver reads them: `getGamepadType()` gives 2 if `no_create_gamepad_button_layout` is 1, else 1 if `flip_button_layout` is 1, else 0.
- A style change writes three keys. Style 0: `temp_abxy_layout_mode=0`, `flip_button_layout=1`, `no_create_gamepad_button_layout=0`. Style 1: 1, 0, 0. Style 2: 2, 0, 1. Both the System UI tile and the Handheld Settings screen write them in this way. All three keys are ints.
- On the broadcast `action_external_game_pad_connect_status` with `hasTargetDevice` true, the app applies style 2 and keeps `temp_abxy_layout_mode` as it is. When the extra is false, it applies the stored style again.
- Default of `temp_abxy_layout_mode`: 1 in the System UI, and 0 or 1 in Handheld Settings by a product check. The device holds 1 (measured).
- `trigger_input_mode`: int, 0 Analog, 1 Digital, 2 Both. Default 2. The Handheld Settings screen is a dialog that writes the key. Codes 32 and 33 of the Controller Driver apply it, as in the table above.
- The Controller Driver applies a style within 650 ms of the three writes: `persist.sys.gamepad.type` changes and the input device is replaced by a new one, with a new id. Style 0 names the device `Xbox Wireless Controller`, style 1 names it `Retroid Pocket Controller` (measured 2026-12-17, see [device facts](device-facts.md#write-paths)). Not measured: whether the order of the writes matters. What an app sees at the replacement is in the section "What an app sees at a write of the style or the trigger mode".

## What an app sees at a write of the style or the trigger mode

Measured 2026-12-21 with the stand-in game in front. Each key came from the controller node with `sendevent`, and the stand-in game logged it with the tag `AtrioStandIn`. Script: `.scratch/checks/p4-1.2/measure.sh`. The writes are the exact phase 2 commands (`DeviceFunctionTable.ControllerStyle` and `TriggerMode`), run as root through the Root Helper.

| Step | Result | Evidence |
|---|---|---|
| A at the start style (Retro) | `key code=96 source=0x501 dev=21`, press and release | `.scratch/checks/p4-1.2/measure-standin.txt`, `measure.log` |
| Write of the Xbox style (script from 525.151 to 525.204, 53 ms) | `persist.sys.gamepad.type` 0 -> 1 and the name `Retroid Pocket Controller` -> `Xbox Wireless Controller` at the first sample, 62 ms after the start of the script. The node stays `/dev/input/event7` | `.scratch/checks/p4-1.2/measure-devsampler.txt` |
| A after the write (Xbox) | `key code=96 source=0x501 dev=22`: same code, same source, new device id | `measure-standin.txt` |
| Write of the Retro style back | `persist.sys.gamepad.type` 1 -> 0 at +17 ms, the name `Retroid Pocket Controller` at +72 ms. Node `event7` again | `measure-devsampler.txt` |
| A after the put back (Retro) | `key code=96 dev=23`. A final check at the end of the script gave `code=96 dev=23` again | `measure-standin.txt` |
| Write of `trigger_input_mode` 0, 1 and 2 | No change of the device list, of `persist.sys.gamepad.type` or of the device id (23 before and after each write) | `measure-devsampler.txt`, `measure.log` |
| Trigger key `BTN_TL2` (312) at the default (key absent), 0, 1 and 2 | `key code=104 source=0x501 dev=23` in all four states | `measure-standin.txt` |
| Trigger axis `ABS_BRAKE` (10) at the same four states | `motion source=0x1000010 dev=23` in all four states | `measure-standin.txt` |

- A style write replaces the controller input device: the id changes (21, 22, 23 in this run) and the name follows the style. The replacement is done 72 ms after the start of the script at the latest. The sampler gives no finer value: it printed only the changes of the list, and it saw no moment without a controller. A trigger mode write replaces nothing.
- The stand-in game got every key after each write, 1 s after the press or earlier (lag 2 to 3 ms). The log of the stand-in game holds no `focus`, `pause`, `resume` or `create` line between the writes, and the focused window was the stand-in game 3 s after each write. The game gets no event for the device change: only the `dev=` value of the next key shows it.
- The key code of A is 96 (`KEYCODE_BUTTON_A`) in both styles, because `sendevent` injects into the node and the layout of the style is applied before the node. The measure does not show what a real A button gives in the Xbox style. The owner checks that with a real emulator in the owner session (design.md of `add-app-profiles`).
- The trigger measure shows only that a write of the mode changes nothing that an app sees from the node. The effect of the mode on a real trigger press (analog axis, digital key or both) is not measured: an injected event does not pass the Controller Driver.
- The Overlay service of Atrio was on during the run (debug build, as in the build of the owner), and it did not block any key.
- End state of the device after the script: the keys of the start (`temp_abxy_layout_mode=1`, `flip_button_layout=0`, `no_create_gamepad_button_layout=0`, `trigger_input_mode` absent, `persist.sys.gamepad.type=0`), the build of the owner, Atrio as home role holder, the Overlay service bound, the screen off (`measure.log`, last lines).

## Screens that the Hub can open

Manifests: `.scratch/re/jadx/RPSettings/resources/AndroidManifest.xml`, `.../GameAssistant/resources/AndroidManifest.xml`, `.../RsMapping/resources/AndroidManifest.xml`.

| Screen | Component | Exported | Entry |
|---|---|---|---|
| Handheld Settings home | `com.rp.settings/com.ro.settings.activity.MainSettingsActivity` | yes | Action `android.intent.action.MAIN`. No extra selects a page. The pages are fragments of this one activity, so the Input page (M1, M2, Back, Controller style, Trigger mode, Gamepad test) has no component of its own |
| Input control (dead zones, calibration, sensor, gamepad test) | `com.rp.settings/com.ro.settings.activity.InputControlActivity` | no | The activity has no intent filter and no `exported` attribute, so another app cannot start it. A start by root, with `am start -n` through the Root Helper, opens it (measured 2026-12-17) |
| Controller test | `com.rp.gameassistant/com.ro.gameassistant.activity.GamepadTestActivity` | yes | Action `settings.atcion.start.gamepad.test` (the spelling `atcion` is in the manifest). Full screen, landscape, `singleInstance` |
| Fan curve | see "Fan curve screen" | yes | Action `action_fan_temp_control_curve_config` |
| Joystick calibration | not found | not found | The action `settings.atcion.start.gamepad.calibration` is in `InputControlActivity`. No manifest of the five decoded apps handles it |
| Controller Driver | `com.rp.mapping/com.ro.mapping.activity.MCUActivity` | yes | MCU upgrade screen. Not a key map screen |
| Per-app performance config | `com.rp.gameassistant/com.ro.gameassistant.performance.AppPerformanceConfigActivity` | yes | Not part of this phase |

- The key mapping of M1, M2 and Back is in the Input page of Handheld Settings (`M1M2DefinePreference`, `KeyDefinePreference`). Class `L1.b` sets the properties `persist.sys.gamepad.select`, `start`, `back` and `home` from settings keys. Not measured: which keys the M1, M2 and Back rows write.
- The Touch Scheme editor of Game Assistant is a per-app screen and has no entry component.

## Readings

- Fan speed: Handheld Settings reads `/sys/class/gpio5_pwm2/speed` with a root shell command (`cat`, class `n1.b$d`). The node is world-readable (measured, see above).
- Temperature: Game Assistant reads a list of nodes, the first one is `/sys/class/thermal/thermal_zone1/temp`. The fan loop reads the zones whose `type` contains `cpu` or `gpu`.
- Battery current and voltage: no vendor code reads a node. The app reads `/sys/class/power_supply/battery/current_now` and `voltage_now`, and `BatteryManager` `BATTERY_PROPERTY_CURRENT_NOW` returns the same current (measured 2026-12-17, see [device facts](device-facts.md#readings-measurement-9)).

## Disabling the app does not stop it

Measured on 2026-12-23 with `.scratch/checks/p6/m1-no-vendor.sh`: `pm disable-user --user 0 com.rp.settings`, 14 s, a restart.

- The app is persistent, and Android starts its process at boot also while the package is disabled. The process showed its window over the Hub ("Use USB for").
- Its triggers live in the process and not in a service (`com/ro/settings/application/SettingsApplication.java:138-198`), so they start with it. Game Assistant differs: its work is in services, which a disabled package cannot start.
- The BOOT_COMPLETED receiver belongs to the package, so its work does not run: the swap file, the haptic strength at boot, the trigger dead zones. The swap file was not active 8 s after the start, but the job waits 10 s, so that read proves nothing.

From the app process of Atrio, writes to the fan and LED nodes work with no root, and `limit_capacity_charge` is readable. `enforce_start` was 0 with the package disabled, but the process that writes it still ran.

## Removing the app for the user stops it

Measured on 2026-12-23 with `.scratch/checks/p6/m2-uninstalled.sh`: `pm uninstall -k --user 0 com.rp.settings`, 14 s, a restart.

- The app has no process and no window. The Controller Driver, Game Assistant and Atrio started, and no app crashed.
- SELinux was permissive and `enforce_start` was 0 with nobody writing it. The Root Helper answered.
- `limit_capacity_charge` was 0, while the key `percent_80_charge_limit` was 1: a restart resets the node. `usb_charge_now` was 1, `force_5v` 0, `soh_protect` 1, `user_vmax_mv` 1300, `dp_state/state` 0. No swap file was active.
- The fan ran at the duty that the shell wrote, and nobody changed it. Not measured: its state before that write.
- A virtual pad gave the keys of A, B, L1, SELECT, START and L3, the left stick and the hat. The fallback of code 6 was never sent. Not measured: M1, M2 and Back.
- The removal deleted the device-protected data of the app, also with `-k`: every folder of `/data/user_de/0/com.rp.settings` was new after the reinstall, and `shared_prefs` was empty. The backup of the script missed that folder: `tar` of the device uses only its last `-C`. The preferences read on 2026-12-17 were `VirtualJoystickPref` 15, `DPAudioOutputSwitchPreference` true and `OLEDMuraFilterPreference`. None of the three changes the behaviour: `true` is the default, the OLED node was 0 after the reinstall, and the stick value applies only with `VirtualJoystickSwitchPref`, which was absent. `config.xml` was never read, so it is not known whether it existed. The duty samples of phase 4 (10000 and 10500, `.scratch/checks/p4-1.1/s6-measure-sampler.txt`) fit the default fan curve, but they have no temperature, so they do not prove it.
- The way back: `cmd package install-existing --user 0 com.rp.settings` from the shell, 14 s, a restart. The app then ran and the charge limit was 1 again.

At each start the app also writes 0 to `/sys/fs/selinux/enforce_start` (`com/ro/settings/trigger/C0190f.java:19`). The firmware starts at 0 without it.

## What stops when the app does not run

Stored key values stay, but nothing applies them: fan loop and fan modes, charge limit and charge separation, stick LEDs, haptic strength, input settings at boot, the Home guard, video output handling, the boot swap file, process limit, keep-screen-on, process cleaning, the equalizer, and the `SettingsController` binder.
