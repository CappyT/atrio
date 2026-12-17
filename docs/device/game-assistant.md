# Game Assistant (`com.rp.gameassistant`)

This Vendor App is the in-game overlay and the store of Touch Schemes. Atrio replaces it and then disables it. See [ADR 0003](../adr/0003-atrio-drives-the-hardware.md).

Source: decompiled `GameAssistant.apk`, version `2.0(20260615_190342)`, firmware `RP6_V1.0.0.406`.

## What it does

- It stores Touch Schemes and picks one for the foreground app. It sends the scheme to the [Controller Driver](controller-driver.md) with code 4. The engine that makes the touches is not in this app.
- It shows a floating icon, a drawer and a readout of frame rate, CPU load, memory and temperature.
- It records the screen and takes screenshots.
- It keeps a per-app table with fan mode, performance mode, controller style and trigger mode.

## Touch Scheme storage

- SQLite database `configs.db`, in the device-protected storage of the app.
- Table `config_list(id, package_name, position, content)`: `content` is the `GamepadConfig` as JSON (Gson).
- Table `last_config(package_name, id)`: the scheme in use for each app.
- Table `application_config(package_name, controller_style, performance_mode, fan_mode, custom_fan_speed, triiger_input_mode)`. No code in the app writes the fan and performance columns.
- 84 built-in schemes are JSON files in the APK, under `assets/configs/`.

## Scheme model

- A mode is `mainType * 1000 + sub`.
- Key types: 1 keyboard key, 2 gamepad button, 3 mouse, 4 touch (click, swipe in 8 directions, zoom), 5 MOBA (stick association, cancel skill, view map), 6 gyro aim, 9 macro, 12 operation (screenshot, record).
- Stick types: 1 arrow keys, 2 gamepad stick or D-pad, 3 mouse, 5 touch (virtual joystick, swipe, directional skill, fixed joystick, adjust view).
- `touchCenter = x * 10000 + y`, on a 0 to 10000 scale of the screen.
- `sensitivity = (sx * 100) * 10000 + sy * 100`.

## Foreground app and per-app work

- It detects the foreground app with a `TaskStackListener` from `ActivityManager`. The accessibility service only listens for window state changes.
- On a foreground change it loads the scheme of the package, else its default scheme, else an empty scheme, and sends it.
- On the RP6 it sets one system property: `sys.sensor.ver` is 1 for a gyroscope test app and 0 for every other app.
- 2 s after screen on it reads the per-app fan and performance values and calls `FanProvider` of Handheld Settings. On screen off it sets fan mode 0.

## Readings

- Frame rate: `service call SurfaceFlinger 1013`, parsed as a frame counter, divided by the time between two reads.
- CPU load: the first line of `/proc/stat`.
- Temperature: the first valid value of a list of thermal zone files.
- GPU load and GPU temperature are not read.

## Network

- A `PATCH` to `https://www.mcretroid.com/gpcs/app/gamepad/` when the owner taps a "cloud scheme". It counts a download. The scheme list is local.

## What stops when the app is disabled

Per-app Touch Schemes, the scheme editor and the key test, the overlay and its readings, screen recording from the overlay, the `sys.sensor.ver` property, and the fan reset on screen off. The stored schemes stay in `configs.db`.
