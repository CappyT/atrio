# Framework facts for the Overlay

Facts about the Android 13 framework and the firmware `services.jar` (`RP6_V1.0.0.406`) that the design of the Overlay needs. The section "Accessibility key filter" has values measured on the device. The other sections do not.

Evidence tags: decompiled (jadx output of `services.jar`), AOSP (tag `android-13.0.0_r83`), settings dump (`.scratch/re/dev/now_*.txt`). Paths with `services/` point to `.scratch/re/jadx/services/sources/com/android/server/`. Paths with `aosp13/` point to `.scratch/ref/aosp13/`. The Home key itself is in [input](input.md).

## Order of key handling

- `InputDispatcher::notifyKey` calls `interceptKeyBeforeQueueing` first. It then sends the event to the input filter, if a filter is on. It then enqueues the event (AOSP, `aosp13/InputDispatcher.cpp:3947-3975`).
- When the filter consumes the event, `notifyKey` returns. The event is not enqueued (AOSP, `InputDispatcher.cpp:3961-3963`).
- `interceptKeyBeforeDispatching` runs later, when the dispatcher takes the event from the queue and the policy flag `PASS_TO_USER` is set (AOSP, `InputDispatcher.cpp:1536-1546`, `:5896`).
- Key repeats and `FLAG_LONG_PRESS` come from the dispatcher after the enqueue (AOSP, `InputDispatcher.cpp:1490-1514`). An event that the filter consumed has no repeat.
- An event that the filter lets through returns to the dispatcher with the flag `FILTERED`. `interceptKeyBeforeQueueing` does not run a second time for it (AOSP, `InputDispatcher.cpp:4231-4233`).
- The firmware `PhoneWindowManager` has the same three entry points (decompiled, `services/policy/PhoneWindowManager.java:2432` and `:2812`, the second from the fallback decompile `.scratch/re/jadx/pwm-fallback/.../PhoneWindowManager.java:5319`).

## Accessibility key filter

### What the service receives

- A service gets key events when its XML config has `android:canRequestFilterKeyEvents="true"` and `flagRequestFilterKeyEvents`. The system checks the capability (bit 8) and the flag (bit 32) (decompiled, `services/accessibility/AbstractAccessibilityServiceConnection.java:1391-1393`, `:1666`).
- With one such service bound, the user state turns on the filter feature, and `AccessibilityInputFilter` installs a `KeyboardInterceptor` (decompiled, `AccessibilityManagerService.java:3246-3256`, `AccessibilityInputFilter.java:309-313`).
- The filter looks only at key events with `SOURCE_KEYBOARD` (0x101 in `isFromSource`). A key from a device with only `SOURCE_GAMEPAD` does not enter the filter (decompiled, `AccessibilityInputFilter.java:365-373`).
- The filter looks only at events with the policy flag `PASS_TO_USER` (0x40000000). The flag is set by `interceptKeyBeforeQueueing`, for example when the screen is on (decompiled, `AccessibilityInputFilter.java:476-481`).
- `KeyboardInterceptor` asks `PhoneWindowManager.interceptKeyBeforeDispatching` first for the keys 24 and 25 only (volume). Every other key goes to the services at once (decompiled, `KeyboardInterceptor.java:70-75`).
- The service callback is `AccessibilityService.onKeyEvent(KeyEvent)`. It returns true to consume the event. The event is then not delivered to apps (AOSP, `aosp13/AccessibilityService.java:922-934`).
- Each service has 500 ms to answer. When the time ends, or when the service returns false, the event goes on to the dispatcher with `PASS_TO_USER` (decompiled, `KeyEventDispatcher.java:93-117`, `:136-146`). A slow service delays each key by up to 500 ms.
- With several services, the event goes on unless at least one of them returns true (decompiled, `KeyEventDispatcher.java:151-166`).
- The filter only handles the key up of a press whose key down it handled (decompiled, `AccessibilityInputFilter.java:98-107`). A service that consumes a down event must consume the up event too.

### Consequence for Home

- A service that consumes the Home down and the Home up stops the system from going home. The stand-in game kept the focus after a consumed press, with the vendor key at 0 and at 1 (measured 2026-12-21, `.scratch/checks/1.1/s3-D-v0-se-short.log`, `s3-D-v1-se-short.log`). `interceptKeyBeforeDispatching` does not handle these events (decompiled and AOSP, derived).
- The service sees a down and an up. It sees no repeat and no `FLAG_LONG_PRESS`: a press of 0.86 s gave one down and one up, 857 ms apart (measured 2026-12-21, `s3-B-v0-se-long.log`). The service must time the long press itself, for example 400 ms after the down (`long_press_timeout=400`, settings dump `now_secure.txt:59`).
- A Home press that the filter passes goes home at the key up, also after 0.86 s. The firmware long press behaviour is `LONG_PRESS_HOME_NOTHING` (measured 2026-12-21, `s3-B-v0-se-long.log`, `policy-home.txt`).
- The Home key from the controller node arrives as `KEYCODE_MOVE_HOME` (122), with the source `0x501` and the device id 8. The service must treat 3 and 122 as Home (measured 2026-12-21, see [input](input.md)).
- `input keyevent 3` and `input keyevent --longpress 3` do not reach the key filter. They go home while a service consumes Home (measured 2026-12-21, `s3-D-v0-in-short.log`, `s3-D-v0-in-long.log`).
- `interceptKeyBeforeQueueing` still runs for Home before the filter. For Home it only sets the flags (decompiled, fallback decompile `:5319`, no case 3).
- A service that waits for the long press delays the Home answer. To keep the short press, the service returns false on the down, and the system handles Home on the down. It cannot take back the down later. So the service must decide on the down event whether it wants this press. A design that keeps the short Home press needs one of these:
  - the service consumes down and up, and starts Home itself on a short release (`GLOBAL_ACTION_HOME`, or the Root Helper `input keyevent 3`, which brings back `HomeActivity` within 1.5 s, see [Root Helper](root-helper.md));
  - the service never consumes Home, and Atrio uses another trigger.
- Punktfunk's key capture service is already an enabled filter. The dump lists `io.unom.punktfunk/.KeyCaptureService` and `com.rp.gameassistant/com.ro.gameassistant.service.ForegroundAppMonitorV4Service` in `enabled_accessibility_services`, and `accessibility_enabled=1` (settings dump, `now_secure.txt:5`, `:36`). So the filter feature is already installed, and Punktfunk already receives every keyboard-source key with a 500 ms limit.
- The Game Assistant service does not ask for key events: its enabled config sets no key flag (decompiled, `GameAssistant/resources/res/xml/foreground_accessibility_service_config.xml`).
- The DroidDeck service `com.droiddeck.shortcuts/.ShortcutsService` (label "DroidDeck system keys") is a key filter. `dumpsys accessibility` shows `capabilities=9` (window content and key filter). Its config has `canRequestFilterKeyEvents=true` and `accessibilityFlags=0x20`, which is `flagRequestFilterKeyEvents` (measured 2026-12-21, `droiddeck-service-config.txt`, `dumpsys-accessibility-start.txt`). Its `onKeyEvent` sends each key event to its bound clients with a binder call (code 2, the token `com.droiddeck.shortcuts.Relay`) and returns true when a client answers true. With no client it returns false (dexdump of its `classes.dex`, `.scratch/checks/1.1/droiddeck/dex.txt`). It did not consume Home during the measurements.
- The user can enable a service in the system settings. The Root Helper can also write `enabled_accessibility_services` in `Settings.Secure`. Game Assistant does that for itself, from its system uid (decompiled, `GameAssistant/sources/com/ro/gameassistant/service/ForegroundAppMonitorV4Service.java:p()`). A write through the Root Helper is not measured.

### Measured on the device

Measured on 2026-12-21 over adb with the probe service `sh.cappyt.atrio/sh.cappyt.atrio.probe.ProbeService` of the debug build and the stand-in game in front. Evidence files are in `.scratch/checks/1.1/`.

- Source and device of the Home key event: `KEYCODE_MOVE_HOME` (122), source `0x501`, device id 8, for the event that enters at the controller node. `0x501` passes the filter test `isFromSource(SOURCE_KEYBOARD)`. The probe service logged the event (`s3-matrix.log`). The physical Home button gives the same event (measured with the owner 2026-12-21, see "Measured with the owner" in [input](input.md)).
- Order of the services: `dumpsys accessibility` lists the bound services as Game Assistant (`capabilities=0`), DroidDeck (`capabilities=9`), Punktfunk (`capabilities=8`) and then the probe (`capabilities=8`) (`dumpsys-accessibility-probe.txt`). The probe is the last of the three key filters. The Controller Driver listener runs first, before the node (see [input](input.md)). The dispatcher sends the key to each filter service in this list order, and it does not wait for the answer of one service before it sends to the next (decompiled, `KeyEventDispatcher.notifyKeyEventLocked`). So the probe and Punktfunk work in parallel, and no one of them answers first by rule.
- Punktfunk: the service does not consume Home. With the probe passing Home, the system went home (`s3-B-v0-se-short.log`). Its answer time is not measured: it logs nothing (`s4-latency.log`, no line of Punktfunk or DroidDeck), and no probe sees it. The delay of all filter services together is in the next point.
- Delay of a passed key: 100 gamepad presses through the node, with the probe off and on. The stand-in game gets the down event after a median of 2 ms and a 95th percentile of 3 ms in both cases. The maximum is 5 ms with the probe off (4 ms in a second run) and 5 and 4 ms with the probe on (two runs) (`s4-latency.log`, lines `P0`, `P0b`, `P1`, `P1b`). The probe sees the event 0 to 3 ms after the event time, median 1 ms. It answers in 0 to 2 us, median 1 us, for the 400 events of the runs with the probe on. So the probe adds no measurable delay, and the filter stays far under 5 ms. The lag has a resolution of 1 ms, and the clock is `SystemClock.uptimeMillis`.
- Time between the Home down and the callback in the service: 0 to 2 ms (`arrival` minus `eventTime`, `s3-matrix.log`).
- A consumed Home down and up stop the system from going home: yes (see "Consequence for Home").
- The Root Helper enables the service. The app wrote `enabled_accessibility_services` with the list and the probe entry through `PServerBinder`: the call took 20 ms. The system bound the service within 0.5 s, with no user action. A write without the entry unbound the service. A write with the entry bound it again within 0.5 s (`s5-service.log`).
- After `kill -9` of the process of Atrio (`run-as`, debug build), the system bound the service again in 1.2 s, in a new process. The list kept the entry, and Atrio kept the home role (`s5-service.log`). `am force-stop` is not measured here: task 1.3 measures it.

## Windows over a running app

- A normal app can use `TYPE_APPLICATION_OVERLAY` (2038). It needs `SYSTEM_ALERT_WINDOW`. The window is above activity windows and below critical system windows. The system can change its position, size or visibility (AOSP, `aosp13/WindowManager.java:1935-1950`).
- An accessibility service can use `TYPE_ACCESSIBILITY_OVERLAY` (2032) (AOSP, `WindowManager.java:1885-1898`).
- Game Assistant uses hidden types: 2027 (`TYPE_MAGNIFICATION_OVERLAY`), 2010 (`TYPE_SYSTEM_ERROR`) and 2002 (`TYPE_PHONE`) (decompiled, [Game Assistant](game-assistant.md); type values from AOSP, `WindowManager.java:1873`). It has the system uid, so these types are open to it. Atrio is a normal app and cannot use them (not measured).
- A window with `FLAG_NOT_FOCUSABLE` gets no key events and no gamepad events. A focusable window takes the focus from the app in front. The app then gets `onWindowFocusChanged(false)` and often pauses (AOSP behaviour, not measured on the device).
- `PhoneWindowManager` ignores Home while the focused window has type 2003 or 2010. See [input](input.md).

### To measure on the device

- An Atrio window of type 2038 with `FLAG_NOT_FOCUSABLE`, over a game: does it draw and take touch? Does the game pause?
- The same window without `FLAG_NOT_FOCUSABLE`: does the stand-in game pause when it loses the focus? Do the gamepad keys reach the overlay?
- Whether `SYSTEM_ALERT_WINDOW` can be allowed through the Root Helper (`appops set sh.cappyt.atrio SYSTEM_ALERT_WINDOW allow`). The release manifest needs the `uses-permission` line first, as for `WRITE_SETTINGS` (see [device facts](device-facts.md)).
- Whether the display refresh rate, the status bar or the immersive mode of the game change when the window opens.

## Foreground app and force stop for a non-system app

| Need | Route | Condition | Evidence |
|---|---|---|---|
| Foreground app | `UsageStatsManager.queryEvents` | `PACKAGE_USAGE_STATS` appop, which the user grants in the settings. The Root Helper can write it with `appops set` (not measured). The call returns the last `ACTIVITY_RESUMED` event, with a delay of seconds | AOSP, `aosp13/UsageStatsManager.java:515-530`, `:570` |
| Foreground app | Accessibility service, event `TYPE_WINDOW_STATE_CHANGED` | An enabled service. The event carries the package name, and the service config can narrow `packageNames`. Game Assistant narrows its own to `com.android.systemui` and `com.android.launcher3`. It uses the event only to see panes, and it takes the package from the task stack listener | decompiled, `GameAssistant/resources/res/xml/foreground_accessibility_service_config.xml`, `ForegroundAppMonitorV4Service.java:onAccessibilityEvent` |
| Foreground app | `TaskStackListener` | `registerTaskStackListener` needs `MANAGE_ACTIVITY_TASKS`, a signature permission. A normal app gets a `SecurityException` | decompiled, `services/wm/ActivityTaskManagerService.java:4606-4609`, `:2296-2307`. Game Assistant uses it with a system uid: `GameAssistant/sources/p060y0/f.java:223` |
| Foreground app | `ActivityManager.getRunningTasks` | Returns only the tasks of the caller for a normal app. `REAL_GET_TASKS` or privileged `GET_TASKS` lifts that | AOSP, `aosp13/ActivityManager.java:2270-2275`, decompiled `ActivityTaskManagerService.java:4153-4165` |
| Foreground app | Root Helper, `dumpsys activity activities` with `topResumedActivity` | Root shell, 3 to 13 ms for a call. The text is a debug format | [Root Helper](root-helper.md) for the speed. The command itself is not measured |
| Force stop | `ActivityManager.forceStopPackage` | `FORCE_STOP_PACKAGES`, signature permission | decompiled, `services/am/ActivityManagerService.java:10995-10999`. AOSP, `aosp13/ActivityManager.java:4003-4004` |
| Force stop | Root Helper, `am force-stop <package>` | Root shell. It reaches the same `forceStopPackage`, with the two guards below | not measured |
| Kill background | `ActivityManager.killBackgroundProcesses` | `KILL_BACKGROUND_PROCESSES`, a normal permission. A normal app can kill only its own processes | AOSP, `aosp13/ActivityManager.java:3935-3943` |

### Guards of the firmware `forceStopPackage`

- The firmware returns at once, with a log line and no error, when the package has an enabled accessibility service. The check runs before the permission check (decompiled, `ActivityManagerService.java:10987-10990`, `:11195-11211`).
- The firmware returns at once for `com.baidu.otasdk`, `com.odin.ota`, `com.baidu.installerplugin`, `com.android.launcher3`, and for each package in the `Settings.System` list `app_whiteList` (decompiled, `ActivityManagerService.java:10991-10994`, `:13376-13395`). The dump has no `app_whiteList` key (settings dump, `now_system.txt`).
- Both guards apply to `am force-stop` too, because the shell command ends in the same method (inferred, not measured).
- So a game that is an enabled accessibility service cannot be force stopped. A normal emulator or game is not.

### Vendor code that stops apps

- Game Assistant, Handheld Settings and the vendor launcher call `forceStopPackage` and `killBackgroundProcesses` for their "clean memory" actions. Each skips system apps, persistent apps, the input method and the wallpaper (decompiled, `GameAssistant/sources/p060y0/g.java:216-227`, `:250-275`, `RetroidLauncher/sources/com/ro/common/task/CleanProcessTask.java:239-241`).
- Game Assistant takes the foreground package from the task stack listener, with `getRunningTasks` as a fallback (decompiled, `GameAssistant/sources/p052u0/g.java:38-63`). It sends `com.retrostation.action.FOREGROUND_PACKAGE_CHANGED` with the extra `current_package` through a copy of `LocalBroadcastManager`, inside its own process (decompiled, `ForegroundAppMonitorV4Service.java:s()`, `GameAssistant/sources/O/a.java`). Atrio cannot receive it.

### To measure on the device

- `am force-stop <package>` through the Root Helper on a test app: does the app stop, and how fast?
- The same for a package with an enabled accessibility service: confirm the silent skip, and the log line in `logcat -s ActivityManager`.
- `dumpsys activity activities | grep -m1 topResumedActivity` through the Root Helper: output form, time, and the value while the keyguard shows or a dialog is in front.
- `UsageStatsManager.queryEvents` after a `appops set` through the Root Helper: delay between the switch of the foreground app and the event.
- Whether an accessibility service of Atrio with `TYPE_WINDOW_STATE_CHANGED` and no `packageNames` filter sees the foreground app change of a game, and with which delay.
- The `FORCE_STOP_PACKAGES` check with the Root Helper identity (`context=u:r:pservice:s0`): does `am force-stop` pass SELinux?
