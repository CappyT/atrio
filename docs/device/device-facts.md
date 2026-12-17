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
