# System UI (`com.android.systemui`)

The System UI of the stock firmware holds the vendor Quick Settings tiles. Two of them do more than show a value: they apply the performance mode, and they change the fan mode when the performance mode changes.

Source: decompiled `SystemUI.apk` of firmware `RP6_V1.0.0.406` (classes `com.android.systemui.qs.tiles.PerformanceTile`, `FanTile` and `com.android.settingslib.MoorechipSettingsLib`). A line marked "measured" was read on the device on 2026-12-17.

## Performance mode

- The key is `performance_mode` in `Settings.System`: 0 Standard, 1 Performance, 2 High Performance.
- The performance tile observes the key. On a change it sets the system property `persist.vendor.debug.mode` to the same number. The firmware reads that property to apply the mode.
- Measured: `performance_mode` is 1, and `persist.vendor.debug.mode` is 1.
- The observer exists only while the tile is in the Quick Settings panel. A writer of the key that needs the mode applied in every case sets the property too.
- Not measured: what the firmware changes for each value of the property (CPU and GPU limits).

## Fan mode follows the performance mode

- The fan tile also observes `performance_mode`. On the Retroid Pocket 6, a change of the key by another writer sets `fan_mode`: to 1 (Quiet) for Standard, and to 4 (Smart) for Performance and for High Performance.
- The observer exists only while the fan tile is in the Quick Settings panel.
- A writer that wants another fan mode writes `fan_mode` after `performance_mode`.

## Other keys of the tiles

| Key | Meaning |
|---|---|
| `is_quick_set_performance_and_fan_enable` | When false, the two tiles ignore a tap. Not set on the device (measured), and the default is true |
| `joystick_light_enabled` | Two values with a comma, one for each stick: `0,0` is off |
| `joystick_led_light_picker_color` | Two colours with a comma, one for each stick. The default is `#2BE0D8,#2BE0D8` |
| `led_light_brightness_percent` | A number from 0 to 1 |
| `temp_abxy_layout_mode` | Controller style. The default on this model is 1 |
| `trigger_input_mode` | Trigger mode. The default is 2 |
