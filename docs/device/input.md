# Input

Key codes of the Retroid Pocket 6 buttons for each controller style, and the action of Atrio for each code. The style is the vendor setting `temp_abxy_layout_mode`: 0 Xbox, 1 Retro, 2 None. The device has 1.

The owner pressed the buttons on 2026-12-18 in the Retro and the Xbox style, with the debug build in front, and `adb logcat -s AtrioInput` showed the key code of each press. The style None removes the built-in controller, so no button sends a code in it.

- In the Xbox style, each face button sends the code of its place on an Xbox controller. Each other button sends the same code in both styles.
- Atrio follows the key codes in each style: the button that sends `BUTTON_A` confirms, and the legend shows "A". It does not map the buttons back to their printed letters.
- The key map ignores the source of the event.

| Printed button | Code in the Retro style | Code in the Xbox style | Atrio action of the code |
|---|---|---|---|
| A | `BUTTON_A` (96) | `BUTTON_B` (97) | `BUTTON_A`: Confirm |
| B | `BUTTON_B` (97) | `BUTTON_A` (96) | `BUTTON_B`: Back |
| X | `BUTTON_X` (99) | `BUTTON_Y` (100) | `BUTTON_X`: Options panel, or the Device Page from the Device Panel |
| Y | `BUTTON_Y` (100) | `BUTTON_X` (99) | `BUTTON_Y`: Device Panel (home screen, Library) |
| L1 | `BUTTON_L1` (102) | `BUTTON_L1` (102) | Home screen |
| R1 | `BUTTON_R1` (103) | `BUTTON_R1` (103) | Library |
| L2 | `BUTTON_L2` (104) | `BUTTON_L2` (104) | None |
| R2 | `BUTTON_R2` (105) | `BUTTON_R2` (105) | None |
| L3, click of the left stick | `BUTTON_THUMBL` (106) | Not pressed | None: Atrio takes the code |
| R3, click of the right stick | Not pressed | `BUTTON_THUMBR` (107) | None: Atrio takes the code |
| Start | `BUTTON_START` (108) | `BUTTON_START` (108) | Settings |
| Select | `BUTTON_SELECT` (109), then `MENU` (82) from the platform | The same | None |
| M1 | `BUTTON_C` (98) | `BUTTON_C` (98) | None |
| M2 | `BUTTON_Z` (101) | `BUTTON_Z` (101) | None |
| Volume up, volume down | `VOLUME_UP` (24), `VOLUME_DOWN` (25), from a keyboard source | The same | None: the system changes the volume |
| D-pad | No key code: a motion event moves the focus | The same | Move |
| Left stick | No key code: a motion event moves the focus | The same | Move |
| Right stick | No key code | The same | None: Atrio reads no axis of the right stick |

Notes on the measurement:

- When an app does not handle `BUTTON_THUMBL` or `BUTTON_THUMBR`, the platform sends `DPAD_CENTER`, which confirms. Atrio takes both codes, so a click of a stick does nothing.
- The log shows the action of a move and not its source. So the session does not tell the D-pad from a stick, or the left stick from the right stick. The section below has the injected values for the hat axes and for `ABS_X`.
- The Home button and the Back button of the device were not pressed in the session. The system handles Home. `KEYCODE_BACK` (4) goes back in Atrio.
- L3 was not pressed in the Xbox style, and R3 was not pressed in the Retro style. The key layout gives both codes for each style (see below).

## Measured without the owner

Measured on 2026-12-17 over adb, with events injected into the controller node (`sendevent /dev/input/event7`) and the debug build in front.

- The controller declares the D-pad as keys (`BTN_DPAD_UP`, `BTN_DPAD_DOWN`, `BTN_DPAD_LEFT`, `BTN_DPAD_RIGHT`) and as hat axes (`ABS_HAT0X`, `ABS_HAT0Y`).
- The key layout `/system/usr/keylayout/Generic.kl` has no line for the D-pad keys (544 to 547). An injected `BTN_DPAD_RIGHT` reaches the app as `KEYCODE_UNKNOWN`. So the D-pad can reach an app only as hat axes.
- The key layout maps the Linux codes 304 to 318 to `BUTTON_A`, `BUTTON_B`, `BUTTON_C`, `BUTTON_X`, `BUTTON_Y`, `BUTTON_Z`, `BUTTON_L1`, `BUTTON_R1`, `BUTTON_L2`, `BUTTON_R2`, `BUTTON_SELECT`, `BUTTON_START`, `BUTTON_MODE`, `BUTTON_THUMBL`, `BUTTON_THUMBR`.
- An injected hat value of 1 on `ABS_HAT0X`, held for 1.2 s, gives a move right at once, a second move after 0.41 s, then one move each 0.14 s, and no move after the release.
- An injected value of 32767 on `ABS_X` (the left stick) gives the same moves.


## Home key path

Evidence tags: decompiled (jadx output of the firmware), AOSP (tag `android-13.0.0_r83`), settings dump (`.scratch/re/dev/now_*.txt`). Paths with `services/` point to `.scratch/re/jadx/services/sources/com/android/server/`. Paths with `aosp13/` point to `.scratch/ref/aosp13/`. The firmware has no `framework-res.apk` in the scratch folder.

### Long press in PhoneWindowManager

- Home arrives as `KEYCODE_HOME` (3). The firmware also treats code 122 (`KEYCODE_MOVE_HOME`) like Home, and AOSP 13 does not. `interceptKeyBeforeDispatching` sends both to `DisplayHomeButtonHandler.handleHomeButton` (decompiled, `services/policy/PhoneWindowManager.java:2553-2570`, `:433`).
- `interceptKeyBeforeQueueing` has no case for Home. Home takes the default path (decompiled, `.scratch/re/jadx/pwm-fallback/sources/com/android/server/policy/PhoneWindowManager.java:5319`, fallback decompile, no case 3 in its switch).
- A long press needs `FLAG_LONG_PRESS` on a repeat event. `InputDispatcher` sets the flag on repeat 1, and it makes the repeats itself (AOSP, `aosp13/InputDispatcher.cpp:1498-1514`).
- The delay before repeat 1 is `ViewConfiguration.getKeyRepeatTimeout()`. It returns `getLongPressTimeout()`, which reads `Settings.Secure.long_press_timeout` (AOSP, `aosp13/ViewConfiguration.java:612-631`). The dump has `long_press_timeout=400`, so the long press fires 400 ms after the key goes down (settings dump, `now_secure.txt:59`).
- `handleHomeButton` runs the long press only for a repeat event with `FLAG_LONG_PRESS` and with the keyguard off. It then sets `mHomeConsumed`, so the release does not go Home (decompiled, `:491-498`, `:502-522`).
- `handleLongPressOnHome` reads `mLongPressOnHomeBehavior`: 0 nothing, 1 all apps, 2 assist, 3 notification panel (decompiled, `:502-522`).
- `readConfigurationDependentBehaviors` sets `mLongPressOnHomeBehavior` from a framework integer resource, `config_longPressOnHomeBehavior` (decompiled, `services/policy/PhoneWindowManager.java:3507-3515`). Jadx prints a wrong resource name there, because it has no firmware `R` table. The AOSP default of the resource is 0, nothing (AOSP, `aosp13/config.xml:1404`).
- The firmware value of the resource is not known. `dumpsys window policy` prints `mLongPressOnHomeBehavior=` (decompiled, `:1390`).
- `Settings.Secure.assist_long_press_home_enabled` is not read in `services.jar`. Only `NavBarHelper` of System UI reads it, to show the assistant hint in the navigation bar (decompiled, `SystemUI/sources/com/android/systemui/navigationbar/NavBarHelper.java:233`, `:317`). The key is not in the dump, and `assistant` is empty (settings dump, `now_secure.txt:10`).
- The device uses `navigation_mode=2` (gestural), so the screen has no Home button (settings dump, `now_secure.txt:71`). The physical Home button is the only Home source.
- `handleHomeButton` ignores Home, and returns "consumed", when the focused window has type 2003 (`TYPE_SYSTEM_ALERT`) or 2010 (`TYPE_SYSTEM_ERROR`). A key goes to a window of type 2009 (`TYPE_KEYGUARD_DIALOG`) without Home handling (decompiled, `:265`, `:465-476`). An Overlay window must not use type 2010 or 2003 if it holds the focus.
- Double tap on Home is off when `config_doubleTapOnHomeBehavior` is 0 (AOSP default, `aosp13/config.xml:1413`). The firmware value is not known.

### prevent_press_home_accidentally

- The key is `Settings.System.prevent_press_home_accidentally`. The dump holds 1 (settings dump, `now_system.txt:46`). Handheld Settings shows it as "Prevent press the Home button accidentally", default on (decompiled, `RPSettings/sources/Y0/a.java:218`, `RPSettings/resources/res/values/strings.xml:448`).
- `services.jar` does not read the key (decompiled, no match in `services/`). Three apps read it: Handheld Settings (trigger `com.ro.settings.trigger.y`), Game Assistant (`R0/s.java:95`) and the vendor launcher (`CommonSettings.java:155`).
- Handheld Settings starts trigger `y` at app start when the product checks pass (decompiled, `RPSettings/sources/com/ro/settings/application/SettingsApplication.java:179-181`). The trigger registers an input listener for the id `HOME` at the Controller Driver binder (decompiled, `RPSettings/sources/com/ro/settings/trigger/y.java:115-118`).
- On a Home press the listener acts when all of these hold: the key is on, the top component is known, the top component is not a Home activity, and it is not in an excluded list. The list holds the Game Assistant gamepad test and the factory test gamepad test (decompiled, `y.java:46-60`, `:80-90`, `RPSettings/resources/res/values/arrays.xml:159-162`).
- When it acts, the listener shows the toast "Press the Home button again to return to launcher". It returns true if the last toast was more than 2 s ago, and false inside 2 s. The listener returns false for every release (decompiled, `y.java:46-66`).
- The meaning of the return value is in the native library `librsinput.so`. The Java side only passes the boolean back (decompiled, `RsMapping/sources/com/ro/mapping/service/ApiService.java:125-145`). Game Assistant returns true to swallow a Home press in its editor (decompiled, `GameAssistant/sources/R0/s.java:93-110`). So true most likely means "consumed" (inferred).
- Result with the key on, in a game: the first Home press does not reach Android, and the second press inside 2 s does. A long press of 400 ms cannot reach `PhoneWindowManager` while the key is on and a game is in front (inferred from the listener and from the Handheld Settings string "press twice").
- The Overlay needs the key off, or another path for the long press. The key has exceptions only for Home activities and for the two excluded components.

### Controller Driver and System UI

- The Controller Driver sees the Home button as the input id `HOME`. Each built-in scheme maps `HOME` to the gamepad button code 3, `KEYCODE_HOME`, and `BACK` to code 4 (decompiled, `RsMapping/sources/com/ro/mapping/sdk/config/RetroGamepadConfig.java:29-30`, and the same lines in the Xbox, Standard and Flipped configs).
- A listener at the Controller Driver sees `HOME` before the key becomes an Android key event. The driver turns a registered listener into a call to `Mapping.callOnInputEventListener` (decompiled, `RsMapping/sources/com/ro/mapping/core/Mapping.java:55-87`). The native engine calls it (not measured).
- Any app can register such a listener. The service `com.ro.mapping.service.ApiService` is exported with no permission, and the binder method that registers a listener for a list of input ids checks no caller (decompiled, `RsMapping/resources/AndroidManifest.xml:45-52`, `RsMapping/sources/com/ro/mapping/service/ApiService.java:215-216`).
- The Controller Driver can intercept and remap Home: through a listener that returns true, and through the scheme entry for `HOME`.
- System UI has no key interception for Home. It has no `KEYCODE_HOME` code (decompiled, grep over `SystemUI/sources`). The navigation bar is gestural, and it only reads the assistant keys above.
- The Game Assistant accessibility service for the foreground app does not filter keys. Its enabled config lists no key flag (decompiled, `GameAssistant/resources/res/xml/foreground_accessibility_service_config.xml`). A second config in the APK has `flagRequestFilterKeyEvents`, but no service uses it (decompiled, `GameAssistant/resources/res/xml/accessibility.xml`, no `<service>` entry points at it).

### To measure on the device

- `adb shell dumpsys window policy | grep -i "LongPressOnHome\|DoubleTapOnHome"`: the firmware values of the two Home behaviours.
- `adb shell settings get secure assist_long_press_home_enabled`: expected `null`.
- A Home press in a game with the key on, then off: logcat tag `WindowManager` and `dumpsys input`: does the first press reach `interceptKeyBeforeDispatching`? Does the release of a swallowed press go Home?
- A 600 ms Home press with the key off: does a `FLAG_LONG_PRESS` repeat arrive at 400 ms, and what does the firmware do (nothing, assist, panel)?
- The source and the device id of the Home key event (`getevent -l`, `dumpsys input`): `SOURCE_KEYBOARD` or `SOURCE_GAMEPAD` only. The a11y filter needs `SOURCE_KEYBOARD` (see [framework](framework.md)).
- Whether a listener at the Controller Driver binder for `HOME`, that returns true, stops the Android key event for a press and for its release.
- Whether the device has a second route for Home, such as the `persist.sys.input.enable` and `persist.sys.input.dispaly` properties (decompiled, `PhoneWindowManager.java:2553-2564`) that select the display of the Home handler.
