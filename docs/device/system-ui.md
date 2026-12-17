# System UI (`com.android.systemui`)

The System UI of the stock firmware holds the vendor Quick Settings tiles. Two of them do more than show a value: they apply the performance mode, and they change the fan mode when the performance mode changes.

Source: decompiled `SystemUI.apk` of firmware `RP6_V1.0.0.406` (classes `com.android.systemui.qs.tiles.PerformanceTile`, `FanTile` and `com.android.settingslib.MoorechipSettingsLib`). A line marked "measured" was read on the device on 2026-12-17.

## Performance mode

- The key is `performance_mode` in `Settings.System`: 0 Standard, 1 Performance, 2 High Performance.
- The performance tile observes the key. On a change it sets the system property `persist.vendor.debug.mode` to the same number. The firmware reads that property to apply the mode.
- Measured: `performance_mode` is 1, and `persist.vendor.debug.mode` is 1.
- The observer exists only while the tile is in the Quick Settings panel. A writer of the key that needs the mode applied in every case sets the property too.
- Measured 2026-12-17: after `settings put system performance_mode 0` through the Root Helper, the property reads 0 and `fan_mode` reads 1 at the first check, 99 ms after the call. The tiles `performancemode` and `fan` were in the tile list and the Quick Settings panel was closed.
- Measured 2026-12-17: `setprop persist.vendor.debug.mode 2` through the Root Helper works, and it does not change `performance_mode` or `fan_mode`.
- Not measured: what the firmware changes for each value of the property (CPU and GPU limits), and whether the observer runs when the tile is out of the tile list.

## Fan mode follows the performance mode

- The fan tile also observes `performance_mode`. On the Retroid Pocket 6, a change of the key by another writer sets `fan_mode`: to 1 (Quiet) for Standard, and to 4 (Smart) for Performance and for High Performance.
- The observer exists only while the fan tile is in the Quick Settings panel.
- A writer that wants another fan mode writes `fan_mode` after `performance_mode`.

## Performance mode readers

- Only `PerformanceTile` touches `persist.vendor.debug.mode`. It sets the property in two places: the observer of `performance_mode`, and `onItemSelect$1` when the owner picks a mode in the tile dialog. The observer sets the property for a write by any writer, as long as the tile exists.
- No other decoded app (Handheld Settings, Game Assistant, Controller Driver, the vendor launcher) reads or writes the property. The reader is the firmware, outside the decompiled Java. Not measured: which native component reads it.
- Game Assistant reads `performance_mode` on screen on, class `ScreenStateReceiver`, in its fan decision for the foreground app. It does not write the key.
- Tile logic: confirmed. The write order of the tile is `performance_mode`, then the property.

## Fan tile

Classes: `FanTile`, `FanDialogView`, `QSDetailSelectItem`.

- The tile dialog lists Quiet, Smart, Sport and Custom, with an Off switch. It writes `fan_mode` with `Settings.System.putInt`.
- The Custom slider is a `SeekBar` with the default maximum, 100. Each change of the slider calls `onQSFanSpeedChange`: it writes `fan_mode` 6 when the mode is not 6, then writes `fan_speed` with the progress, 0 to 100. A value above 100 is a raw duty (see [Handheld Settings](handheld-settings.md)).
- A tap on the tile (`handleClick`), when the tile is on: with `performance_mode` 0 it writes `fan_mode` 0. With another mode, it opens the dialog. When the tile is off, it writes `fan_mode` 5 if `performance_mode` is 2, else 1.
- The observer of `performance_mode`: with `selfChange` false and mode 0 it writes the default fan mode, 1 on the RP6. With mode 1 or 2 it writes 4 (Smart). With `selfChange` true it writes nothing. A `settings put` from a shell gives `selfChange` false. A write by the Root Helper behaves the same way: `performance_mode` 0 gave `fan_mode` 1, and `performance_mode` 1 gave `fan_mode` 4 (measured 2026-12-17).
- The broadcast `settings.notify.update.fan.ui.action` closes the dialog and refreshes the tile. Handheld Settings sends it after a charging fan change.

## Refresh rate tile

Class: `PeakRefreshRateTile`.

- The tile exists only when `ro.software.has.120fps` is true. Measured: true.
- A tap writes two keys in `Settings.System` with `putFloat`: `min_refresh_rate` and `peak_refresh_rate`, both with the same value. 60 Hz writes `60.0`. The high rate writes the largest supported mode, from `Display.getSupportedModes()`, rounded value above 60. On the RP6 that is 120. The dump holds `120.00001` for both (measured), so the stored float is not exactly 120.
- The tile is on when `Math.round(peak_refresh_rate) == Math.round(max rate)`. It reads only `peak_refresh_rate`, and observes only that key.
- The tile is unavailable (state 0) after the broadcast `user.enter.fps.calibration.action` with the extra `calibration.state` false.
- Who applies the two keys: the Android display mode logic, which reads `min_refresh_rate` and `peak_refresh_rate` from `Settings.System`. Measured 2026-12-17: writing `60.0` to both keys through the Root Helper changes `mActiveModeId` from 2 to 1 within 1 s, and writing the first strings `120.00001` brings mode 2 back within 1 s. The votes `PRIORITY_USER_SETTING_PEAK_REFRESH_RATE` and `PRIORITY_USER_SETTING_MIN_REFRESH_RATE` in `dumpsys display` follow the keys.
- The tile always writes both keys with one value. A writer that wants the same result writes both.

## Charge tiles

- The tile `charging` is `ChargingSeparationTile`. A tap writes `is_charging_separation` with `putInt`, 1 or 0 (the opposite of the value). When the boot completes it writes 0.
- The tile `charge_limit` is `ChargeLimitTile`. It writes no key. A tap opens `ChargeLimitDataDialog`.
- The dialog writes three keys with `putInt`: a toggle for `percent_80_charge_limit` (1 or 0), radio buttons for `charging_limit_power_limit` (0 or 1), and a switch for `is_charging_separation`. It observes the three keys and follows an outside change.
- Handheld Settings applies the three keys: see [Handheld Settings](handheld-settings.md).

## Controller tiles

- The tile `controllerStyle` (`ControllerStyleTile`) steps `temp_abxy_layout_mode` through 0, 1, 2 and writes `flip_button_layout` and `no_create_gamepad_button_layout` with it (rules in [Handheld Settings](handheld-settings.md)). Names: 0 XBox, 1 Retro, 2 Disconnect.
- The tile `triggerInputMode` (`TriggerInputModeTile`) steps `trigger_input_mode` through 0, 1, 2. Names: 0 Analog, 1 Digital, 2 Both.
- Neither tile applies a value to the hardware. The Controller Driver does.

## Colour of the stick LEDs

- `LightTile.setNewColors` writes the colour string with `Settings.System.putString`. The format is `#` plus the lower-case hex of the ARGB int, for example `#ff0000ff`.
- A tap on the tile writes `joystick_light_enabled` as `1,1` or `0,0`. The dialog writes each stick on its own.
- The brightness slider writes `led_light_brightness_percent` with `putFloat`, `progress / 100`.
- The presets and the full list of formats are in [Handheld Settings](handheld-settings.md).

## Other keys of the tiles

| Key | Meaning |
|---|---|
| `is_quick_set_performance_and_fan_enable` | When false, the two tiles ignore a tap. Not set on the device (measured), and the default is true |
| `joystick_light_enabled` | Two values with a comma, one for each stick: `0,0` is off |
| `joystick_led_light_picker_color` | Two colours with a comma, one for each stick. The default is `#2BE0D8,#2BE0D8` |
| `led_light_brightness_percent` | A number from 0 to 1 |
| `temp_abxy_layout_mode` | Controller style. The default on this model is 1 |
| `trigger_input_mode` | Trigger mode. The default is 2 |
