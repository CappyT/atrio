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

- It detects the foreground app with a `TaskStackListener` from `ActivityManager` (`p060y0/f.java:63-90`, `:223`). The accessibility service `ForegroundAppMonitorV4Service` only listens for window state changes of `com.android.systemui` and `com.android.launcher3`, to see pane events (`resources/res/xml/foreground_accessibility_service_config.xml`).
- The package comes from `p052u0/g.java:38-63`: the task stack listener first, else `getRunningTasks(1)`. While the keyguard is up, the package is `com.android.systemui`.
- On a foreground change it loads the scheme of the package, else its default scheme, else an empty scheme, and sends it.
- On the RP6 it sets one system property: `sys.sensor.ver` is 1 for a gyroscope test app and 0 for every other app.
- 2 s after screen on it reads the per-app fan and performance values and calls `FanProvider` of Handheld Settings. On screen off it sets fan mode 0.

## Readings

Paths are under `.scratch/re/jadx/GameAssistant/sources/`. All facts are decompiled.

- Each reading is a `Runnable` that posts itself again on a `Handler` (`J0/e.java`). The drawer starts four readers with a 2000 ms interval, 400 ms after it attaches, and stops them when it detaches (`com/ro/gameassistant/view/AppDrawerView.java:334-337`, `onAttachedToWindow`, `onDetachedFromWindow`). The floating frame rate text uses a 1000 ms interval (`R0/m.java:67`, `KeyConfig.SCALE`).
- Frame rate: `Runtime.exec("service call SurfaceFlinger 1013")`, parsed as a frame counter in the first 8 hex digits, divided by the time between two reads (`J0/c.java:43-55`). The app needs the system identity or a shell for the binder call.
- CPU load: the first line of `/proc/stat`, as 100 minus the idle share between two reads (`J0/b.java:73-103`).
- Memory: `ActivityManager.getMemoryInfo` and `/proc/meminfo` (`J0/d.java:36`, `p060y0/g.java`).
- Temperature: the first valid value of a list of 18 sensor paths, in a fixed order. The list starts with `/sys/class/thermal/thermal_zone1/temp` (`Q0/c.java:17`). Values are accepted from -30 to 250 degrees, or after division by 1000. A product branch reads `thermal_zone23`, `48`, `36`, `43`, `69` and `94`, and it is off on the RP6 (`J0/a.java:30-41`, `p052u0/h.java` returns false).
- The drawer shows the temperature, frame rate, CPU and memory. It does not read GPU load, GPU temperature, fan speed or power (no code reads `power_supply` or `current_now`).
- Not read by Game Assistant but readable by an app: fan rpm, battery current and voltage. See [device facts](device-facts.md) (`/sys/class/gpio5_pwm2/speed`, `/sys/class/power_supply/battery/`).

### Measured on the device

Measured 2026-12-21 over adb, with the debug build of Atrio. The probe code is `ReadingsProbeService` in `app/src/debug/kotlin/sh/cappyt/atrio/probe/`. Evidence files are in `.scratch/checks/1.3/`: `s1-readings.log` (sections A to D) and `s5-fps.log`.

- Reads from an app and from the shell: `/proc/stat` is readable from the app process (a Java `File` read and `head -n 1 /proc/stat`) and from the shell. `service call SurfaceFlinger 1013` fails from the app process and from the shell with `Result: Parcel(Error: 0xffffffffffffffff "Operation not permitted")`. The Root Helper runs it (`s1-readings.log`, sections A and B).
- Reply of the Root Helper: `service call SurfaceFlinger 1013` returns `Result: Parcel(000338e8    '.8..')`. The counter is the first word, 8 hex digits (0x000338e8 is 211176). The rest is a dump of the same bytes, so a parser reads only the first word. In the wrapper of the client, the reply of `head -n 1 /proc/stat; service call SurfaceFlinger 1013` is `0|cpu  240075 14581 ...<0x1E>Result: Parcel(...)` (`s1-readings.log`, B, `b1`).
- Time of one call through the Root Helper: 25 to 33 ms for the two commands in the wrapper (5 calls). In the loop of 8 reads each second, 26 to 37 ms (32 calls, `s1-readings.log`, C), and 27 to 36 ms (24 calls, `s5-fps.log`). `service call SurfaceFlinger 1013` alone takes 12 to 14 ms, `head -n 1 /proc/stat` alone 11 to 12 ms, and an empty command 6 to 7 ms (flag `"0"`, no wrapper).
- Three clients at once: see [Root Helper](root-helper.md), section "Three clients at once". Each read took 27 to 36 ms while two other calls ran.
- Rate from two reads 1 s apart, with the stand-in game in front: 120.0 to 121.0 frames a second. The display runs at 120 Hz (mode 2, `min_refresh_rate` and `peak_refresh_rate` are 120.00001) and the stand-in draws at each vsync (124 frames a second in `dumpsys gfxinfo`). This is outside the range 55 to 62 (`s1-readings.log`, C, state `standin`).
- Rate with a game that draws 60 frames a second: 59.8 to 60.9 over 7 pairs of reads, inside the range 55 to 62. The game is `GameProbeActivity` with the extra `fps` 60 (`dumpsys gfxinfo`: 61 frames in 1 s). With `fps` 30 the rate is 29.9 to 30.9 over 7 pairs (`s5-fps.log`).
- Frame counter at idle: with the Hub in front the rate is 11.9 to 12.9 over 7 pairs (`s1-readings.log`, C, state `hub`).
- Windows over the game do not change the counter. With the bar window (not focusable, 640 x 120 px) the rate is 119.0 to 121.6. With the focusable window of type 2032 over the whole screen it is 120.0 to 121.1. The counter counts the frames that the whole screen shows, as the design section "Readings of the bar" says. It is not a count of the frames of the app in front. The game keeps rendering under the Overlay window (`s1-readings.log`, C).
- CPU load from the same pairs of reads: 7.2 to 8.9 % with the Hub in front, 12.2 to 13.9 % with the stand-in game in front (13.3 to 14.1 % with the bar window and 12.8 to 13.9 % with the Overlay window over it). With the game probe it is 7.2 to 8.6 % at 30 frames, 9.5 to 11.9 % at 60 frames and 12.8 to 14.0 % at 120 frames (`s1-readings.log`, C, `s5-fps.log`).
- Temperature: not needed: the design section "Readings of the bar" reads it with `readCpuTemperature()` of phase 1, so Atrio does not use the list of 18 sensor paths of Game Assistant.

## Network

- A `PATCH` to `https://www.mcretroid.com/gpcs/app/gamepad/` when the owner taps a "cloud scheme". It counts a download. The scheme list is local.

## What stops when the app is disabled

Per-app Touch Schemes, the scheme editor and the key test, the overlay and its readings, screen recording from the overlay, the `sys.sensor.ver` property, and the fan reset on screen off. The stored schemes stay in `configs.db`.

## Overlay: how the owner opens it, windows and input

Paths are under `.scratch/re/jadx/GameAssistant/sources/` unless noted. The settings dump is `.scratch/re/dev/now_secure.txt`. Window types and flags are decoded with `WindowManager.java` of AOSP 13.

### Opening

- The owner turns the floating icon on or off with the Quick Settings tile `custom(com.rp.gameassistant/com.ro.gameassistant.service.FloatingWindowTileService)`. It is in `sysui_qs_tiles` (settings dump, line 108). A tap toggles the preference that shows the icon (`com/ro/gameassistant/service/FloatingWindowTileService.java:55-61`). A long press of the tile opens a slider for the icon opacity (`:23-38`, `R0/n.java`).
- The floating icon `R0/o.java` sits at the right edge, centre height. A swipe to the left, or a drag, pulls out the drawer `AppDrawerView` (`BaseFloatingViewService.java` methods `i()`, `j()`, `o()`, and `BaseFloatingIconView.java`). Game Assistant has no key or button route to open the overlay.
- Game Assistant does not handle Home. It only reads `prevent_press_home_accidentally` inside its own key editor (see [input](input.md)).

### Windows

| View | Class | Type | Flags | Focus |
|---|---|---|---|---|
| Floating icon | `BaseFloatingIconView.java:119-128` | 2027 `TYPE_MAGNIFICATION_OVERLAY` | 552: `NOT_FOCUSABLE`, `NOT_TOUCH_MODAL`, `LAYOUT_NO_LIMITS` | none |
| Drawer | `com/ro/gameassistant/view/a.java:103-112` | 2010 `TYPE_SYSTEM_ERROR` | `NOT_FOCUSABLE`, `LAYOUT_NO_LIMITS`, `FULLSCREEN`, `DRAWS_SYSTEM_BAR_BACKGROUNDS`. The value is -2147482104 | none |
| Floating frame rate text | `R0/m.java:119-130` | 2027 | 8: `NOT_FOCUSABLE` | none |
| Opacity slider | `R0/n.java:103-113` | 2027 | 512: `LAYOUT_NO_LIMITS` | yes |
| Touch scheme editor | `R0/l.java:112-127` | 2027 | `NOT_FOCUSABLE`, `NOT_TOUCHABLE`, `NOT_TOUCH_MODAL`, `LAYOUT_IN_SCREEN`, `LAYOUT_NO_LIMITS`, `LAYOUT_IN_OVERSCAN` | none |
| Full screen layer | `R0/a.java:325-335` | 2002 `TYPE_PHONE` | `NOT_FOCUSABLE`, `FULLSCREEN`, `DRAWS_SYSTEM_BAR_BACKGROUNDS`. The value is -2147482616 | none |

- The drawer window is not focusable, and the drawer has no key handler. The drawer takes touch input only (grep over `com/ro/gameassistant/view` and `R0`: no `onKeyDown`, no `dispatchKeyEvent` except the slider `R0/n.java:69`).
- Gamepad input in the editor views does not use window focus. The views register an input listener at the [Controller Driver](controller-driver.md) binder, and they swallow events by returning true (`R0/s.java:80-110`, `R0/i.java:72`, `R0/a.java:62-66`). This is the only vendor example of gamepad input over a running app.
- The windows use the types 2027, 2010 and 2002. The app has the system uid (`android:sharedUserId="android.uid.system"` in the manifest), so it needs no overlay permission. Atrio has no such uid (see [framework](framework.md)).
- The window type 2010 makes `PhoneWindowManager` ignore Home while a window of that type has the focus. The drawer never has focus.

### Session actions of the drawer

- Screenshot, screen recording (`CaptureActivity`, `VideoRecordService`, a media projection), the Touch Scheme editor, the scheme on or off switch, the gamepad test, a guide, a link to the Streamlabs app, brightness and volume sliders, and a "do not disturb" switch (`AppDrawerView.java` method `onClick`).
- One drawer action runs `p060y0/g.java` (`AppDrawerView.java:549-556`). It force stops each running app that is not a system app, not persistent, not the app in front and not this app. It calls `killBackgroundProcesses` instead for a package in the exclusion preference, for the wallpaper and for the input method (`p060y0/g.java:216-275`). It stops no single app on request.
- The drawer has no "close the foreground app" action.

### To measure on the device

- How the owner pulls out the drawer with the buttons in a game: the drawer has no key route. Only the touch screen opens it.
- Whether the Home long press opens something while Game Assistant is on (it should not, see [input](input.md)).
- Whether touch on the Game Assistant icon and drawer reaches the game below, and how the game reacts to the type 2010 window.
- The drawer open time and the load of the four 2000 ms readers while a game runs.
