# Device facts

Facts about the owner's Retroid Pocket 6, measured over adb on 2026-12-17. Atrio targets this device only.

## System

- Model `Retroid Pocket 6`, board `kalama`, SoC QCS8550, Android 13 (SDK 33).
- Firmware `RP6_V1.0.0.406_20260616_145755DE_user`. No root. The bootloader is unlocked from the factory.
- RAM 7.4 GB. Swap: `/dev/block/zram0` (4 GB) and `/data/swap.img` (4 GB).
- Locales `it-IT`, `en-US`. Font scale 1.0.

## Screen

- Panel 1080 x 1920, shown in landscape as 1920 x 1080. Modes 60 Hz and 120 Hz. HDR types 2 and 3.
- Density 369 dpi: 1 dp is 2.306 px. The screen is 832 x 468 dp.
- The feature `android.software.live_wallpaper` is present. The wallpaper is the static `ImageWallpaper`. No live wallpaper app is installed.

## Input

- `Retroid Pocket Controller` (USB vendor 0x2022, product 0x3001): keyboard, gamepad and joystick sources, key layout `Generic.kl`.
- `Retroid Pocket Virtual Mouse`: mouse source.
- `gpio-keys`: volume up and down, Home (Linux key 102, and key 194 with wake).
- M1 and M2 reach Android as `KEYCODE_BUTTON_C` (98) and `KEYCODE_BUTTON_Z` (101).
- Accessibility services enabled: Game Assistant (window state events only) and the Punktfunk key capture service (key event filter).

## Home and system UI

- Home handlers: `com.android.launcher3/.uioverrides.QuickstepLauncher` (the default) and `org.es_de.frontend/.MainActivityHomeApp`. Quickstep also provides the Recents screen.
- `cmd role` has `add-role-holder`, `remove-role-holder` and `clear-role-holders`, and no command that reads a holder. `dumpsys role` lists the holder of each role.
- Disabled packages: `com.retroidpocket.gamelauncher`, `com.retroidpocket.setupwizard`, Gboard, Play Store and four other Google apps.
- Quick Settings tiles of the vendor: `performancemode`, `fan`, `ledlights`, `controllerStyle`, `triggerInputMode`, `peak_refresh_rate`, `charging`, `charge_limit`.
- `Settings.Global policy_control` is `immersive.full=com.retroidpocket.gamelauncher`.

## Vendor packages

| Package | Role | Plan |
|---|---|---|
| `com.retroidpocket.gamelauncher` | Stock launcher | Disabled already |
| `com.rp.settings` | [Handheld Settings](handheld-settings.md) | Replace, then disable |
| `com.rp.gameassistant` | [Game Assistant](game-assistant.md) | Replace, then disable |
| `com.rp.mapping` | [Controller Driver](controller-driver.md) | Keep |
| `com.rp.fota` | Updater | Keep as it is |
| `com.rp.factorytest` | Factory test | Not in scope |

All run with the system identity (UID 1000).

## Sysfs nodes

| Node | Value | Use |
|---|---|---|
| `/sys/class/gpio5_pwm2/duty` | 10000 | Fan duty, 0 to 50000 |
| `/sys/class/gpio5_pwm2/state` | 1 | Fan on or off |
| `/sys/class/gpio5_pwm2/speed` | 3900 | Fan RPM |
| `/sys/class/qcom-battery/limit_capacity_charge` | 1 | 80 % charge limit |
| `/sys/class/qcom-battery/usb_charge_now` | 1 | 0 cuts charging |
| `/sys/class/sn3112l/led/`, `/sys/class/sn3112r/led/` | | Stick LEDs: `enable`, `brightness`, `breath` |
| `/sys/class/dp_control/dp_state/state` | | Video output switch |
| `/sys/class/drm/card0-DP-1/status` | `disconnected` | DisplayPort link |
| `/d/haptics/user_vmax_mv` | | Haptic strength |
| `/sys/class/thermal/thermal_zone*/temp` | 95 zones | Temperatures, readable from the shell |

## Monochrome launcher icons

- Present: Punktfunk, Dolphin, melonDS, Azahar, ARMSX2, Obtainium, Syncthing, WG Tunnel, the keyboard.
- Absent: ES-DE, RetroArch, PPSSPP, Flycast, Settings, Files, Gallery.
- The Lawnicons pack (Apache-2.0) has RetroArch, PPSSPP, Dolphin, melonDS, Azahar, ARMSX2 and generic system icons. It has no icon for ES-DE, Flycast or Punktfunk.
- Lawnicons 2.19.0 (`app.lawnchair.lawnicons`) is installed, from the release `v2.19.0` of its GitHub repository. It answers both icon pack intents, and it requests the internet permission.

## Read paths

Measured on 2026-12-17 from the app process of Atrio (debug build, UID of the app), with `app/src/androidTest/kotlin/sh/cappyt/atrio/device/ReadPathMeasureTest.kt`. The test logs each result with the tag `AtrioReadPath`. Every value has a direct read, so the Hub sends no Root Helper command for a reading.

| Value | Path | Result | How measured |
|---|---|---|---|
| `fan_mode` | `Settings.System.getInt` and `getString` | Returns `4`, the same as `settings get system fan_mode`. No exception | `settingsReads` |
| `performance_mode` | `Settings.System.getInt` and `getString` | Returns `1`, the same as `settings get system performance_mode` | `settingsReads` |
| `temp_abxy_layout_mode` | `Settings.System.getInt` and `getString` | Returns `1`, the same as `settings get system temp_abxy_layout_mode` | `settingsReads` |
| `fan_mode` change event | `ContentObserver` on `Settings.System.getUriFor("fan_mode")` | Fires with `content://settings/system/fan_mode` 0.17 s after the test logged READY and the script ran `adb shell settings put system fan_mode 5`. The script then set the key back to 4 | `observerFiresOnChange`, run with `-e observerChange 1` inside `tools/with-device` |
| `/sys/class/thermal/thermal_zone*/type` | `File.readText()` | 95 of 95 zones readable | `thermalReads` |
| `/sys/class/thermal/thermal_zone*/temp` | `File.readText()` | 67 of 95 zones readable. The other 28 throw `IOException: Invalid argument` (EINVAL), as `cat` does from the shell. All 18 zones whose type contains `cpu` are readable (`adb shell`: 18 of 18) | `thermalReads` and a `for` loop over adb |

- The observer is measured on `fan_mode` only. `performance_mode` and `temp_abxy_layout_mode` use the same provider and the same call, and are not changed for the measurement.
- A temperature file holds thousandths of a degree, for example `36600`.

## Write paths

Measured on 2026-12-17 from the app process of Atrio (the UID of the app) and through the [Root Helper](root-helper.md). The test classes are `app/src/androidTest/kotlin/sh/cappyt/atrio/device/WritePathMeasureTest.kt` (tag `AtrioWritePath`) and `app/src/androidTest/kotlin/sh/cappyt/atrio/root/RootHelperPhase2MeasureTest.kt` (tag `AtrioRootPhase2`). Each test runs only with an instrumentation argument (`writePaths`, `rootPhase2`) and puts the first value back in a `finally` block. After all runs, `settings list system`, `secure` and `global` equal the lists from before the runs.

### Which path writes which key

| Function | Key | Path that works | Result |
|---|---|---|---|
| Fan mode | `fan_mode` | Root Helper: `settings put system fan_mode N` | The value is set in 48 ms. The app observer fires 46 ms after the call. Handheld Settings sets the duty: 25000 at 1 s for Sport |
| Performance mode | `performance_mode` | Root Helper: `settings put system performance_mode N` | `persist.vendor.debug.mode` and `fan_mode` follow within 99 ms |
| Fan Custom | `fan_mode` 6 and `fan_speed` | Root Helper | Duty 25000, 37500 and 50000 for `fan_speed` 0, 50 and 100 |
| Fan source | `fan_thermal_management_area` | Root Helper | `GPU` reads back as `GPU`. `settings delete system` removes the key |
| Stick LEDs | `joystick_light_enabled`, `joystick_led_light_picker_color`, `led_light_brightness_percent` | Root Helper | Handheld Settings rewrites the four LED nodes within 0.11 s. The node values cannot be read |
| Charge limit | `percent_80_charge_limit` | Root Helper | `limit_capacity_charge` follows within 1 s. Battery status changes within 1 s |
| Charge separation | `is_charging_separation` | Root Helper | `usb_charge_now` follows within 1 s |
| Refresh rate | `min_refresh_rate`, `peak_refresh_rate` | Root Helper, both keys with one string | The active display mode changes within 1 s |
| Controller style | `temp_abxy_layout_mode`, `flip_button_layout`, `no_create_gamepad_button_layout` | Root Helper | The input device is replaced within 650 ms |
| Trigger mode | `trigger_input_mode` | Root Helper | The key reads back |
| Brightness | `screen_brightness` | Root Helper: `settings put system screen_brightness N`, for N from 1 to 255. App: `Settings.System.putInt`, after `WRITE_SETTINGS` is allowed | The screen follows within 1.5 s. The value 0 changes the setting and not the screen: see [Brightness through the helper](#brightness-through-the-helper-measurement-11) |
| Volume | `AudioManager.setStreamVolume` | App, no permission | The volume changes at once |

### Settings keys from the app (measurement 1)

- `Settings.System.putInt(resolver, "fan_mode", 5)` from the app, with no permission, throws `SecurityException: sh.cappyt.atrio was not granted this permission: android.permission.WRITE_SETTINGS`. The call takes 1 ms. The value stays 4 and the observer stays silent.
- The command `appops set sh.cappyt.atrio WRITE_SETTINGS allow` through the helper does nothing while the manifest of the app has no `uses-permission` line for `android.permission.WRITE_SETTINGS`. `appops get` still says `default`. The release manifest has no such line.
- With the `uses-permission` line in a debug build, the same command gives `allow`, and `appops set ... default` puts it back.
- With the permission allowed, `putInt(resolver, "fan_mode", 5)` and `putFloat(resolver, "peak_refresh_rate", 60f)` throw `IllegalArgumentException: You cannot keep your settings in the secure settings.` A vendor key is not writable from the app. The value stays as it was.
- `settings put system fan_mode 5` through the helper returns an empty reply in 48 ms. The `ContentObserver` of the app fires once, 46 ms after the start of the call, with `selfChange=false` and `content://settings/system/fan_mode`.
- Fan after `fan_mode` 5: duty 25000 at 1 s and at 5 s. The speed reads 5700 rpm at 1 s and 7500 rpm at 5 s. After the restore to 4, the duty is 10000 at 2 s.
- A `settings put` through the helper takes 43 to 50 ms.

### Brightness (measurement 2)

- With `WRITE_SETTINGS` allowed, `Settings.System.putInt(resolver, "screen_brightness", n)` returns `true` in 1 to 7 ms for each tested value (255, 100, 50, 20, 10, 5, 2, 1, 0). `dumpsys display` follows within 1.5 s.
- The screen stays on (`mWakefulness=Awake`, display state `ON`) for each tested value. The reason stays `manual`.
- Value 1 gives `Display Brightness` about 5E-4 to 1E-3 and backlight node 2 to 4 of 4095. There is no lower step. The value 0 does not change the screen: see measurement 11.

| `screen_brightness` | `Display Brightness` | `/sys/class/backlight/panel0-backlight/brightness` (max 4095) |
|---|---|---|
| 255 | 0.9959 | 4078 |
| 148 (first value) | 0.5787 | 2370 |
| 100 | 0.3898 | 1596 |
| 50 | 0.1929 | 790 |
| 20 | 0.0749 | 307 |
| 10 | 0.0354 | 146 |
| 5 | 0.0162 | 67 |
| 2 | 0.0039 | 17 |
| 1 | 0.00031 | 2 |

- `screen_brightness_mode` 1 changes nothing on this device: the reason stays `manual`, and a following write of 30 gives `Display Brightness=0.114`. The first mode is 0. The device does not use the value of the mode.
- The screen timeout is 60 s. In a first run with no key event before the writes, the screen went to `[ dim ]` 1.5 s after the first write and to `Asleep` after 10 s. The test now sends `input keyevent KEYCODE_SHIFT_LEFT` before each write.

### Brightness through the helper (measurement 11)

Measured on 2026-12-18 with `app/src/androidTest/kotlin/sh/cappyt/atrio/device/BrightnessPathMeasureTest.kt` (tag `AtrioBrightness`, argument `deviceWrite`), and with `adb shell settings put system screen_brightness N` for the value 0. The screen was awake. The first value was 148, and it is set again at the end. `settings list system` is the same before and after.

- `settings put system screen_brightness N` through the helper returns an empty reply in 62 to 87 ms. The app reads N back at once. No `WRITE_SETTINGS` permission is needed.
- N 40: `dumpsys display` shows `Display Brightness=0.1535` and the backlight node 629 after 409 ms. N 200: 0.7835 and 3208 after 737 ms.
- N 0 changes the setting and does not change the screen. After N 200, then N 0, `Display Brightness` stays 0.7835 and the node stays 3208 for 8 s. The same holds after N 1 then N 0: the screen keeps the brightness of the value before.
- N 1 is the lowest value that moves the screen: `Display Brightness` 4.7E-4 (node 2) after 3 s from N 200. N 2 gives 0.0032 (node 14).
- The screen stays on (`mWakefulness=Awake`) at N 1.

### Performance mode (measurement 3)

- After `settings put system performance_mode 0` through the helper, the first poll at 99 ms shows `persist.vendor.debug.mode` 0 and `fan_mode` 1. Nothing changes after that for 7 s.
- The app observer fires for `performance_mode` at 43 ms and for `fan_mode` at 45 ms. Both have `selfChange=false`.
- The fan rule of the tile holds for a write by the helper: Standard (0) gives `fan_mode` 1.
- `setprop persist.vendor.debug.mode 2` through the helper works: the reply is `rc=0` and `getprop` returns 2 in 74 ms. `performance_mode` (0) and `fan_mode` (1) do not follow the property.
- `settings put system performance_mode 1` gives `persist.vendor.debug.mode` 1 and `fan_mode` 4 at the check after 2.5 s. The tiles were in the Quick Settings list and the panel was closed.

### Fan Custom (measurement 4)

- `fan_mode` 6 with `fan_speed` 0, 50 and 100 gives duty 25000, 37500 and 50000. The duty is the same at 1 s and at 3 s.
- The speed at 1 s and at 3 s is 6300 and 7500 rpm for 0, 9300 and 10200 rpm for 50, and 11700 and 12300 rpm for 100.
- `settings delete system fan_speed` and `settings delete system fan_thermal_management_area` through the helper remove each key. `Settings.System.getString` then returns `null`.

### Stick LEDs (measurement 5)

- The nodes `enable` and `brightness` of `sn3112l/led` and `sn3112r/led` have mode 0666. A read fails with EIO, from the app and from root. The node `breath` has mode 0220 and cannot be read.
- Each write of one of the three keys makes Handheld Settings write all four nodes again. The modification time of each node moves to 26 to 104 ms after the start of the `settings put`.
- The value of a node cannot be read. The colour and the brightness on the sticks are not measured.
- SELinux is permissive. The log shows `avc: denied ... permissive=1` for `untrusted_app`, `shell` and `system_app` on these nodes, and the access goes through.

### Charge (measurement 6)

- The app reads `limit_capacity_charge` and `usb_charge_now` (mode 0644). Both held 1.
- `percent_80_charge_limit` 0: the node reads 0 at 1 s. The battery status changes from `Discharging` to `Charging` at 1 s, and `current_now` changes from -245001 to +238775. At 4 s it is +234380 (battery level 80).
- `percent_80_charge_limit` 1: the node reads 1 at 1 s, the status is `Discharging` and `current_now` is 0.
- `is_charging_separation` 1: `usb_charge_now` reads 0 at 1 s and at 3 s. `is_charging_separation` 0: `usb_charge_now` reads 1 at 1 s.
- The battery was at its limit of 80 % during the separation test, so the effect of the separation on a charging battery is not measured.

### Refresh rate (measurement 7)

- Writing `60.0` to `min_refresh_rate` and `peak_refresh_rate` through the helper changes `mActiveModeId` from 2 to 1 within 1 s. The votes of `DisplayModeDirector` read `PRIORITY_USER_SETTING_PEAK_REFRESH_RATE` max 60.0 and `PRIORITY_USER_SETTING_MIN_REFRESH_RATE` min 60.0.
- Writing the first strings `120.00001` to both keys brings mode 2 back within 1 s. `settings list system` shows `120.00001` for both.
- At the start of task 1.3 both keys read `120.00001` and the active mode is 2, 120 Hz (measured 2026-12-21, `.scratch/checks/1.3/s5-fps.log`). A game that draws at each vsync gets 120 frames a second: the frame counter of the display reads 120. See [Game Assistant](game-assistant.md), section "Readings".
- The app cannot write `peak_refresh_rate` or `min_refresh_rate`, with `WRITE_SETTINGS` allowed: `IllegalArgumentException: You cannot keep your settings in the secure settings.` Nothing changes.

### Controller style (measurement 8)

- Style 0, written as `temp_abxy_layout_mode=0`, `flip_button_layout=1`, `no_create_gamepad_button_layout=0` in one helper script (142 ms), changes `persist.sys.gamepad.type` from 0 to 1 within 650 ms.
- At the same time the input device `Retroid Pocket Controller` (id 8) is replaced by a device `Xbox Wireless Controller` (id 10). It has the same classes (`KEYBOARD | GAMEPAD | JOYSTICK`), sources and key layout `Generic.kl`.
- Style 1 brings `persist.sys.gamepad.type` 0 and the name `Retroid Pocket Controller` back within 650 ms. The device id is new again (11).
- Nothing changes between 650 ms and 3 s after the write.
- Each style change gives the controller a new device id. A part of Atrio that holds the id must read it again.
- Without a button press, the test cannot see the key code that each button sends in each style. `Generic.kl` is the same file for both styles.
- `trigger_input_mode` 0 reads back as 0. The key was not set at the start, so the restore is `settings delete system trigger_input_mode`.
- Style 2 is not tested: it removes the gamepad.

### Readings (measurement 9)

- `/sys/class/gpio5_pwm2/speed` is readable from the app. The unit is rpm. At idle it changed between 3600 and 3900 every 2.2 s on average (9 changes in 20 s).
- `/sys/class/power_supply/battery/` is readable from the app. Nodes that exist: `capacity`, `charge_counter`, `charge_full`, `current_now`, `power_now`, `power_avg`, `status`, `temp`, `voltage_now`, `voltage_max`, `health`, `present`, `type`. The nodes `current_avg`, `voltage_avg`, `charge_now` and `online` do not exist.
- `current_now` is in uA and `voltage_now` is in uV. Both changed 9 times in 20 s, about every 1.8 s. Power in W is `abs(current_now) * voltage_now / 1e12`.
- `BatteryManager.getLongProperty(BATTERY_PROPERTY_CURRENT_NOW)` returns the same value as the node, in uA. `BATTERY_PROPERTY_CURRENT_AVERAGE` and `BATTERY_PROPERTY_ENERGY_COUNTER` return `Long.MIN_VALUE`, so the device does not support them.
- The sign is negative while the battery gives power (-245001 uA, screen on, status `Discharging`) and positive while it takes power (+238775 uA, status `Charging`). At idle, at the limit of 80 %, the value moves between -7400 and +11000 uA.
- `power_now` held 51152383 for 20 s, and `power_avg` held 37468353. The unit is not known. Do not use them.
- The sticky intent `ACTION_BATTERY_CHANGED` holds `voltage` in mV (4115, then 4102: one change in 20 s), `temperature` in tenths of a degree (250), `level` 80, `status` 3, `plugged` 2 (USB). It changes much less often than the nodes.
- `/proc/stat` is readable from the app and from the shell. `service call SurfaceFlinger 1013` is not readable from either: it returns `Operation not permitted`. The Root Helper runs both (measured 2026-12-21, `.scratch/checks/1.3/s1-readings.log`, sections A and B). The frame rate and the CPU load are in [Game Assistant](game-assistant.md), section "Readings".

### Volume (measurement 10)

- `AudioManager.setStreamVolume(STREAM_MUSIC, n, 0)` works from the app with no permission and no exception. The range is 0 to 15. The first volume was 9.
- The broadcast `android.media.VOLUME_CHANGED_ACTION` reaches an app receiver 4 ms after an app call and within 0.2 s of a `cmd media_session` call. It holds `EXTRA_VOLUME_STREAM_TYPE`, `EXTRA_VOLUME_STREAM_VALUE` and `EXTRA_PREV_VOLUME_STREAM_VALUE`.
- One change gives five broadcasts. `EXTRA_VOLUME_STREAM_TYPE` is 3, 8, 9, 10 and 11, and `EXTRA_VOLUME_STREAM_TYPE_ALIAS` is 3 in each. Filter on type 3.
- A `ContentObserver` on `Settings.System.CONTENT_URI` fires about 500 ms later, for the key `volume_music_speaker` (the speaker route). The key `volume_music` did not change.
- `adb shell cmd media_session volume --stream 3 --set N` and `--adj lower` give the broadcast. `adb shell input keyevent KEYCODE_VOLUME_UP` and `KEYCODE_VOLUME_DOWN` gave it too, but the first injected key after a pause changed nothing (two runs). The next keys changed the volume by 1.
- The physical volume keys are not measured.

### Not measured

- The colour and the brightness on the stick LEDs, and the effect of the node `breath`: the nodes cannot be read, and this task does not write a node directly.
- The firmware effect of each `persist.vendor.debug.mode` value (phase 7).
- Whether the performance tile observer runs when the tile is out of the tile list. The tile was in the list in the test.
- The charge separation on a battery below its limit that charges.
- The order of the three style writes, and the physical volume keys.
