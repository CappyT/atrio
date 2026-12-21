# Framework facts for the Overlay

Facts about the Android 13 framework and the firmware `services.jar` (`RP6_V1.0.0.406`) that the design of the Overlay needs. The sections with a heading "Measured on the device" hold values measured on the device. The other parts do not.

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
- The user can enable a service in the system settings. The Root Helper can also write `enabled_accessibility_services` in `Settings.Secure`. Game Assistant does that for itself, from its system uid (decompiled, `GameAssistant/sources/com/ro/gameassistant/service/ForegroundAppMonitorV4Service.java:p()`). A write through the Root Helper works (see "Measured on the device" below).

### Measured on the device

Measured on 2026-12-21 over adb with the probe service `sh.cappyt.atrio/sh.cappyt.atrio.probe.ProbeService` of the debug build and the stand-in game in front. Evidence files are in `.scratch/checks/1.1/`.

- Source and device of the Home key event: `KEYCODE_MOVE_HOME` (122), source `0x501`, device id 8, for the event that enters at the controller node. `0x501` passes the filter test `isFromSource(SOURCE_KEYBOARD)`. The probe service logged the event (`s3-matrix.log`). The physical Home button gives the same event (measured with the owner 2026-12-21, see "Measured with the owner" in [input](input.md)).
- Order of the services: `dumpsys accessibility` lists the bound services as Game Assistant (`capabilities=0`), DroidDeck (`capabilities=9`), Punktfunk (`capabilities=8`) and then the probe (`capabilities=8`) (`dumpsys-accessibility-probe.txt`). The probe is the last of the three key filters. The Controller Driver listener runs first, before the node (see [input](input.md)). The dispatcher sends the key to each filter service in this list order, and it does not wait for the answer of one service before it sends to the next (decompiled, `KeyEventDispatcher.notifyKeyEventLocked`). So the probe and Punktfunk work in parallel, and no one of them answers first by rule.
- Punktfunk: the service does not consume Home. With the probe passing Home, the system went home (`s3-B-v0-se-short.log`). Its answer time is not measured: it logs nothing (`s4-latency.log`, no line of Punktfunk or DroidDeck), and no probe sees it. The delay of all filter services together is in the next point.
- Delay of a passed key: 100 gamepad presses through the node, with the probe off and on. The stand-in game gets the down event after a median of 2 ms and a 95th percentile of 3 ms in both cases. The maximum is 5 ms with the probe off (4 ms in a second run) and 5 and 4 ms with the probe on (two runs) (`s4-latency.log`, lines `P0`, `P0b`, `P1`, `P1b`). The probe sees the event 0 to 3 ms after the event time, median 1 ms. It answers in 0 to 2 us, median 1 us, for the 400 events of the runs with the probe on. So the probe adds no measurable delay, and the filter stays far under 5 ms. The lag has a resolution of 1 ms, and the clock is `SystemClock.uptimeMillis`.
- Time between the Home down and the callback in the service: 0 to 2 ms (`arrival` minus `eventTime`, `s3-matrix.log`).
- A consumed Home down and up stop the system from going home: yes (see "Consequence for Home").
- The Root Helper enables the service. The app wrote `enabled_accessibility_services` with the list and the probe entry through `PServerBinder`: the call took 20 ms. The system bound the service within 0.5 s, with no user action. A write without the entry unbound the service. A write with the entry bound it again within 0.5 s (`s5-service.log`).
- After `kill -9` of the process of Atrio (`run-as`, debug build), the system bound the service again in 1.2 s, in a new process. The list kept the entry, and Atrio kept the home role (`s5-service.log`). The firmware skips `am force-stop` while the entry is in the list. The delays of the bind after a later death and the other ways to restart the process are in "Restart of the process of Atrio".

## Windows over a running app

- A normal app can use `TYPE_APPLICATION_OVERLAY` (2038). It needs `SYSTEM_ALERT_WINDOW`. The window is above activity windows and below critical system windows. The system can change its position, size or visibility (AOSP, `aosp13/WindowManager.java:1935-1950`).
- An accessibility service can use `TYPE_ACCESSIBILITY_OVERLAY` (2032) (AOSP, `WindowManager.java:1885-1898`).
- Game Assistant uses hidden types: 2027 (`TYPE_MAGNIFICATION_OVERLAY`), 2010 (`TYPE_SYSTEM_ERROR`) and 2002 (`TYPE_PHONE`) (decompiled, [Game Assistant](game-assistant.md); type values from AOSP, `WindowManager.java:1873`). It has the system uid, so these types are open to it. Atrio is a normal app and cannot use them (not measured).
- A window with `FLAG_NOT_FOCUSABLE` gets no key events and no gamepad events. A focusable window takes the focus from the app in front (AOSP behaviour, measured below for the types 2032 and the translucent activity).
- `PhoneWindowManager` ignores Home while the focused window has type 2003 or 2010. See [input](input.md).

### Measured on the device

Measured on 2026-12-21 over adb, with the debug build of Atrio (probe service enabled), the stand-in game and an immersive game probe in front. Evidence files are in `.scratch/checks/1.2/`. The probe code is in `app/src/debug/kotlin/sh/cappyt/atrio/probe/`. A script sends a command to `ProbeCommandReceiver` with `am broadcast`. The stand-in game shows the status bar and the navigation bar. The immersive game probe `GameProbeActivity` (process `sh.cappyt.atrio:game`, own task) hides them, so it stands in for a game in immersive mode.

Route for the Overlay window: **a window of type `TYPE_ACCESSIBILITY_OVERLAY` that takes the focus**. The fallback, a translucent activity, is not needed (the preferred route works). Both routes are measured:

| Item | Window of type 2032, focusable, full screen | Translucent activity, own task |
|---|---|---|
| Draws over the game | Yes (`s2-window-route-p1.png`) | Yes (`s3-activity-route-p1.png`) |
| Gamepad key (A), hat and stick motion reach it | Yes. The game gets none of them (`s2-window-route-p1.log`, `s2-window-route-p5.log`) | Yes. The game gets none of them (`s3-activity-route-p1.log`, `p3.log`) |
| `input keyevent 4` (Back) and a touch reach it | Yes (`s2-window-route-p1.log`) | Yes (`s3-activity-route-p1.log`) |
| Focus of the game | `onWindowFocusChanged(false)` 16 ms after the window is added, and one motion event `ACTION_CANCEL`. `mCurrentFocus` names `AtrioProbeOverlay` (`s2-window-route.log`, `p1.log`) | `onPause`, then `onWindowFocusChanged(false)` (`s3-activity-route-p1.log`) |
| Game lifecycle | No `onPause`. State stays `RESUMED`. `topResumedActivity` stays the game (`s2-window-route.log`, P1) | State `PAUSED`, the window stays visible (`s3-activity-route.log`, P1) |
| Game keeps rendering | 123 frames/s, as the 124 frames/s before (`dumpsys gfxinfo`, `s2-window-route.log`, P0 and P1) | 123 frames/s (`s3-activity-route.log`, P1) |
| System bars | Hidden: the source `ITYPE_STATUS_BAR` and `ITYPE_NAVIGATION_BAR` go to `visible=false`. They return at `visible=true` when the window is removed (`s2-window-route.log`, P0 to P2) | Hidden, and back after `finish` (`s3-activity-route.log`, P0 to P2) |
| Immersive game below | The bars stay hidden. The game gets one insets dispatch with `nav=true` for 8 ms when the window is added (`s2-window-route-p5.log`). The removal gives no dispatch (`p6.log`) | The bars stay hidden. There is no dispatch with visible bars for the game (`s3-activity-route-p3.log`) |
| Game gets keys again after removal | Yes (`s2-window-route-p2.log`, `p6.log`) | Yes (`s3-activity-route-p2.log`, `p4.log`) |
| Display mode | `mActiveModeId=2` before and with the window (`s2-window-route.log`, P0, P1, P4, P5) | `mActiveModeId=2` (`s3-activity-route.log`, P1) |

- The window draws above the status bar and the navigation bar. The window has `mBaseLayer=311000`, which is layer 31 (`s2-window-route-p1-windows.txt`). The firmware maps 2032 to layer 31, 2027 to 28, 2010 to 27 (for a window of the system uid) and 2002 to 3 (decompiled, `.scratch/re/jadx/services/sources/com/android/server/policy/WindowManagerPolicy.java:196-255`). An activity window has layer 2.
- The `mCurrentFocus` line for the Overlay window is `Window{<hash> u0 AtrioProbeOverlay}`. The window title is the text after `u0` (measured 2026-12-21, `s1-bringup.log`). For the translucent activity it is the activity component. A script allows exactly these lines before it sends a key.
- Game Assistant shows three windows over the stand-in game, all of type 2027 `MAGNIFICATION_OVERLAY`, layer 28, owner uid 1000. One is the floating icon (29 x 276 px at the right edge, `NOT_FOCUSABLE`). One is a full-screen layer with `NOT_TOUCHABLE`. One is hidden (`isVisible=false`). The window of type 2032 is above all three in the window list, so the Overlay window draws over them. With the translucent activity, they draw over the activity (layer 28 against layer 2) (measured 2026-12-21, `s2-window-route-p1-windows.txt`, `s3-activity-route-p1-windows.txt`, and the `ga` lines of `s2-window-route.log`, `s3-activity-route.log`). The drawer (type 2010) is open only when the owner pulls it out. It was not opened: the check opens no Game Assistant screen, so the layer of the drawer is from the decompiled table only.
- The bar window and the message window need no focus and no touch. A window of type 2032 with `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE` draws over the game and over the Game Assistant icon, and the game keeps the focus: the stand-in logged no focus change and no pause, and received each key and motion event (measured 2026-12-21, `s2-window-route.log` P3, `s2-window-route-p3.log`, `s2-window-route-p3.png`). A touch at the place of the bar window reaches the immersive game (measured 2026-12-21, `s6-touch.log`). A touch into the focusable window does not (same file).
- The time from the event time to the arrival at the Overlay window is 1 to 3 ms (field `lag`, `s2-window-route-p1.log`).
- The probe service can start an activity while the stand-in game is in front. `startActivity` with `FLAG_ACTIVITY_NEW_TASK` from the service started the translucent activity with no probe window, with a bar window up and with the focusable window up. It started the Hub (`HomeActivity`) too. In each case the activity was created and became the top resumed activity (measured 2026-12-21, `s4-service-start.log`, S1, S2, S3, S5). The same call from the receiver of the app process worked too (S4). Atrio holds the home role, so the exemption of the home app may apply (AOSP, not isolated here). With the focusable window up, the new activity became the top resumed activity, but the window kept the focus (S3). The stand-in goes to `STOPPED` and its process lives on when the Hub comes to the front (`s4-service-start.log`, S5).

Return from the Device Page, route: **`LauncherApps.startMainActivity`** (the call of `Apps.start`). The fallback `am task move-to-front` is not a command of this firmware: `am task` has only `lock`, `resizeable` and `resize` (measured 2026-12-21, `am-help.txt`). Other measured calls: `ActivityManager.moveTaskToFront` of the task id, and `am start -n <component> -f 0x10000000` again.

| Start of the game | Return call | pid before and after | Task before and after | New activity instance |
|---|---|---|---|---|
| `LauncherApps.startMainActivity` (as the Hub starts it) | `LauncherApps.startMainActivity` | same (15210) | same (#969) | No: `resume` only (`s5-return-r1.log`) |
| `am start -n <component> -f 0x10000000` (Frontend) | `LauncherApps.startMainActivity` | same (15443) | same (#970) | Yes: a second `create` in the same task, two activity records (`s5-return-r2.log`) |
| The same, the Hub brought back like the Home key does | `LauncherApps.startMainActivity` | same (15612) | same (#971) | Yes (`s5-return-r3.log`) |
| `am start -n <component> -a MAIN -c LAUNCHER -f 0x10000000` | `LauncherApps.startMainActivity` | same (16364) | same (#978) | No (`s5b-return-variants-r4.log`) |
| `am start -n <component> -f 0x10000000` | The same `am start` again | same (16540) | same (#979) | No (`s5b-return-variants-r5.log`) |
| `am start -n <component> -f 0x10000000` | `ActivityManager.moveTaskToFront(taskId, 0)` from the Atrio process | same (16703) | same (#980) | No (`s5b-return-variants-r6.log`) |

All rows: measured 2026-12-21, `s5-return.log`, `s5b-return-variants.log`. In each row the Hub was in front, and the game was `STOPPED` before the return and `RESUMED` after it.

- `LauncherApps.startMainActivity` brings the task back, in the same process, for each start shape. It adds a second activity instance on top of the task when the task was started with an intent that has no `MAIN` action and no `LAUNCHER` category (`am start -n <component> -f 0x10000000`). The cause is the intent shape of the first start (derived from the difference between the second and the fourth row). A game that a Frontend starts with a launcher-shaped intent, or a game with a single-instance launch mode, gets no second instance.
- `ActivityManager.moveTaskToFront` needs the permission `REORDER_TASKS` (a normal permission, granted at install). The debug manifest has it. The release manifest has no such line. The task id comes from `dumpsys activity activities` through the Root Helper, because a normal app cannot list the tasks of other apps (derived, not measured). Use it only when the second instance is a problem in practice.

### Not measured or not needed

- Window of type 2038 with `FLAG_NOT_FOCUSABLE` over a game: not needed: design section "Windows" rejects 2038, and the window of type 2032 with the same flags is measured above.
- The same window without `FLAG_NOT_FOCUSABLE`: not needed: same reason. The focusable window of type 2032 is measured above.
- `SYSTEM_ALERT_WINDOW` through the Root Helper: not needed: design section "Windows" rejects 2038.
- Refresh rate, status bar and immersive mode when a window opens: measured above. The refresh rate mode did not change. The status bar and the navigation bar hide while the focusable window is open, and show again when it closes, over a game that does not hide them.
- Real games: not measured. The stand-in and the game probe have no pause logic on the loss of the focus. A real game may pause on `onWindowFocusChanged(false)`. The owner checks that with a real game (design section "Checks").

## Screenshot

Measured 2026-12-21 over adb, with the debug build of Atrio (probe service enabled, `canTakeScreenshot` set in `app/src/debug/res/xml/probe_service.xml`) and the stand-in game in front. Evidence files are in `.scratch/checks/1.3/`.

Route: **`AccessibilityService.takeScreenshot(DEFAULT_DISPLAY, ...)`, saved by Atrio**. The fallback `performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)` also works, and it is not needed.

- `takeScreenshot` succeeded in 30 of 30 calls, 0.6 s or more apart (no failure code). The result is a 1920 x 1080 hardware buffer. One call takes 9 to 28 ms until the callback (`s2b-shot-delays.log`, `s2-screenshot.log`, lines `shot`).
- The image holds the probe window while the window is up. This is the control: 2 of 2 images, for the bar window and for the Overlay window (`s2b-shot-delays.log`, lines `shot <kind> with`).
- The image still holds a window that was just removed. After `removeView`, 4 of 8 images held it when the call came at once or at the next frame (`Choreographer` frame callback). From a delay of 16 ms, 0 of 20 images held it (delays 16, 25, 33, 50 and 100 ms, two runs, two windows). **Waiting one frame is not enough. A delay of 16 ms (two frames at 120 Hz) gave a clean image every time: use 50 ms as the margin** (`s2b-shot-delays.log`, field `holds`).
- The control image of the Overlay window shows the window, the text of the probe and the game under the tint. The status bar of the stand-in game is under the tint too (`s2b-probe13-overlay-with.png`).
- `performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)` returned true. The process `com.android.systemui:screenshot` (`TakeScreenshotService`) saved the file `/sdcard/Pictures/Screenshots/Screenshot_<yyyyMMdd-HHmmss>.png`, for example `Screenshot_20261221-110132.png` (20225 bytes). The `MediaStore` row has `relative_path` `Pictures/Screenshots/`, `mime_type` `image/png` and `owner_package_name` `com.android.systemui`. The folder did not exist before the call (`s2-screenshot.log`, section B).
- The system UI over the game: a white flash first (0.3 s), then a preview chip at the bottom left (thumbnail, a close button, a share button and an edit button). The window is `ScreenshotAnimation`. It takes the focus: `mCurrentFocus` names it at 0.3, 1.0 and 2.5 s, and the stand-in game has the focus again at 4.5 s. The log shows the window removed 6.4 s after the call (`s2-screenshot.log` section B, `s2-global-t0.3.png`, `s2-global-t1.0.png`, `s2-global-t2.5.png`, `s2-global-t4.5.png`).
- The check removed the file with `rm` by its exact name. The `MediaStore` row went with it, and the folder was removed with `rmdir` (`s2-screenshot.log`, sections C and the restore).
- Not needed: whether the system screenshot holds the windows of Atrio. The design section "Session actions" closes the Overlay and removes the bar window and the message window before the screenshot.

## Recording with a media projection

Measured 2026-12-21 over adb, with the debug build of Atrio and the stand-in game in front. The debug manifest declares `RECORD_AUDIO`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION`, a foreground service `CaptureProbeService` of type `mediaProjection` and the activity `CaptureProbeActivity` (`app/src/debug/kotlin/sh/cappyt/atrio/probe/CaptureProbe.kt`). The activity is protected with `DUMP`. Evidence files are in `.scratch/checks/1.3/`: `s3-recording.log`.

Route: **the Root Helper allows the operation `PROJECT_MEDIA`, and the capture intent returns at once**. The dialog does not stay, so task 1.4 writes no delta of the spec `session-actions`.

- The Root Helper ran `pm grant sh.cappyt.atrio android.permission.RECORD_AUDIO`, `pm grant ... android.permission.POST_NOTIFICATIONS` and `appops set sh.cappyt.atrio PROJECT_MEDIA allow` in one call of 53 ms. Each command returned 0. `POST_NOTIFICATIONS` was `granted=false` before and `granted=true` after. `appops get` shows `PROJECT_MEDIA: allow`.
- The capture intent (`MediaProjectionManager.createScreenCaptureIntent()`) returned `RESULT_OK` with data 27 ms after the activity started (run with the tone) and 23 ms after (run with no tone). The system showed no dialog: the result came before any dialog could draw.
- The foreground service of type `mediaProjection` took the projection with `getMediaProjection`. A virtual display of 960 x 540 into an `ImageReader` delivered 122 and 121 frames in 2 s.
- A playback capture (`AudioPlaybackConfiguration` for the usages game, media and unknown, 48 kHz stereo, 3 s) holds the tone of the stand-in game. With the tone on, the RMS is 0.337 and the amplitude at 1000 Hz is 0.464. The amplitudes at 250, 500, 800, 1200, 2000 and 4000 Hz are 0.0001 or less. The stand-in plays the tone with the usage `USAGE_GAME` at the music volume 1 of 15, and the capture level does not depend on that volume (a sine of 16000 of 32768 has an amplitude of 0.488). With no tone, the RMS and all seven amplitudes are 0.00000.
- A second start of the stand-in with `am start -n <component> --es tone on` brings the running task to the front and does not deliver the extra (the first run of this check had no tone: 0 players). A script that needs the tone runs `am force-stop sh.cappyt.atrio.test` first.
- Not measured, not needed: the capture intent with the operation at its default (the system dialog). The route above shows the intent works with no dialog. The check also records no file: the muxer and the encoders belong to task 2.4.
- Side effect of the debug build: its install adds `RECORD_AUDIO: ignore` and `Uid mode: POST_NOTIFICATION: ignore` to the list of `appops get sh.cappyt.atrio`. They stay after the install of the release build. `appops set sh.cappyt.atrio RECORD_AUDIO default` and `appops set --uid sh.cappyt.atrio POST_NOTIFICATION default` reset them. The list then holds the entries with the mode `default` (`s3-recording.log`, the restore).

## Restart of the process of Atrio

Measured 2026-12-21 over adb, with the debug build of Atrio and the probe service on (`enabled_accessibility_services` holds `sh.cappyt.atrio/sh.cappyt.atrio.probe.ProbeService`). Each case ran with the Hub in front and with the stand-in game in front. The Root Helper commands ran from the probe process `sh.cappyt.atrio:ctlprobe`, which is a second process of Atrio. Evidence files are in `.scratch/checks/1.3/`: `s4-restart.log`, `s6-rebind.log`, `s7-restart-route.log`.

| Command | Main process ends | Home role |
|---|---|---|
| `am force-stop sh.cappyt.atrio` from `adb shell` | No, 2 of 2. The pid stays and the service stays bound. The log has `W ActivityManager: forceStopPackage skipped (accessibility enabled): sh.cappyt.atrio` | Stays |
| `am force-stop sh.cappyt.atrio` through the Root Helper | No, 2 of 2. Same log line. The call returned `rc=0` | Stays |
| `am kill sh.cappyt.atrio` from `adb shell` or through the Root Helper | No, 4 of 4. In the 2 shell cases the background process `sh.cappyt.atrio:ctlprobe` ended. In the 2 Root Helper cases the probe process logged no reply, so it ended too | Stays |
| `kill <pid>` through the Root Helper (`rc=0`) | Yes, 2 of 2 (log: `Process sh.cappyt.atrio (pid ...) has died`) | Stays |
| `kill -9 <pid>` through the Root Helper (`rc=0`) | Yes, 2 of 2 | Stays |

- The role stays in all 12 cases: `dumpsys role` names `sh.cappyt.atrio` as the holder of `android.app.role.HOME`, and `resolve-activity` names `sh.cappyt.atrio.HomeActivity` (`s4-restart.log`, line `role=`).
- The firmware guard is the entry in the list. With the entry removed, `am force-stop sh.cappyt.atrio` through the Root Helper runs: the log shows `Force stopping sh.cappyt.atrio appid=10216 user=0: from pid 491`, `Killing ...:ctlprobe ... stop sh.cappyt.atrio` and `Force stopping service ... ProbeService`. The main process did not run in that control (an earlier case had ended it), so the control shows the guard and not the end of the main process (`s4-restart.log`, section "control").
- With the Hub in front, `kill` and `kill -9` remove the Hub activity (`Force removing ActivityRecord{... HomeActivity}: app died, no saved state`). The system does not start it again. The top activity becomes the next task of the stack: `com.android.launcher3/com.android.quickstep.RecentsActivity` in 2 of 2 cases of `s4-restart.log`, and the stand-in game in 4 of 4 cases of `s6-rebind.log`. A script starts the Hub with `am start -n sh.cappyt.atrio/.HomeActivity -a android.intent.action.MAIN -c android.intent.category.HOME`.
- With the stand-in game in front, the game stays the top activity when the main process of Atrio ends (`s4-restart.log`, line `top=`).

Route for a script on a computer (adb shell only, no Root Helper): **write the list without the entry, run `am force-stop sh.cappyt.atrio`, write the list with the entry, then start the Hub**. The Root Helper is not reachable from `adb shell`, so `kill` has no route for the release build there.

1. `adb shell settings put secure enabled_accessibility_services '<list without the entry>'`: the service unbinds at once (`unbound after 0,0 s`, 3 of 3).
2. `adb shell am force-stop sh.cappyt.atrio`: the firmware does not skip it. The main process ends (3 of 3, with the Hub in front once and with the stand-in game in front twice). The log has `Force stopping sh.cappyt.atrio appid=10216 user=0: from pid <pid of am>`.
3. `adb shell settings put secure enabled_accessibility_services '<list with the entry>'`: the system starts a new process and binds the service at the first check after the write (3 of 3). No back-off applies, because this is no death of a bound process.
4. `adb shell am start -n sh.cappyt.atrio/.HomeActivity -a android.intent.action.MAIN -c android.intent.category.HOME`: the Hub is the top activity again (3 of 3). The role holder is `sh.cappyt.atrio` after each step (`s7-restart-route.log`, lines `role=`).

After step 2 with the Hub in front, the top activity is `com.android.launcher3/com.android.quickstep.RecentsActivity`, not the Hub (`s7-restart-route.log`, first case).

Does the system bind the service again after the main process ends? Yes, with a growing delay (`s4-restart.log`, `s6-rebind.log`):

| Death (kill or kill -9) in a row | Seconds until `onServiceConnected` |
|---|---|
| 1st | 1.0 in `s4-restart.log`, 1.0 in `s6-rebind.log` |
| 2nd | 4.0 in `s4-restart.log`, 4.0 in `s6-rebind.log` |
| 3rd | 16.0 in `s6-rebind.log`. None in the 6 s of the poll in `s4-restart.log` |
| 4th to 6th | None in 60 s, 3 of 3 in `s6-rebind.log`. None in the 6 s of the poll for the 4th in `s4-restart.log` |

- The delays 1, 4 and 16 s fit a back-off with a factor of 4. This reading comes from the numbers, not from the code.
- The start of the Hub (`am start` of `HomeActivity`) starts a new process, and the service connected at once in each of the 3 cases that had no bind after 60 s (`s6-rebind.log`, "after am start of the Hub"). So the Hub does not depend on the back-off.
- The write of the list without the entry and then with it also binds the service again: measured in task 1.1 (see "Measured on the device" of the accessibility key filter).

## Foreground app and force stop for a non-system app

| Need | Route | Condition | Evidence |
|---|---|---|---|
| Foreground app | `UsageStatsManager.queryEvents` | `PACKAGE_USAGE_STATS` appop, which the user grants in the settings. The Root Helper can write it with `appops set` (not measured). The call returns the last `ACTIVITY_RESUMED` event, with a delay of seconds | AOSP, `aosp13/UsageStatsManager.java:515-530`, `:570` |
| Foreground app | Accessibility service, event `TYPE_WINDOW_STATE_CHANGED` | An enabled service. The event carries the package name, and the service config can narrow `packageNames`. Game Assistant narrows its own to `com.android.systemui` and `com.android.launcher3`. It uses the event only to see panes, and it takes the package from the task stack listener | decompiled, `GameAssistant/resources/res/xml/foreground_accessibility_service_config.xml`, `ForegroundAppMonitorV4Service.java:onAccessibilityEvent` |
| Foreground app | `TaskStackListener` | `registerTaskStackListener` needs `MANAGE_ACTIVITY_TASKS`, a signature permission. A normal app gets a `SecurityException` | decompiled, `services/wm/ActivityTaskManagerService.java:4606-4609`, `:2296-2307`. Game Assistant uses it with a system uid: `GameAssistant/sources/p060y0/f.java:223` |
| Foreground app | `ActivityManager.getRunningTasks` | Returns only the tasks of the caller for a normal app. `REAL_GET_TASKS` or privileged `GET_TASKS` lifts that | AOSP, `aosp13/ActivityManager.java:2270-2275`, decompiled `ActivityTaskManagerService.java:4153-4165` |
| Foreground app | Root Helper, `dumpsys activity activities` with `topResumedActivity` | Root shell, 23 to 28 ms for a call in the client wrapper (measured 2026-12-21). The text is a debug format. The reply holds the task id after the component (`t1105`) | [Root Helper](root-helper.md), "Phase 3 measurements". Output forms below |
| Force stop | `ActivityManager.forceStopPackage` | `FORCE_STOP_PACKAGES`, signature permission | decompiled, `services/am/ActivityManagerService.java:10995-10999`. AOSP, `aosp13/ActivityManager.java:4003-4004` |
| Force stop | Root Helper, `am force-stop <package>` | Root shell. It reaches the same `forceStopPackage`, with the two guards below. On the stand-in game the process is gone when the call returns (59 ms, measured 2026-12-21) | `.scratch/checks/1.3/s1-readings.log`, section F |
| Kill background | `ActivityManager.killBackgroundProcesses` | `KILL_BACKGROUND_PROCESSES`, a normal permission. A normal app can kill only its own processes | AOSP, `aosp13/ActivityManager.java:3935-3943` |

### Guards of the firmware `forceStopPackage`

- The firmware returns at once, with a log line and no error, when the package has an enabled accessibility service. The check runs before the permission check (decompiled, `ActivityManagerService.java:10987-10990`, `:11195-11211`).
- The firmware returns at once for `com.baidu.otasdk`, `com.odin.ota`, `com.baidu.installerplugin`, `com.android.launcher3`, and for each package in the `Settings.System` list `app_whiteList` (decompiled, `ActivityManagerService.java:10991-10994`, `:13376-13395`). The dump has no `app_whiteList` key (settings dump, `now_system.txt`).
- The guard for an enabled accessibility service applies to `am force-stop` too, from the shell and through the Root Helper (measured 2026-12-21, 4 of 4 calls, `.scratch/checks/1.3/s4-restart.log`). The call returns `rc=0` and the log has `W ActivityManager: forceStopPackage skipped (accessibility enabled): sh.cappyt.atrio`. The second guard (the package list) was not measured: no test package is on it.
- So a game that is an enabled accessibility service cannot be force stopped. A normal emulator or game is not.

### Vendor code that stops apps

- Game Assistant, Handheld Settings and the vendor launcher call `forceStopPackage` and `killBackgroundProcesses` for their "clean memory" actions. Each skips system apps, persistent apps, the input method and the wallpaper (decompiled, `GameAssistant/sources/p060y0/g.java:216-227`, `:250-275`, `RetroidLauncher/sources/com/ro/common/task/CleanProcessTask.java:239-241`).
- Game Assistant takes the foreground package from the task stack listener, with `getRunningTasks` as a fallback (decompiled, `GameAssistant/sources/p052u0/g.java:38-63`). It sends `com.retrostation.action.FOREGROUND_PACKAGE_CHANGED` with the extra `current_package` through a copy of `LocalBroadcastManager`, inside its own process (decompiled, `ForegroundAppMonitorV4Service.java:s()`, `GameAssistant/sources/O/a.java`). Atrio cannot receive it.

### Measured on the device

Measured 2026-12-21 over adb, with the debug build of Atrio and the stand-in game. Evidence files are in `.scratch/checks/1.3/`: `s1-readings.log` (sections E, F, G) and `s4-restart.log`.

- `am force-stop sh.cappyt.atrio.test` through the Root Helper on the stand-in game: the process is gone when the call returns. The call `am force-stop <pkg>; echo gone=[$(pidof <pkg>)]` took 59 ms and returned `0|gone=[]`. The call `am force-stop <pkg>; sleep 0.3; pidof <pkg>` took 380 ms and returned `1|` (`pidof` found nothing). After the stop the top activity is the Hub (1 of 1) (`s1-readings.log`, F, `f1` and `f2`).
- The same for a package with an enabled accessibility service: the silent skip is confirmed. The call returns `rc=0` in 27 to 31 ms and the process stays (see the section "Restart of the process of Atrio"). The log line is `forceStopPackage skipped (accessibility enabled): <package>` (`s4-restart.log`).
- `dumpsys activity activities | grep -m1 topResumedActivity` through the Root Helper, stand-in game in front: the reply is `0|    topResumedActivity=ActivityRecord{17c6b44 u0 sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame} t1105}`. The first field is the exit code of `grep`. The line holds the user, the component and the task id after `}`: `t1105`. A parser reads the task id with `\bt(\d+)\}$` and the package with `u0 ([^/ ]+)/`. The time is 23 to 28 ms in the wrapper (10 calls) and 13 ms without it (2 calls). The line can be followed by `Failed to write while dumping service activity: Broken pipe` after the byte 0x1E (1 of 10 calls).
- Values in other states (`s1-readings.log`, E):
  - A focusable window of Atrio (type 2032, `AtrioProbeOverlay`) over the game: `mCurrentFocus` names the window of Atrio, and `topResumedActivity` still names the stand-in game with the same task id (3 of 3). The return from a window of Atrio reads the game.
  - A translucent activity of Atrio over the game: `topResumedActivity` names `sh.cappyt.atrio/.probe.OverlayProbeActivity` with its own task id `t1106` (3 of 3). The game task id is not in the reply then.
  - The keyguard showing (screen off, then on, no dismiss): `mCurrentFocus` is `NotificationShade`, and `topResumedActivity` returns `1|` with no line (3 of 3). After `wm dismiss-keyguard` the reply names the game again.
  - A system dialog in front: not measured. The check opened none, and no step needs it.
- `UsageStatsManager.queryEvents`: not needed: the design section "Session actions" reads the app in front with `topResumedActivity`, and the section "Readings of the bar" rejects the polling of `UsageStatsManager`.
- An accessibility service with `TYPE_WINDOW_STATE_CHANGED` and no `packageNames` filter sees the change of the app in front. In 5 starts that changed the app in front (2 of the stand-in game, 3 of the Hub), the first event with the new package came 33 to 59 ms after the log line that preceded `am start` (it includes the start of the `am` process). The event reaches the service 0 to 3 ms after its event time for the game and 14 to 19 ms for the Hub (`lag` field). Windows that are not activities send the event too: the class `android.widget.ImageView` of `com.rp.gameassistant` came in 2 of 2 starts of the game. A reader takes the package from an event only when its class is an activity, as the design section "Readings of the bar" says (`s1-readings.log`, G).
- The `FORCE_STOP_PACKAGES` check with the Root Helper identity: `am force-stop` passed on the stand-in game (the process ended). SELinux does not block it.
