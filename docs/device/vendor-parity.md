# What Handheld Settings has and Atrio does not

Decompiled from firmware `RP6_V1.0.0.406` and not measured, unless a line says so. "Guess" marks a guess. Paths start at the repo root. `docs/device/vendor-driver-behaviour.md` holds what Atrio applies already.

## Fan curve, equalizer and inventory

**Paths.** RPSettings files are relative to `.scratch/re/jadx/RPSettings/sources/`.
- `Curve`, `FanAct` = `com/ro/settings/activity/fan/FanTempControlCurve{View,ConfigActivity}.java`
- `EqC`, `EqA`, `EqV` = `com/ro/settings/activity/equalizer/EqualizerConfig{Controller,Activity,View}.java`
- `P/` = `com/ro/settings/preference/`, `RP/` = `com/rp/settings/preference/`, `Keys` = `Y0/a.java`, `xml/` = `../resources/res/xml/settings_*.xml`
- Atrio files are relative to `app/src/main/kotlin/sh/cappyt/atrio/`

### 1. Fan curve editor
- **Points:** 7 stored, at x = 0, 25, 45, 65, 85, 105, MAX_INT (Curve:40). Only indexes 1 to 5 can be dragged (Curve:555-567, 729).
- **X axis:** fixed. A drag changes only y (Curve:733). Nothing adds or removes a point, and `setPoints` ignores a list of another size (Curve:768).
- **Y axis:** integer percent, step 1, clamped to 20..100 (Curve:730, limits 836-861). The user cannot set a point below 20 %. Below 25 C the duty is still 0 (Curve:164).
- **Between points:** no limit. A curve that falls is allowed (Curve:728-738).
- **Last point:** a drag of the 105 C point also writes the MAX point (Curve:734-736).
- **Input:** touch only, with a pick radius of 2 x the point radius (Curve:562, 718-752). I saw no key handler.
- **Live preview:** each release sends the unsaved points to the fan loop (Curve:746-750, FanAct:473-477). Leaving the screen puts the saved curve back (FanAct:425).
- **Save:** writes the key, then applies (FanAct:266-277). **Reset:** deletes the key, sets the unit to C, loads the defaults (FanAct:248-263). Reset does not touch the CPU/GPU source.
- **Mode:** the screen never changes `fan_mode`. If it is not 4, it shows a toast that asks for Smart (FanAct:240-245).
- **Default y:** 20, 20, 20, 45, 70, 100, 100 (Curve:211-222).
- **Storage:** `config.xml` of the app, a string. Fields are named `a` (C) and `b` (percent), checked in smali, with no Gson annotation. This resolves the open point in `vendor-driver-behaviour.md`. Format, inferred from the Gson defaults: `[{"a":0,"b":20},{"a":25,"b":20},...,{"a":2147483647,"b":100}]`.
- **One curve for both sources:** one key (Curve:197). The source is the separate key `fan_thermal_management_area` (FanAct:167-175).
- **Also on the screen:**
  - C/F switch, display only, boolean `fan_temperature_control_curve_unit`, default C (FanAct:62, 285).
  - Live CPU and GPU temperature, percent and duty (FanAct:86-163).
  - CPU and GPU stress test buttons, stopped on pause (FanAct:364-387, 434-456).
- **Atrio difference:** the curve is a constant (`driver/FanRules.kt:22`). Above 105 C Atrio gives the maximum duty (`FanRules.kt:28`); the vendor gives y of the 105 point (Curve:168-169). They differ only with a user curve.

### 2. Equalizer
`vendor-driver-behaviour.md` already says that it never runs on the RP6. Smali confirms that `D()` and `E()` return the constant 0, so the gate `!D() && E()` (EqC:186-187) is false on every model in this build.

- **Not reachable in the UI:** `EqualizerPreference` is in no preference XML, and it hides itself (`P/vibrate/EqualizerPreference.java:15-18`). The activity is exported with action `action_equalizer_config` (`../resources/AndroidManifest.xml:77-86`). With the gate closed it has 0 bands (EqC:37-40).
- **So parity needs no equalizer.** The rest describes the dormant code.

| Topic | Fact |
|---|---|
| Screens | One activity with 2 layouts by aspect ratio, limit 1.35 (EqA:712). On/off switch, 7 buttons, band graph, test player with previous, play, next (EqA:409-471) |
| Class | `android.media.audiofx.Equalizer(-1, 0)`: priority -1, session 0, the global output mix (EqC:32). No DynamicsProcessing, HAL parameter or root command in EqC |
| Bands | Count and centre frequencies come from the effect at run time (EqC:38, 58) |
| Gain | Integer -10..10, step 1 (EqC:102, EqV:436). Level = gain / 10 x the band level limit of the effect (EqC:134-151) |
| Keys | `Settings.System`: `my_equalizer_presets` int, default 1; `my_equalizer_enable`, default 0 (Keys:303-304) |
| Custom | `config.xml`, `custom_equalizer_config` = `{"bands":[{"freq":Hz,"gain":int}]}` (EqV:440-455, EqA:382). A drag works only in preset 7 (EqA:387), and applies and saves on release (smali) |
| Output | No code for speaker, headphones or Bluetooth in the three classes |
| Boot | Applied at each process start (`com/ro/settings/application/SettingsApplication.java:197`). No boot job. Only the open screen observes the keys (EqA:794-795) |
| Process | The effect object is a static field (EqC:27-34). Android releases an effect with its process (platform knowledge, not in this code) |

Preset gains, from `../resources/assets/equalizer_config/*.json`. The 32, 62 and 125 Hz bands are 0 in all presets.

| Preset | 250 | 500 | 1k | 2k | 4k | 8k | 16k |
|---|---|---|---|---|---|---|---|
| 1 Balance | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 2 Bass boost | 5 | 4 | 0 | -1 | -1 | -1 | -1 |
| 3 Soft | 2 | 1 | -1 | -2 | -2 | -3 | -5 |
| 4 Vital | 5 | 4 | 1 | -1 | 1 | 4 | 5 |
| 5 Distinct | -1 | 0 | 1 | 4 | 2 | 0 | 2 |
| 6 Treble boost | -2 | 0 | 1 | 0 | 1 | 4 | 5 |

- **Guess:** the presets expect a 10-band effect. With fewer bands the fallback by index overruns the array, the exception is caught, and nothing applies (EqC:98-115).
- **Only a device measure shows:** the band count, frequencies and level range on the RP6, whether session 0 works there, and its effect on each output.

### 3. Inventory
Pages shown on the RP6: Power saving, Connect TV, Charging, Vibration, USB, Status bar, Input, Mouse, Google, Advanced (`D1/f.java:120-139`). "Missing" means that Atrio had no code for it before the change `add-vendor-parity`. The table "Rows, keys and who applies them" in the `design.md` of that change has the rows that Atrio offers.

**Missing**

| Function | Key or mechanism | Evidence |
|---|---|---|
| Fan curve editor | see section 1 | Atrio only opens the vendor screen, and hides the row without the app (`devicepage/DevicePageModel.kt:51,144`) |
| Sensor Config (gyro) | binder codes 28, 29: switch, 6 sliders, 2 key pickers | `p050m1/h.java:61-69`, shown by `s()`: `com/ro/settings/activity/InputControlActivity.java:89` |
| Mouse mode: switch, shortcut, control mapping, speed, help | `global_gamepad_to_mouse_mode`, `first_` and `second_gamepad_to_mouse_key`, JSON file | `xml/mouse_mode:3-7`. Rows 2 to 5 show only with the mode on. Atrio only reads the key (`OverlayService.kt:200`) |
| Set the video output method (8 modes) | `persist.vendor.dp.select`, `.hdisplay`, `.vdisplay`, `.fps`; RDS mode: `persist.panel.rds.orientation` | `RP/connecttv/MultiVideoOutputModePreference.java:13`, `P/connecttv/MultiBaseVideoModePref.java:54-63` |
| Force landscape: TV row and quick tile | `force_landscape_when_output_video`, `force_landscape` | `xml/connect_tv:5`, manifest:161-168 |
| Keep screen on: quick tile | `keep_screen_on`. Reset at each screen on or off with no display (`com/ro/settings/trigger/AutoDisableKeepScreenOnTrigger.java:16-31`) | manifest:151-158 |
| Clean process when standby, foreground, delay, ignored apps | `auto_clean_processes`, `allow_clean_foreground_process`, `auto_clean_processes_delay`, `auto_clean_ignored_packages` | `xml/power_saving:3-6`. Rows 2 to 4 show only when on |
| Background process limit | `process_limit`, -1..4, `setProcessLimit` | `com/ro/settings/trigger/z.java:16` |
| Network speed in the status bar | `status_bar_network_speed`, read by System UI (`NetworkSpeedIndicatorView.java:62`) | `P/statusbar/StatusBarNetworkSpeedPreference.java:17` |
| Notify on USB, dialog "Use USB for" | `notice_me_when_usb_connected` | `com/ro/settings/trigger/UsbConnectedTrigger.java:41,142` |
| New Controller Takeover Mode | `persist.sys.handle.mode`, needs a restart. The string is in `librsinput.so` of the Controller Driver | `P/input/HandleConnectionModePreference.java:12-22` |
| Disable joysticks | Not stored, a static flag | `InputControlActivity.java:104-114` |
| Select + Start for 10 s opens Input control | binder listener | `com/ro/settings/trigger/r.java:42-74` |
| Disable apps | package manager | `xml/advanced:8` |
| Whitelist application | `app_whiteList`, `display_app_whiteList`. The framework reads the first (`ActivityManagerService.java:13384`) | `P/advanced/AppWhiteListPreference.java:28-41` |
| Exclude key focus | `EXCLUDE_KEY_FOCUS_LIST`. No reader found in the decompiled apps | same file |
| Play boot music | `persist.sys.bootanimation.audio` (0 in the dump) | `P/advanced/BootanimationIsPlayAudioPreference.java:14-25` |
| Force SELinux | `enforce_switch_selinux` | `P/advanced/EnforceSwitchSelinuxPreference.java:13-24` |
| Run script as Root | file screen | `xml/advanced:21`. Atrio has its own commands, stored as text |
| Re-enter Setup Wizard, factory test, Factory settings (password) | intents | `xml/advanced:16-18`. Factory settings lists "Copy log" (`persist.boot.start.obtain.log`) |
| Enable Google services, Register Google services | package list, GMS database | `W0/a.java`. The second row shows only with Google services on (`S1/d.java:50`) |
| Bottom home bar (row in Android Settings) | `is_display_navi_secondary_home`, `Settings.Global hide_nav_bar` | `com/ro/settings/provider/b.java:108-128` |
| Show Factory settings (row in Android Settings) | `sys.is.display.factory.setting`. No reader found | `com/ro/settings/provider/c.java:14-24` |
| Toast on display connect or disconnect | none | `com/ro/settings/trigger/VideoOutputStatusNoticeTrigger.java:106` |

**Covered in part: Atrio applies the stored value but has no control for it**

| Function | Key | Note |
|---|---|---|
| M1, M2, Back mapping | `remap_custom_to_{m1,m2,back}_value` | 21 choices for M1 and M2, 20 for Back, 0 = None (`P/input/M1M2DefinePreference.java:57-84`) |
| Joystick dead zone | `left_`, `right_joystick_dead_zone_radius` | 0..50 % on the RP6 (`p050m1/g.java:73-78`) |
| L2/R2 dead zone | `l2_`, `r2_dead_zone_radius` | 5..50 % (`p050m1/f.java:42-45`) |
| Vibrator strength | `vibrate_strength_value` | 4 levels and a Test button (`P/vibrate/VibrateStrengthPreference.java:53-149,229`) |
| Charging limit: power choice | `charging_limit_power_limit` | Applied in `driver/NodeRules.kt:16-19`. The 80 % switch is covered |
| Virtual RAM Swap | `virtual_memory_mode` | Off or 4 GB (`P/advanced/VirtualRamSwapPreference.java:146-176`). Atrio has no path that turns it off |
| Turn off the screen on TV, No auto sleep | `close_screen_when_output_video`, `no_auto_sleep_when_output_video` | `HardwareDriver.kt:285-291` |
| DP sound output | app preference `DPAudioOutputSwitchPreference` | Atrio always sends the audio to the display, once per start (`HardwareDriver.kt:123`) |
| Fan while charging | app preference `ChargingToAutoOpenFanPref`, default on | Atrio always does it (`driver/FanRules.kt:69`) |
| Gamepad test | action `settings.atcion.start.gamepad.test` | Atrio opens the Game Assistant screen, and hides the row without that app |

**Covered:** charge limit 80 %, charge separation, controller style, L2/R2 mode, Home protection. Home protection is a setting of Atrio, not the vendor key (`overlay/HomePress.kt:38`).

**Not shown or dead on the RP6**
- Lock (`f.y()`), Control screen driver noise (`P/advanced/PwmControlPreference.java:17`), virtual joystick rows, `KeyDefinePreference`, `M1DefinePreference`.
- OLED Screen Protection: `ro.settings.burn_in.protection.enable` is false in the dump.
- Handle takeover list: needs `persist.sys.is.display.input.list`.
- The tile "Expand screen power" is `enabled="false"` in the manifest. The controller style and trigger tiles are not in the manifest.
- In no XML: app auto launch, charging LED brightness, automatic separation, auto disconnect, `SelectResolutionPreference`, equalizer.
- Joystick calibration: the row exists, but no decoded app handles its action (already in `handheld-settings.md`).

**Only a device measure shows**
- The effect of "OLED Ultra Black Mode" on the picture. Its node `/sys/class/enhance_color_class/enhance_color_device/enhance_color` exists on the RP6 and reads 0 (measured on 2026-12-25), so the vendor row shows (`P/advanced/OLEDMuraFilterPreference.java:33-35`).
- The effect of the `persist.vendor.dp.*` modes, the takeover mode, the boot music and the key focus list. Their consumers are native or were not found.

## Buttons, sticks and mouse mode

Prefixes:
- `R` = `.scratch/re/jadx/RPSettings/sources`
- `X` = the same tree, `RPSettings/resources/res`
- `M` = the same tree, `RsMapping/sources/com/ro/mapping`
- `SO` = the same tree, `RsMapping/resources/lib/arm64-v8a/librsinput.so`, with code addresses
- `act` / `pref` / `trig` = `R/com/ro/settings/{activity,preference,trigger}`

### 1. Button remapping
**Model checks.** On the RP6 `W0.f.u()`, `s()` and `a()` are true. `k()` ("2S"), `n()`, `h()` and `v()` are false (`R/W0/f.java:37,65,77,89,109-119,122`). The Input page list is `X/xml/settings_input.xml`.

**M1, M2 and Back rows: RP6 yes** (`pref/input/M1M2DefinePreference.java:30-44`)
- One single-choice dialog. The choice is stored at once, with no save button (`:99-112`).
- Choices in order (`:57-84`): Default (98, 101 or 4), Mode 110, APP_SWITCH 187, HOME 3, SELECT 109, START 108, BACK 4 (absent in the Back row), A 96, B 97, X 99, Y 100, L1 102, L2 104, L3 106, R1 103, R2 105, R3 107, DOWN 20, UP 19, LEFT 21, RIGHT 22, None 0.
- The store is `Settings.System`, user -2 (`R/Y0/f.java:91-95`). Observers then send code 6 with a new fallback config, then code 27 (`R/L1/b.java:26-34`).
- This app has a stub for code 30 (`R/p018e1/a.java:129-136`), but I found no caller of its wrapper. In the driver, code 30 only creates or destroys the virtual keyboard (`SO 13d90 -> 27fd0`).
- Device measure: whether 3, 4, 110 and 187 from M1 or M2 reach Android.

**"All other buttons" dialog: RP6 no** (`pref/input/KeyDefinePreference.java:123`, needs "2S")
- Rows SELECT, START, HOME, BACK. Linux codes: 314, 315, HOME 102, BACK 158, Mode 316, APP_SWITCH 580, None 0 (`:97-115`).
- Keys `remap_custom_to_{select,start,home,back}_value`, defaults 314, 315, 102, 4 (`R/Y0/a.java:249-252`). They are applied as `persist.sys.gamepad.*` (`R/L1/b.java:16-22`).
- The native reader runs only for device type 6 (`SO 13950-13958`). The RP6 is type 18 (`SO 23a44-23bd4`).

**M1 "Start app": RP6 no** (`pref/input/M1DefinePreference.java:231`)
- Tabs: a key list (98, 109, 108, 3, 4, 110, 187, 0; `:206-222`), or an installed app with a launcher intent.
- It stores the package in `remap_start_app_to_m1_value`. A choice in the key list sets it back to `None` (`:271-280`). The trigger itself has no model check (`trig/u.java:21-49`).

**External controllers, "Handle takeover list": hidden on the RP6**
- The row needs `persist.sys.is.display.input.list` = true (`pref/input/InputDeviceListPreference.java:12`). The property is absent from the dump (`.scratch/re/dev/props.txt`). There is no model check.
- Lists: held devices = code 36 (JSON) minus code 37 (blocked names) (`R/p075u1/g.java:187-207`). Popup per device: customize, or "Forbid takeover" / "Remove forbid" (`R/p075u1/i.java:85-137`).
- Block: code 38 with (1, device name). Unblock: (0, name) (`i.java:117-121`). The driver keeps the names in its default preferences, key `hold_devices_black_list` (`M/core/RsDeviceManage.java:25,101-107`).
- The driver checks the list when it decides to hold a device (`AppMapping.java:163`, `SO 19170`). The vendor dialog asks for a reconnect.
- Block also moves the custom `.kl` to `/data/devices/keylayout_back/`, and unblock moves it back (`i.java:115`, `R/p075u1/c.java:348-355`). A copy of the entry is in `forbid_device_list_obj`.

**Custom key screen** (`act/InputDeviceCustomKeyActivity.java`)
- The user taps a target on a pad picture, then presses the physical button (`:265-310`, `:462-484`). Targets: A, B, C, X, Y, Z, L1, L2, R1, R2, HOME, START, SELECT, L3, R3 and the D-pad (`R/p075u1/c.java:79-105`).
- The result is a key layout file `Vendor_%04x_Product_%04x_Version_%04x.kl` (`c.java:108-111`).
- Source order: the existing custom file, `/system/usr/keylayout/Vendor_x_Product_y.kl`, `Generic.kl` (`c.java:133-150`). The app edits the key names in a copy in its data folder `keylayout/`.
- Save: `cp` to `/data/devices/keylayout/`, then `chmod 777`, through the root service `PServerBinder` (`c.java:114-120,219-233`, `R/W0/b.java:35-53`). Clear deletes both files (`c.java:271-275`).
- Preferences: `customized_key_map` = {device: {target keycode: original .kl line}} (`:351-354`). `customized_kl_file_name_map` = {file name: display name}, only a label (`:357-370`).
- Native load order: `/data/devices/keylayout/`, `/vendor/usr/keylayout/`, `/system/usr/keylayout/`, `/data/system/devices/keylayout/` (`SO 175e0-177c0`). It is read when the device opens (`SO 11624`), so a reconnect is needed.

**New Controller Takeover Mode: RP6 yes** (`pref/input/HandleConnectionModePreference.java:12-23`)
- Property `persist.sys.handle.mode` "0"/"1" (dump: 0). The vendor text says a restart is needed. With "1" the driver uses a socket output (`SO 12998-129b8`, `/data/mapping.sock`).

**Combinations**
- This app has no screen for them. The driver reads `comb_code_value` (default 102, L1) at each config change (`M/core/settings/CommonSettings.java:8`, `Mapping.java:229`). Only the Game Assistant editor sets `combType` (`GameAssistant/.../subsettings/i.java:87`).

### 2. Calibration
**Screens** (Input control, `X/xml/settings_input_control.xml`)
- "Disable joysticks": a listener on all `gamepadIds` that returns true. It is a static flag, not stored (`act/InputControlActivity.java:23-29,104-114`).
- "Joystick calibration" only starts the action `settings.atcion.start.gamepad.calibration` (`:38-41`). With no handler the intent is null (`R/W0/c.java:32-36`), so the row does nothing.
- Guess: `com.rp.factorytest` (`/system/app/FactoryTest`, installed, not decompiled) handles it. Its manifest can prove this.
- Game Assistant has unused strings: "move the joystick to the edge and rotate it a few times. When the value below does not change, save". No code uses them (`GameAssistant/resources/res/values/strings.xml:71`).

**What the driver offers.** No decompiled app has a stub for codes 16, 17, 18, 24, 25 or 26.

| Code | Arguments | Effect |
|---|---|---|
| 24 | none, reply double[] | Raw stick values. The first call turns calibration mode on (`SO 15c44, 1fcb8-1fcd0`) |
| 16 | int stick, int[6] | Applies and stores the values (`M/service/ApiService.java:173-176`) |
| 17 / 18 | int stick, reply int[6] | Current values / native defaults |
| 26 | bool | Ends calibration mode. true also reads the factory file again (`SO 21668-21720`) |
| 25 | int, int[], int | Sends data to the controller MCU (`SO 1aca8`). Purpose not clear |

- int[6] = max X, min X, max Y, min Y, center X, center Y (`SO 1f7e8-1f864`). Defaults: 3200, 1000, 3200, 1000, then left 1940, 1940 and right 1920, 1959 (`SO 1fac8-1faf0`).
- Store of code 16: default preferences of `com.rp.mapping`, `left_` and `right_joystick_calibration_data`, comma separated.
- Factory file on the RP6: `/mnt/vendor/persist/retrostation/joys` (`SO 1a464-1a4a8`, type 18). Keys: `left_x_max`, `left_x_min`, `left_y_max`, `left_y_min`, `left_x_center`, `left_y_center`, the same for `right_`, and `r2_max`, `r2_min`, `l2_max`, `l2_min` (`SO 19fe4`). No decompiled app writes it.
- Reset: code 26 true loads the factory values, but the stored preferences stay. No binder code deletes them.
- Guess: the stored values can lose against the factory file at a driver start. The constructor applies them before `start()` (`AppMapping.java:71-84`), and the native init reads the file (`SO 2007c`). Device measure.
- Guess: with no valid factory file and calibration mode off, the driver drops the stick samples (`SO 22110-22128`).

**Dead zones** (the only working calibration-like screens)
- Sticks: 0 to 50%, "Default" writes 0.05 (`R/p050m1/g.java:48,71-116`). Code 12, then the settings key, then `dead_zone_data`.
- Triggers: RP6 yes. 5 to 50%, default 0.15, code 14, `l2_` and `r2_dead_zone_radius` (`R/p050m1/f.java:42-75`, `R/Y0/a.java:281-282`).
- No screen for stick sensitivity (codes 9 and 10).

**Gyroscope: no calibration. A "Sensor Config" dialog, RP6 yes** (`InputControlActivity.java:89-97`, `R/p050m1/h.java`)
- Fields: enable; trigger button (21 names, UP to BACK, `:23`); target 0 left stick or 1 right stick; sensitivity 1 to 100; dead zone 1 to 100; X min and Y min 1 to 100; X and Y offset -50 to 50 (`:71-76`). Save and Reset send code 29.
- The driver stores it as JSON in its `config` preferences, key `sensorConfig`, and loads it at start (`M/core/SensorMonitor.java:120-124,262-278`).
- Full deflection = 3 / ((sensitivity + 20) / 50) rad/s. Dead zone = (value + 3) x 0.03 rad/s (`:205-206`).
- Vendor bug: the X offset is used for both axes, so the Y offset has no effect (`:209-213`).
- The stick moves only while the trigger button is down (`SO 13c9c-13d44`, my reading). Device measure.

### 3. Mouse mode
**Page "V Mouse": RP6 yes** (`R/D1/f.java:135-136`, `X/xml/settings_mouse_mode.xml`).

**Default scheme**, id `gamepadtomouse` (`R/com/ro/mapping/sdk/config/StandardGamepadToMouseConfig.java:9-19`, `GamepadToMouseConfig.java:20-39,67-75`)

| Input | Type | Target | Center | Sensitivity | Other |
|---|---|---|---|---|---|
| LEFT_JOYSTICK | 3001 pointer | - | 50007500 | 500050 | mouseMode 2 |
| RIGHT_JOYSTICK | 3003 swipe | - | 25005000 | 1000100 | mouseMode 0 |
| A | 3015 touch at pointer | 0 | 42003800 | 1000100 | |
| B | 2001 | 4 Back | 0 | 1000100 | |
| X | 2001 | 187 Recents | 0 | 1000100 | |

- Sticks: radius 1500, minEffectiveRadiusPercentage 0. Keys: radius 850, width 1500, duration 300, followTouchIndicatorPosition true. All: hideFromUi true. The other inputs come from the fallback config.

**Key mapping screen** (`act/MouseModeMappingActivity.java:189-198`)
- Actions: click (3015), task (187), back (4), zoom in (4019, center 42001550), zoom out (4020, center 58001550), home (3), volume up (24), volume down (25).
- Each takes one of 16 buttons, without HOME, M1, M2 and BACK (`:26`). Duplicates are refused. Each change rebuilds the key list and applies at once (`:318-325`).

**Speed screen** (`act/CursorModeSettingsActivity.java`)
- Cursor speed (one value for both axes) and swipe X and Y: 20 to 100% (`R/com/ro/mapping/editor2/widget/SensitivitySeekBar.java:17-33`). Defaults 50, 100, 100.
- The pointer stick is left or right, and the swipe takes the other one (`:163-182`).
- The acceleration curves exist (1 linear, 2 increase, 3 decrease, plus 10000 to 30000 at full tilt) but are hidden (`:71-72,97-113`).
- The file is JSON in the shared storage folder that the docs name.

**Start and stop**
- The page switch, or a shortcut held 3000 ms: `first_` and `second_gamepad_to_mouse_key`, both empty by default on the RP6 (`R/Y0/a.java:75-76`, `trig/B.java:75-79,100-101,133-135`). The listener does not consume the presses.
- The first enable opens the shortcut dialog, and the mode turns on only when it is set (`pref/mousemode/MouseModeSwitchPreference.java:47-51`, `ShortCutKeyPreference.java:311-326`). Shortcut buttons: the 16 above plus HOME, M1, M2 (`:25`).
- No Quick Settings tile. None of the tile services of this app or Game Assistant is for it.
- Vendor bug (from the code): `B` reads `key_adapter_enable` at construction (`B.java:122`). If the process restarts with the mode on, it reads 0, and the later stop leaves the key at 0.

**Lock screen**
- Screen on while locked: empty scheme, so the pad is a normal gamepad there. Unlock: mouse scheme again. `LOCKED_BOOT_COMPLETED`: mouse scheme, if the folder exists (`trig/MouseModeScreenTrigger.java:32-44`).
- `com.ro.action.ACTION_SCREEN_LOCK` also sends the empty scheme. I found no sender in the decompiled apps.

**Need for the vendor process**
- The scheme runs in the driver, so an active mode does not need the vendor process (from the code; device measure).
- The shortcut, the lock handling and the send at boot do need it. The driver drops a listener when its process dies (`ApiService.java:101`).
- A start of the vendor process with the mode on sends no scheme by itself: `B.g()` is empty (`B.java:175`).

## Measured on 2026-12-23

- Calibration: `com.rp.factorytest/com.ro.factorytest.itemstest.GamepadCalibrationActivity` opens with an explicit component, also with Handheld Settings removed. It covers both sticks, L2 and R2. An implicit start with the action fails, because the filter has no DEFAULT category.
- Equalizer: `Equalizer(0, 0)` has 10 bands (32, 62, 125, 250, 500, 1000, 2000, 4000, 8000 and 16000 Hz) and a range of -1500 to 1500 mB. It needs `MODIFY_AUDIO_SETTINGS`. Its 16 kHz band starts at 200 mB and not at 0. With a track of `USAGE_GAME`, Android moved the effect to the deep buffer output that plays the track. Not measured: a track of low latency.
