# Handheld Settings: behaviour to reproduce

What the vendor driver does on the RP6, for the driver of Atrio. The keys and the nodes are in [Handheld Settings](handheld-settings.md). Every fact is decompiled from firmware `RP6_V1.0.0.406` and not measured, unless a line says so. Paths are relative to `.scratch/re/jadx/RPSettings/sources`.


## 1. Fan, RP6 class `k` (extends `j` -> `d` -> `c`)
- Selection: `p054n1/b.java:644`, by `ro.product.model` = "Retroid Pocket 6" (`W0/f.java:118`).
- Nodes: duty `b.java:308`, state `:321`, RPM `:254` (root `cat`). Full scale is 50000 (`:266`).
- Duty by mode (`:285-304`): 0 -> 0. 1 -> 12000 (`:590`). 5 -> 25000 (`:325`). 6 -> custom. 4 and every other value -> -1: state becomes 1 and no duty is written (`:227`).
- Custom: `fan_speed` 0..100 -> `25000 + 25000 * v / 100`, integer division (`:298-303`, range `:626`). Below 0 or above 100: raw value, no upper clamp. A negative value writes no duty. Default 25000 (`Y0/a.java:273`).
- Order: state first (1, or 0 for mode 0). Only when that write succeeds: remove the loop callback, post the loop if the mode is 4, write duty (`:158-167`, `:213-220`). If the state write fails, the old loop and duty stay.
- Writes run on a pool with one thread per CPU (`Z0/e.java:31,56`), so two quick mode changes have no guaranteed order.
- Smart loop: first tick at once, next tick 4000 ms after the end of the tick (`:145`). It writes duty each tick, also when it is unchanged, and never state.
- If less than 2000 ms passed since class creation or since the last screen-on apply, the tick is skipped and retried after 1000 ms (`:116-118`, `trigger/l.java:176`).
- Zones: `/sys/devices/virtual/thermal/thermal_zone*`, lower-case `type` contains `cpu` or `gpu` (`b.java:120`, `Y0/e.java:51-53`). Both means are read each tick. `fan_thermal_management_area` = "CPU" uses cpu, any other value uses gpu (`b.java:127`).
- Value: raw -30..250 is used as degrees C, else raw/1000 if it is in that range, else the zone is dropped (`Y0/e.java:54-61,85`).
- Mean: arithmetic, in a map keyed by `type`: zones with the same type count once, last one wins (`:49-74`).
- Curve points (x,y): (0,20) (25,20) (45,20) (65,45) (85,70) (105,100) (MAX,100) (`Curve:40,196-226`). Linear mode is 1 and nothing changes it (`Curve:43`).
- Interpolation (`Curve:162-186`), float: t < 25 -> 0. t > 105 -> y of the 105 point. Segment limits are fixed at 25/45/65/85/105, upper limit inclusive.
- Rounding: the percent is truncated to int, then `50000 * pct / 100` (`b.java:127-128`), so duty moves in steps of 500. Example: 55 C -> 32.5 -> 32 -> 16000.
- The curve is cached at the first tick. The curve screen replaces the cache (`b.java:124,236`). A user curve is JSON (Gson) of the 7 points, fields `a` or obfuscated names (not resolved).
- The step functions `j()` of the class (15000..30000) are not used on the RP6 (`b.java:123`).
- Read errors:
  - `temp` IOException (EINVAL): value 0.0, which is valid and lowers the mean (`Y0/e.java:122-128`). `docs/device/device-facts.md` counts 28 of 95 unreadable zones; all 18 cpu zones are readable.
  - `type` IOException: zone ignored.
  - No matching zone: 0/0 = NaN -> percent 0 -> duty 0 with state 1.
  - Empty file (`readLine` null): exception, the tick ends before the re-post, and the loop stops until the next mode apply (`b.java:145-148`).

## 2. Fan events without a key change (`trigger/l.java`)
- App start: applies the mode at once, twice (once per key), with no delay and no screen check (`I1/b.java:129-137`). Then the sticky battery broadcast runs the charge logic. There is no BOOT_COMPLETED step for the fan.
- "Charging" = battery status 2 or 5, and `ChargingToAutoOpenFanPref` true (`:154-161`). It does not use `plugged`. At the 80 % limit the device reports `Discharging` (`device-facts.md`), so the app then sees "not charging" on the cable (inferred).
- Screen off (`:217-233`): blocks `FanProvider`. If charging: nothing else. If not: stops the loop, takes a 500 ms wake lock, applies mode 0 (state 0, duty 0). The mode-0 step is skipped when `mCurrFanModeForScreenState` is already 0.
- Screen on (`:314-320`): unblocks `FanProvider`. If not charging: after 500 ms restores the pre-charge mode if one is pending, then applies `fan_mode` (`:174-186`). Skipped when `is_quick_set_performance_and_fan_enable` is 0 (default 1, `Y0/a.java:287`). If charging: nothing.
- Charging starts, or `plugged` type changes while charging, setup complete (`:87-103`): cancels the pending screen-on apply, writes `fan_mode` 4, applies it, broadcasts `settings.notify.update.fan.ui.action`, stores the old mode. It also runs with the screen off. A type change stores 4 as the old mode.
- Charging ends (`:105-118`): screen on -> writes and applies the old mode at once. Screen off -> runs the screen-off path; the old mode returns at the next screen on.
- A mode or `fan_speed` change by the user while charging clears the stored mode, so nothing is restored (`:280-285`).
- `ACTION_SHUTDOWN`: applies mode 0 (`:322`). User switch: applies the mode again (`:168`). Preference change: runs the charge logic again (`:330-336`).
- Vendor defects: the state variable is set only by the screen-on apply and the screen-off write. If it is 0 (mode was 0 at screen on, or screen on while charging) and a mode starts the fan later, the next screen off stops the loop but leaves the fan on at the last duty (`:222-226`). Screen off within 500 ms of screen on does not cancel the pending apply, so the fan starts with the screen off.

## 3. Charge
- Limit (`trigger/C0186b.java:15-31`): at app start and on a key change only, no screen or battery events. Order for `charging_limit_power_limit` 0: `force_5v` 0, then `soh_protect` 1. For 1: `soh_protect` 0, then `force_5v` 1. Any other value: no write. Defaults: limit 0, power limit 0 (`Y0/a.java:300-301`).
- Separation (`trigger/C0187c.java`): `usb_charge_now` = 0 when the key is 1, else 1 (`:117`). Written at start and on a key change (`:134-139`).
- Screen off: writes 1 only if the key is 1 (`:46-51`). Screen on: always writes per the key, no delay (`:67-69`).
- Battery event: only with the screen on and a new level percent (`:56-63`). It writes per the key, or cuts if `persist.is.auto.charging.separate` is true, status is 2 or `plugged` is not 0, and level >= `set_value_to_auto_charging_separate` (`:105-112`). The auto cut does not change the key.
- Reset: key to 0 on `ACTION_SHUTDOWN` and `REBOOT`, with no direct node write (`:71-73`). `POWER_CONNECTED` and `POWER_DISCONNECTED` have cases but are not in the filter (`:94-101`).
- `UsbConnectedTrigger.java`: writes no hardware node. It shows the USB mode dialog (`notice_me_when_usb_connected`, `:142`). The 60 C warning on `thermal_zone82` runs only on "Snapdragon 865" (`:139`, `W0/f.java:69`).

## 4. Haptics (`trigger/VibrateStrengthTrigger.java`)
- Key `vibrate_strength_value`, float, default 0.6 (`Y0/a.java:247`). Node `/d/haptics/user_vmax_mv` (`:98-99`). Values 0.2 -> 700, 0.6 -> 1000, 0.9 -> 1300, 1.0 -> 1600 (`:103-106`).
- No clamp, no interpolation: exact float lookup. Any other value sends `echo null > node` (`:123`). Applied at start and on a key change only.

## 5. Stick LEDs (`p057o1/c.java`, `J1/b.java`)
- Write order: left enable, right enable, left brightness, right brightness (`c.java:24-30`). Format `1-R:G:B`, decimal, each channel `(int)(channel * brightness)`, no clamp (`:12`). Brightness is also written when enable is 0.
- Defaults: enable `0,0`, colour `#2BE0D8,#2BE0D8`, brightness 0.5 (`Y0/a.java:276-280`). A bad colour or a missing comma throws before the first write, except a missing second enable value, which throws after left enable.
- Screen off: writes 0 to both `enable` nodes, no brightness, at once (`c.java:17-28`). Screen on: full apply after 500 ms (`J1/b.java:33-39`). Screen off does not cancel this apply, and a key change with the screen off turns the LEDs on. Start applies three times.

## 6. Write method

| Nodes | Method |
|---|---|
| Fan `state`, `duty`; LED `enable`, `brightness` | Direct file write, `L1/d.java:15-57`. Fan writes run async; the four LED writes run in sequence in one pool task |
| `limit_capacity_charge`, `force_5v`, `soh_protect`, `usb_charge_now`, haptics | Root Helper `echo` only (`W0/b.java:52`), no retry, no result check |

- Direct write: if the file is missing, no write, result false. If it is not readable and writable, root `chmod 666` first. Then up to 20 attempts, 50 ms apart (about 1 s). There is no root write as a fallback.
- Charge writes run on the main thread. The haptic write runs on the pool.
# Start, input, swap and video output

`T/` is `com/ro/settings/trigger/`, `App` is `com/ro/settings/application/SettingsApplication.java`, `VM` is `com/ro/settings/utils/VideoOutputPortStatusMonitor.java`, `Keys` is `Y0/a.java`.

Model checks on the RP6 (`W0/f.java`): `s()`, `u()` and `a()` are true. `h()`, `E()`, `D()`, `d()`, `f()` and `g()` are hardcoded false. The checks for other models are false.

## Parts that do nothing on the RP6
- Equalizer: it never runs on the RP6. `i()` is `!D() && E()`, which is always false (`com/ro/settings/activity/equalizer/EqualizerConfigController.java:186`).
- `action_external_game_pad_connect_status`: `ExternalGamepadConnectTrigger` is never instantiated, and no decompiled app sends the broadcast. The automatic style 2 is dead code.
- `persist.sys.gamepad.select/start/back/home`: set only on the model "2S" (`L1/b.java:17`), not on the RP6.
- `vled_enable`: written only when `f()` or `d()` is true (`VM:120,134`), so never on the RP6.
- The M1, M2 and Back rows write `remap_custom_to_m1_value`, `remap_custom_to_m2_value` and `remap_custom_to_back_value` (`com/ro/settings/preference/input/M1M2DefinePreference.java:35-39`).
- `FanProvider` setters do not store `fan_mode` (`p054n1/a.java:54-66`; `n1.b` has no write of the key).
- Dead zones: the Controller Driver saves them, but its Java code never reads them back. Its constructor restores only calibration and sensitivity (`RsMapping/sources/com/ro/mapping/core/AppMapping.java:71-81`). I did not check its native code for this.

## 1. Start and boot

Process start (`App:138-198`), in order:
1. Video monitor object, mouse mode manager (`p078v1/a.java:119`), then `ServiceManager.addService("SettingsController")` (`com/ro/settings/external/ExternalControlManager.java:197`).
2. Read `/mnt/vendor/retrostation/dead_zone_data` (`LeftJoystick=`, `RightJoystick=`) into the two stick dead zone keys, if the file exists (`W0/i.java:23-49`).
3. Bind `com.ro.mapping.action.MAPPING_SERVICE` (asynchronous).
4. Only if `sys.boot_completed` != 1: disable the BOOT_COMPLETED receivers of the packages in `auto_run_disabled_packages` (default empty). They are enabled again at BOOT_COMPLETED (`App:71-113,155`, `T/BootCompleteTrigger.java:54-59`).
5. Build the triggers. RP6 extras come first (`D1/a.java:26-44`): haptics, trigger mode, LEDs, DP switch (`V1.c`), charge limit, charge separation. Then the common list `App:162-191`. The native video monitor starts on a worker thread at `App:177`.
6. Register each trigger. A settings observer applies its key once at registration (`I1/b.java:115-137`). `V1.c` does not (`V1/c.java:212`).

When the binder connects (`p022f1/e.java:138-164`): pending code 4 (normally none), 6, 32, 33, then 2 for each listener. Then 12 for both sticks, 6 again, and 27 (`App:116-120`). Code 27 retries every 500 ms until the bind (`e.java:112-116`). Death of the binder calls `System.exit(0)` (`e.java:60-63`).

BOOT_COMPLETED, receiver priority -1000 (`T/BootCompleteTrigger.java:50-64`):
1. Boot counter file `BootCompleteInfo` under `/mnt/vendor`, with serial, count and build (`com/ro/settings/application/BootCompleteInfoProp.java:112-172`).
2. Log capture, only if `persist.boot.start.obtain.log` is true.
3. Haptic strength, swap job after 10000 ms, a local calendar account, DP audio node (`D1/c.java:44-50`).
4. Codes 12 (0, 1) and 14 (0, 1). Code 14 has no other automatic trigger.
- `close_screen_when_output_video` and `enforce_switch_selinux` are applied a second time (`T/p.java:19`, `T/C0190f.java:13`).
- `enforce_switch_selinux` defaults to false: the app runs `echo 0 > /sys/fs/selinux/enforce_start` at each start and boot (`T/C0190f.java:19`).

## 2. Controller Driver calls

Client stub: `p018e1/a.java`. Each call starts with the interface token `com.ro.mapping.sdk.IServerApi`. Codes 6 and 7 are one way.

| Code | Arguments | Trigger, defaults |
|---|---|---|
| 2 / 3 | strong binder, string array / strong binder | Home guard `HOME`; M1 app launch `M1`; `SELECT`+`START` held 10 s opens the input screen (`T/r.java:42-74`) |
| 4 | int 1, GamepadConfig | Mouse mode only |
| 6 | int 1, GamepadConfig | Bind, and changes of `flip_button_layout`, `no_create_gamepad_button_layout`, M1, M2 or Back keys (`T/m`, `C0188d`, `u`, `v`, `C0185a`) |
| 7 | none | Opening the input screen (`com/ro/settings/activity/InputControlActivity.java:143`) |
| 12 | int stick (0 left, 1 right), float | Bind, boot, dialog. Default **0.05** on the RP6 (`Keys:277-278`), dialog range 0 to 50 (`p050m1/g.java:73-78`) |
| 13 | int stick, reply float | Dialog |
| 14 | int trigger (0 L2, 1 R2), float | Boot, dialog. Default 0.15 (`Keys:292-294`) |
| 27 | string | With every code 6. `None Controller` if no-gamepad is 1, else `X-Box Controller` if flip is 1, else `Retroid Pocket Controller` (`L1/b.java:9-35`) |
| 28 / 29 | reply SensorConfig / int 1, SensorConfig | Gyro dialog only, never at boot |
| 32 / 33 | int 0 or 1 | `trigger_input_mode`: 32 on for 0 or 2, 33 on for 1 or 2. Default 2, both on (`T/C.java:13-15`) |
| 36, 37, 38 | none, none, int + string | Input device list screen |
| 30, 39 to 42 | | 30 has no caller. 39 and 40 are not used by the RP6 fan class. 41 and 42 belong to the virtual joystick, hidden on the RP6 |

- Stick sensitivity (9, 10): this app has no call. The driver restores its own stored value.
- Both dead zone dialogs also rewrite `dead_zone_data` (`W0/i.java:121`).

Parcel layouts (`com/ro/mapping/base/config/`):
- GamepadConfig: string id, map titles, map descriptions, byte builtIn, byte readOnly, int type, float alpha, int toolbarLocation, long created, long modified, int version, string packageName, then typed lists joystick, key, macro, mouse. `downloadCount` is not in the parcel.
- Element base (`InputConfig.java:55-60`): string name, int type, int touchCenter, int touchRadius, int sensitivity, byte hideFromUi.
- KeyConfig adds (`:47-58`): int targetCode, speed, width, duration, combType; 4 bytes exclusiveJoystick, reverseJoystick, reverseJoystick1, followTouchIndicatorPosition; float minEffectiveRadiusPercentage; strings macroName, macroCancellationKey.
- JoystickConfig adds (`:52-61`): int speed, duration, mouseMode; 2 bytes reverse; int swipeData; float minEffectiveRadiusPercentage; byte followTouchIndicatorPosition.
- SensorConfig (`:55-63`): byte enable, string codeName, int target, radius, center, xMin, yMin, xOffset, yOffset. Reset value: false, `L1`, 0, 50, 1, 1, 1, 0, 0.

Code 6 content (`com/ro/mapping/sdk/config/StandardGamepadConfig.java`, `FlippedGamepadConfig.java`):
- Header: id `gamepad`, or `flipped_gamepad` when flip is 1. builtIn 1, readOnly 1, alpha 1.0, created 1, modified 1, other numbers 0, packageName null, macro and mouse lists empty.
- Joysticks, radius 1500: `LEFT_JOYSTICK` type 2001 center 15008000; `RIGHT_JOYSTICK` type 2002 center 85008000.
- Keys, type 2001, radius 850, `name=targetCode@touchCenter`: `UP=19@15003500`, `DOWN=20@15005500`, `LEFT=21@9004500`, `RIGHT=22@21004500`, `L1=102@9001350`, `L2=104@15001350`, `L3=106@21001350`, `R1=103@79001350`, `R2=105@85001350`, `R3=107@91001350`, `SELECT=109@44008750`, `START=108@56008750`, `HOME=3@44007200`, `M1=98@92504000`, `M2=101@92504000`, `BACK=4@56007200`.
- Every element has hideFromUi 1 and sensitivity 1000100. The other fields are 0 or null.
- The M1, M2 and Back codes are the defaults of their three keys. 0 means None.
- Neither list holds A, B, X or Y. The two configs differ only in id and titles. The driver reads the flip key itself (`AppMapping.java:150-154`).
- The driver adds a fallback element only when the active config has no element with that name (`AppMapping.java:204-217`, `RsMapping/sources/q0/d.java`).

M1 app launch: if `remap_start_app_to_m1_value` is not `None`, each M1 event starts the package and is consumed, with no press check (`T/u.java:21-30`). Its settings row is hidden on the RP6 (`p030h1/a.java:59`).

Mouse mode (`global_gamepad_to_mouse_mode`, default false):
- On change to 1: `key_adapter_enable` set to 0, then code 4 with the mouse config. On change to 0: code 4 with an empty config, old `key_adapter_enable` restored (`T/B.java:179-198`).
- The config file is `global_mouse_mode_config.json` in `<external storage>/<ro.product.vendor.model>_Settings/` (`p078v1/a.java:32,127`).
- With the mode on: screen on while locked sends the empty config; unlock sends the mouse config (`T/MouseModeScreenTrigger.java:32-44`).
- The shortcut keys default to empty on the RP6, so no listener is registered.

## 3. Swap file

Source: (`D1/c.java:16-38`, `com/ro/settings/preference/advanced/VirtualRamSwapPreference.java:178-211`)
- It runs once per BOOT_COMPLETED, after 10 s, as root commands through `PServerBinder` code 0 (`W0/b.java`).
- `virtual_memory_mode` 1 on the RP6. If the file exists: `swapoff /data/swap.img`, `rm -f /data/swap.img`. Then always: `dd if=/dev/zero of=/data/swap.img bs=1G count=4`, `mkswap /data/swap.img`, `swapon /data/swap.img -p 0`, key set to 1. So **4 GB is rewritten at every boot**.
- Mode 0 (default) or 2: nothing at boot. Turning it off in the UI: `swapoff`, `rm -f`, key 0.
- Only if `/dev/block/zram0` is missing: the same sequence on `/data/zram0`, 4 GB. The RP6 has zram0.
- There is no check of free space or of the command result.

## 4. Video output

Events: a native thread reads kernel uevents (netlink socket). In the RP6 branch (disassembly of `libnative.so`, 0x14e4 to 0x15ac), `name=DP-1` with `status=connected` or `status=disconnected` reports DP, and `hdmi_audio` with `SWITCH_STATE=1` or `0` reports HDMI. At start the app also reads `card0-DP-1/status` (`VM:166-168`).

| On the RP6 | Connect | Disconnect, and process start with no cable |
|---|---|---|
| Screen, `close_screen_when_output_video` 1 (default) | `bl_power` 1, then `en_backlight` 0 | `en_backlight` 1, then `bl_power` 0, sent twice |
| Screen, key 0 | Stays on | Same |
| Properties | `persist.sys.hdmiisconnect` 1, `sys.dp.isconnect` 1, `persist.prevent.hdmi.state.connecting.reboot` true | 0, 0, false |
| `Settings.Global lid_behavior` | 0 | 1 |
| `keep_screen_on` | 1 if `no_auto_sleep_when_output_video` (default 1) | 0 |
| `force_landscape` | Value of `force_landscape_when_output_video` (default 1) | Value before the connect |

- Sources: `VM:81-142,172-189`, `T/VideoOutputStatusNoticeTrigger.java:91-109`, `T/AutoEnableKeepScreenOnTrigger.java`, `T/ForceLandscapeWhenOutputVideoTrigger.java:28-35`.
- Broadcasts: `com.ro.action.HDMI_STATUS_CHANGED` (permission `com.ro.permission.RECEIVE_VIDEO_OUTPUT_PORT_CHANGE`) and `com.ro.action.HDMI_OR_DP_STATUS_CHANGED` (extras `is_connected`, `is_dp`, `is_notice`).
- `force_landscape` 1 adds a 1x1 landscape window of type 2027, and calls `setFixedToUserRotation(id, 2)` on each other display (`T/n.java:30-75`).
- `/sys/class/dp_control/dp_state/state`: 0 at screen off and shutdown, 1 at 500 ms after screen on, also with no cable (`V1/c.java:178-184,249-252`). A change of `secondary_screen_power_switch` writes its value.
- DP audio at boot: `echo 0 > sys/devices/platform/soc/soc\:extcon-demo/state` while the app preference is true (default) (`p087y1/a.java:10-11`).
- Not on the RP6: `lcdbl` nodes, `vled_enable`, `extern_display_close_screen`, `persist.sys.dp_sound_output`. `panel1-backlight` is written only with a second internal display.
- The framework skips the brightness animation while `persist.sys.hdmiisconnect` is not 0 (`services/sources/com/android/server/display/DisplayPowerController.java:2432`).

## 5. Keys and defaults

Source: (`Keys:190-304`)

| Key | Default | Effect when the key was never set |
|---|---|---|
| `prevent_press_home_accidentally` | **true** | **Active.** Consumes a Home press unless one was consumed in the last 2000 ms, and shows a toast |
| `process_limit` | -1 | `setProcessLimit(-1)` at start, the standard limit (`T/z.java:16`) |
| `keep_screen_on` | false | None |
| `auto_clean_processes` | false | None |
| `my_equalizer_enable`, `my_equalizer_presets` | false, 1 | None, dead on the RP6 |
| `virtual_memory_mode` | 0 | None |

- Home guard exceptions: any HOME activity, activities with the action `settings.atcion.prevent.press.home.accidentally`, and the two `GamepadTestActivity` of Game Assistant and FactoryTest (`T/y.java:46-101`).
- `keep_screen_on` is a wake lock of level 10 (screen bright). With no video output the app resets the key to 0 at process start, boot, and every screen on or off (`T/AutoDisableKeepScreenOnTrigger.java:13-39`).
- Process cleaner: at screen off, an alarm after `auto_clean_processes_delay` minutes (default 0), cancelled at screen on. It calls `forceStopPackage` on running non-system apps, except the ignored list, the keyboard, and the foreground app unless `allow_clean_foreground_process` is 1 (`com/ro/settings/service/CleanProcessService.java:23-34`, `W0/e.java:20-37`).
- The dump holds explicit values for `prevent_press_home_accidentally`=1, `auto_clean_processes`=0 and `virtual_memory_mode`=1. It has no `process_limit`, `keep_screen_on`, equalizer, dead zone, remap or `trigger_input_mode` key.

## 6. `SettingsController`
- Game Assistant is the only active client found. It uses `FanProvider` 2 s after screen on (per-app or global fan mode, custom duty) and at screen off (mode 0) (`GameAssistant/sources/com/ro/gameassistant/receiver/ScreenStateReceiver.java:23-88`). Without the service each call does nothing and the duty read returns 0, with no crash (`GameAssistant/sources/p058x0/a.java:35-110`).
- Retroid Launcher has the client class, but nothing uses it (`FanModeSet.java:19`).
- The framework calls codes 1024, 2048 and 4096 only when `ro.settings.burn_in.protection.enable` is true (`services/sources/com/android/server/wm/WindowManagerService.java:2397`). It is false in the dump.
- `InputProvider`, `LightProvider` and `PreformanceProvider` are empty stubs (`p060p1/i.java`, `p060p1/j.java`, `p057o1/a.java`). `DP Screen` returns null.
- System UI does not call the binder. It listens to the app's broadcast `settings.notify.update.fan.ui.action` to refresh the fan tile (`SystemUI/sources/com/android/systemui/qs/tiles/FanTile.java:178`).
- Not checked, because they are not decompiled: FactoryTest, FOTA, SetupWizard.