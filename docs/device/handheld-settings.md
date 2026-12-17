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
- Duty per mode: Off writes state 0. Quiet 12000. Sport 25000. Custom writes `fan_speed`: a value from 0 to 100 gives `25000 + 25000 * value / 100`, any other value is written as it is.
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

## What stops when the app is disabled

Stored key values stay, but nothing applies them: fan loop and fan modes, charge limit and charge separation, stick LEDs, haptic strength, input settings at boot, the Home guard, video output handling, the boot swap file, process limit, keep-screen-on, process cleaning, the equalizer, and the `SettingsController` binder.
