# Design

## Context

This change is phase 3 of `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. Repository paths start at the repository root. A path on the device starts with `/`.

- Phases 1 and 2 are the base. Their designs are `openspec/changes/archive/2026-12-18-add-home-hub/design.md` and `openspec/changes/archive/2026-12-18-add-device-panel/design.md`. This file names only what changes or is new.
- The static facts for this phase are in `docs/device/framework.md`, `docs/device/input.md` (section "Home key path") and `docs/device/game-assistant.md` (sections "Readings" and "Overlay"). They come from decompiled code, AOSP and settings dumps. Group 1 of `tasks.md` measures them.
- The approved render is `docs/design/screens/5-overlay.png`, with its sizes in the section "Overlay" of `docs/design/README.md`.
- The owner asked for a performance bar that is more compact than the bar of the render. It adds the CPU load and the memory in use. Task 3.1 draws it.
- `CLAUDE.md` holds the rules of a device script.

Terms of this file:

- Atrio is the app. The Hub is its home screen and its pages. The service is the accessibility service of Atrio, `OverlayService`.
- The app in front is the app whose activity has the focus of the system, when that app is not Atrio. In this file, "the app" alone means the app in front.
- The Overlay window, the bar window and the message window are the three windows that the service draws.
- The bar is the performance bar. The bar window shows it while the Overlay is closed. The switch "Performance bar" turns the bar window on.
- The vendor key is the setting `Settings.System.prevent_press_home_accidentally`. The Home protection is the rule of Atrio that asks for a second short press of the Home button within 2 s. The store field `homeProtection` holds its switch.
- The client `root` and the client `commandRoot` are the two Root Helper clients of phase 2. This change adds the client `readRoot`.
- The stand-in game is the activity `StandInGame` of the test APK `sh.cappyt.atrio.test`. A device check uses it in place of a game of the owner.
- Actions are the values of `Action`. On the controller style of the owner, `Confirm` is A, `Back` is B, `Options` is X, `Secondary` is Y, `Home` is L1 and `Library` is R1.

## Goals / Non-Goals

**Goals:**

- One route for the Home button over an app. A short press still shows the home screen.
- The Device Panel of phase 2 in the Overlay. It gains two parameters, and their defaults keep phase 2 as it is.
- No read of the Root Helper and no window while the Overlay is closed, the bar window is off and no message shows.
- A recording with the sound of the app, no system dialog, and no frame of the Overlay.

**Non-Goals:**

- A touch scheme, an App Profile or Tuning in the Overlay: phases 5, 4 and 7.
- A choice of the corner of the bar, a bar with the GPU load.
- A recording of the microphone.
- The removal of Game Assistant.

## Decisions

### Measurements before the wiring

Group 1 of `tasks.md` measured ten points on the device on 2026-12-21. The evidence is in `docs/device/input.md` (sections "Measured on the device" and "Measured with the owner") and `docs/device/framework.md`.

| Point | Route | Measured result |
|---|---|---|
| Home button over an app | The key filter of the service consumes the Home down and up | The physical button arrives at the key filter as `KEYCODE_MOVE_HOME` (122), source `0x501`. A consumed down and up keep the app in front, for a short press and for a hold of 5 s. No repeat arrives |
| Delay of the key filter | No change | A passed gamepad key reaches the app after a median of 2 ms, with and without a filter of Atrio |
| Keys from a script | `sendevent` of `KEY_HOME` (102) into `/dev/input/event7` | The key filter sees it as the physical button. `input keyevent 3` skips the key filter and always goes home |
| Overlay window | A window of type `TYPE_ACCESSIBILITY_OVERLAY` that takes the focus | It takes the gamepad keys and motion. The app below loses the focus, stays resumed and keeps drawing |
| Return from the Device Page | `ActivityManager.moveTaskToFront` with the task id of the app | `LauncherApps.startMainActivity` starts a second instance for an app that a Frontend started with a component and no launcher category. `moveTaskToFront` does not |
| Frame rate and CPU load | One call each second on the client `readRoot` | 26 to 37 ms for one call. A game at 60 frames a second reads 59.8 to 60.9 |
| Three clients at once | Three clients | Two calls of 3 s on two clients did not delay the third client |
| Recording with no dialog | The Root Helper grants the permissions and allows `PROJECT_MEDIA` | The capture intent returns `RESULT_OK` in 27 ms with no dialog. The playback capture holds the sound of the app |
| Screenshot | `takeScreenshot` of the service, 50 ms after the windows of Atrio go | 30 of 30 calls succeed. One frame after `removeView`, 4 of 8 images still showed the window. From 16 ms, 0 of 20 did |
| Service after the process dies | The system binds the service again. A start of the Hub binds it at once | The system binds again after 1 s, 4 s and 16 s, then stops trying. A start of the Hub binds the service at once |

- The vendor protection acts at the Controller Driver, before Android: with the vendor key at 1, the first press never reaches the key filter (measured with the owner). So the section "Home protection" holds.
- A script restarts the process of Atrio in four steps: write the list without the entry of the service, `am force-stop sh.cappyt.atrio`, write the list with the entry, `am start` the Hub. `am force-stop` and `am kill` alone do not end the process while the service is on. `CLAUDE.md` holds the rule.

Rejected: the listener for `HOME` at the Controller Driver as the route. It also stops the press (measured with the owner), but it needs an undocumented vendor binder and a second connection. The key filter is a public interface that the service needs anyway.

### Home protection

Atrio takes the Home protection over from the vendor key.

- The decompiled code shows that the listener of Handheld Settings sees `HOME` at the Controller Driver before Android (`docs/device/input.md`). With the vendor key at 1, the first short press likely never reaches the key filter, and a long press never opens the Overlay.
- The handover runs where the state of the service changes. `HomeHandover` in `device` holds the rule, with the root call and the reads and writes of the store as function values. `device` may import `root` only, so the store stays outside it.
- Take: in `onServiceConnected`, the service reads the vendor key. When the key is 1, it sets `homeProtection` to true and writes 0 to the key on the client `root`. When the key is 0 and `homeProtection` is null, it sets `homeProtection` to false.
- Watch: while the service is connected, it observes the vendor key with `VendorSettings.observeInt`. A change to 1 runs the take again.
- Give back: in `onUnbind`, the service writes 1 to the vendor key when `homeProtection` is true. The vendor protection then acts while Atrio cannot.
- At each start of the process of the Hub, `HomeHandover.atStart` covers a process that died without `onUnbind`. When `enabled_accessibility_services` does not hold the entry of the service and `homeProtection` is true, it writes 1 to the vendor key. The Hub runs it before the setup step.
- The Overlay section of the settings has the switch "Home protection". It changes only `homeProtection`.
- When the owner turns the vendor key on again in Handheld Settings, the watch takes it over again at once.
- `VendorKeys.HomeProtection` names the key.

Rejected: read the vendor key and apply its rule in the service. With the vendor key at 1, the vendor listener likely swallows the first press before the key filter sees it. The rule of Atrio would then never run.

### Packages

The import table of phase 1 gains two shared packages and changes one.

| Package | Kind | Holds | May import |
|---|---|---|---|
| `overlay` | Shared | `HomePress`, `FrontApp`, `OverlayModel`, `SessionCommands`, the composables of the Overlay and of the session panel | `device`, `design`, `input`, `feedback`, `panel`, `root` |
| `capture` | Shared | The recording: `RecordState`, `Recorder`, `CaptureActivity`, `RecordService`, the encoders, the file | none |
| `device` | Shared | As in phase 2, the readings of the bar, and `HomeHandover` | `root` |

- `overlay` does not import `capture`. The Overlay gets the recorded time as `recordedMillis: Long?`: the milliseconds of recorded frames, which `Recorder` updates each second, or null when no recording runs.
- The base package gains `OverlayService` and `OverlayHost`. `OverlayHost` implements `PanelHost` for the Overlay, as `Hub` does for the home screen.
- `ProcessWide` gains the store of the process and the client `readRoot`. `Hub` and the service use the same store.
- The service runs in the process of Atrio.
- A file of the base package, the manifest and the Gradle files have one owner at a time: the wiring task of `tasks.md`.
- The version catalog gets no new entry. The service hosts Compose with `ComposeView`. A small owner object of the windows is the `LifecycleOwner` and the `SavedStateRegistryOwner`, with the libraries that the app has.

Rejected: the service in a process of its own. It would need a second store, second clients and a second set of Command Tiles, and the two processes would write the same files.

### Store of the process

- `ProcessWide.store(context)` gives one `HubStore` for the process.
- `HubStore` gains `state: StateFlow<HubState>` and `update(transform)`. `update` writes under a lock, so two writers never lose a field.
- `Hub` reads and writes through that store. The service reads `readingsOverApps` and `homeProtection` from its state.
- `HubState` gains `readingsOverApps` (default false), `homeProtection` (`Boolean?`, default null: never read) and `overlaySetupDone` (default false).
- The debug option `atrio.set` of phase 1 sets the three fields: `readings_over_apps=true|false`, `home_protection=true|false|null` and `overlay_setup_done=true|false`. `null` returns `homeProtection` to its default.

### Overlay service

- `OverlayService` extends `AccessibilityService`.
- Its config `app/src/main/res/xml/overlay_service.xml` sets `canRequestFilterKeyEvents`, `canTakeScreenshot`, the flag `flagRequestFilterKeyEvents`, the event type `typeWindowStateChanged`, no `packageNames`, no `canRetrieveWindowContent`, and the description `overlay_service_description`.
- The manifest entry has the permission `android.permission.BIND_ACCESSIBILITY_SERVICE`, so only the system binds it.
- The Overlay window passes each key that the key map does not use back to the system, so the volume keys still change the volume.
- `onKeyEvent` answers on the main thread within 5 ms. It consumes only the Home button, as the section "Home key" says. Every other key goes on, so the Overlay window gets the gamepad keys.
- `onAccessibilityEvent` feeds `FrontApp`. It does no binder call: `FrontApp` runs the activity check on a thread of its own.
- The service sets `ProcessWide.overlayConnected` to true in `onServiceConnected` and to false in `onUnbind`. The settings show that flag.
- The service runs the take, the watch and the give back of the section "Home protection". A take makes at most 3 attempts, 1 s apart, when its root write fails. The give back runs in a scope that outlives the service.
- The receiver of `ACTION_SCREEN_OFF` and `ACTION_USER_PRESENT` is exported: System UI sends `ACTION_USER_PRESENT`, and a receiver that is not exported does not get it (measured). Both actions are protected broadcasts, so no app can send them.
- The service holds the three windows, the `OverlayHost` and a `MessageTimer`.
- At `ACTION_SCREEN_OFF`, the service cancels an open Home press and its long press timer, removes the Overlay window at once (also during its close), removes the bar window and stops the readings. The long press timer opens the Overlay only while the screen is on and unlocked. `Recorder` stops a recording on its own. At `ACTION_USER_PRESENT`, the service shows the bar window again when the rules of the section "Windows" allow it.
- When the service disconnects, it removes its windows.

### Home key

`HomePress` in `overlay` is a pure rule. It takes events and the time, and it gives an answer and an effect. The service feeds it the key events of the key filter, and runs the effect.

The service treats `KEYCODE_HOME` (3) and `KEYCODE_MOVE_HOME` (122) as the Home button. The physical button arrives as 122 (measured).

Inputs at the down event: what is in front (the Hub, the app, the lock screen, or nothing yet), whether the Overlay is open, and `homeProtection`.

The first row that matches gives the answer.

| Event | Condition | Answer | Effect |
|---|---|---|---|
| Down | A consumed press is open (a repeat, or a second down) | Consume | None |
| Down | The event time is more than 500 ms old | Pass | None |
| Down | The Overlay is open | Consume | At the up: close the Overlay and go home |
| Down | The Hub, the lock screen or nothing is in front | Pass | None |
| Down | The app is in front | Consume | Start the long press timer |
| Long press timer ends | The key is still down | None | Open the Overlay |
| Up | No press is open, or its down passed | Pass | None |
| Up | The down marked "close and go home" | Consume | Close the Overlay and go home |
| Up | The long press timer ended | Consume | None |
| Up | `homeProtection` is not true | Consume | Go home |
| Up | No warning less than 2 s ago | Consume | Show the warning for 2 s |
| Up | A warning less than 2 s ago | Consume | Go home |

- The long press time is `ViewConfiguration.getLongPressTimeout()`. It reads `long_press_timeout`, which is 400 on the device.
- The key filter gets no repeat, so the long press timer of `HomePress` is the only long press (measured).
- Go home is `performGlobalAction(GLOBAL_ACTION_HOME)`.
- The 500 ms row covers a down that waited behind the main thread longer than the system lets a key filter hold a key.
- The repeats of a passed down pass too, so the system sees the whole press. `homeProtection` is read at the down. Go home clears the warning.

Rejected: a long press of M1 or M2 at the Controller Driver. The owner maps those buttons in games, and the glossary names the long press of Home as the way to the Overlay.

### App in front

`FrontApp` in `overlay` keeps what is in front: the Hub, an app with its package and label, or nothing.

- An event `TYPE_WINDOW_STATE_CHANGED` changes what is in front only when its class is an activity of its package. A dialog, a pane of the System UI or a window of the service changes nothing.
- The package `sh.cappyt.atrio` with the class `HomeActivity` means the Hub is in front. Each other activity of Atrio, such as `CaptureActivity`, changes nothing.
- The lock screen comes from `KeyguardManager.isKeyguardLocked` at the down event, not from events.
- The label comes from the package manager.
- Before the first event, nothing is in front.
- Package visibility limits the activity check to apps with a launcher activity. An event of another app changes nothing, so a Home press there follows what was in front before.

Rejected: `UsageStatsManager` or `dumpsys activity` once a second. Both poll, and the service already gets each change as an event.

### Windows

All three windows have type `TYPE_ACCESSIBILITY_OVERLAY` and host one `ComposeView` each.

| Window | Size and place | Focus and touch | Shown |
|---|---|---|---|
| Overlay window | The whole screen, with the system bars hidden | It takes focus and touch | While the Overlay is open |
| Bar window | The size of the bar, at the place of task 3.1 | No focus, no touch | See below |
| Message window | The size of the message, centred, 16 dp from the top | No focus, no touch | While the `MessageTimer` of the service has a text |

- The Overlay window asks the insets controller to hide the system bars, so a game in immersive mode keeps its look.
- The Overlay window maps its key events and its gamepad motion events with the key map and the stick driver of phase 1. The service and `HomeActivity` share one adapter for that.
- The bar window shows when `readingsOverApps` is true, the Overlay is closed, the app is in front, and the screen is on and unlocked.
- The Overlay window draws its own bar at the place of the bar window.

Rejected: windows of type `TYPE_APPLICATION_OVERLAY`. They need the permission to draw over apps, and they cannot take the focus over a game in immersive mode without a visible change of the game.

### Overlay layout and focus

Layout, as in `docs/design/screens/5-overlay.png`, with the sizes of the section "Overlay" of `docs/design/README.md` and the bar of task 3.1:

- The veil `#0A0A14` at 0.65 opacity covers the screen. It fades in over 120 ms.
- The bar sits at the top left, at the place of the bar window.
- The session panel is a `ListPanel` with the label of the app as its title. It sits 14 dp from the left and the bottom, and slides in from the left over 150 ms.
- The Device Panel sits at the right, as on the home screen. It slides in from the right over 150 ms.
- The close fades and slides out over 120 ms. The open gives the sound of a page that opens. Each close, the Home button included, gives the sound and the haptic of `Back`.
- The service builds the sound tracks at the Home down that starts the long press timer, so the open sound is ready at the open. It frees them when the press ends with no open, and at the close.
- The key that closes the Overlay acts on its down. The Overlay window keeps the focus until the up of that key, or for at most 300 ms, so the app gets no up without a down. Then it stops taking the focus, and the app gets it back.

The Device Panel gains two parameters, and their defaults keep phase 2 as it is:

- `inFocus` (default true). When false, the panel shows no focus ring and no highlight.
- `focusKey` (default 0). A new value puts the focus on the performance row.

`OverlayModel` in `overlay` holds the panel in focus and the row in focus of the session panel. It sees each action first:

| Action | Session panel in focus | Device Panel in focus |
|---|---|---|
| `MoveUp`, `MoveDown` | Move between the rows, stop at the ends | The handler of the Device Panel |
| `MoveLeft`, `MoveRight` | Nothing, no sound | The handler of the Device Panel |
| `Confirm` | The action of the row | The handler of the Device Panel |
| `Home` (L1) | Nothing, no sound | Focus to the session panel, on the resume row |
| `Library` (R1) | Focus to the Device Panel: a new `focusKey` | Nothing, no sound |
| `Back`, `Secondary` (Y) | Close the Overlay | Close the Overlay |
| `Options` (X) | Close the Overlay and open the Device Page | Close the Overlay and open the Device Page |
| `Settings` | Nothing, no sound | Nothing, no sound |

- The handler of the Device Panel is the handler that the panel registers with `PanelActionHandler`. `OverlayHost` keeps it and gives it to `OverlayModel`, and its outcome passes through.
- Outcomes of `OverlayModel`: a move gives `Moved`, and a move at an end gives `Silent`. `Confirm` on resume, `Back` and `Secondary` give `Closed`. `Confirm` on another row gives `Confirmed`. `Options` gives `Opened`. A focus change with `Home` or `Library` gives `Moved`.
- The focus starts on the resume row at each open.
- Session rows and their glyphs: resume (`Play`), screenshot (`Camera`, new), record (the record mark, new), close the app (`Close`).
- The Device Panel keeps its legend of phase 2: `Options` "All settings", `Back` "Close".
- The session panel shows the legend that moves the focus. With the session panel in focus: `Library` "Device", `Back` "Close". With the Device Panel in focus: only `Home` "Session", at the opacity of the footer of the Device Panel.
- `OverlayHost.legendEntry` gives the letter of the controller style in use.

Rejected: `Home` "Session" in the legend of the Device Panel. With the three entries, the Italian legend is 388 dp wide, and the panel has 312 dp (measured with the font of the mock).
- Touch: a tap on a session row runs it. The Device Panel keeps its touch actions. A tap on the veil outside the two panels closes the Overlay.

### Overlay host

`OverlayHost` in the base package implements `PanelHost`. Its parts run only while the Overlay is open, except the readings while the bar window shows.

- It builds its own `DeviceFunctions`, `Volume` and `DeviceReadings` with the client `root`, as `Hub` does. The Hub and the Overlay are never in front at the same time, so their readings never run together.
- `volumeLevel` follows the system while the Overlay is open.
- `tiles`, `runningTile` and `runTile` come from `ProcessWide.commandTiles`. The host collects the tile messages while the Overlay is open.
- It collects the failed writes of its `DeviceFunctions` while the Overlay is open, and says them.
- `report` plays the sound and the haptic of phase 1, with the switches of the store. The service acquires the feedback at the Home down that starts the long press timer, and releases it as the section "Overlay layout and focus" says.
- `say` gives the text to the `MessageTimer` of the service. The warning of the Home protection lasts 2 s, and a go home clears it at once.

### Tile of the performance bar

The Device Panel gains a tile for the performance bar, after the tile of the charge limit and before the Command Tiles. The owner asked to switch the bar from the Overlay.

- The tile shows the glyph `Bars` (new: three vertical bars of 6, 11 and 16 units, on one base line) and the label "Barra" (English: "Bar"). It is active, in Accent, while `readingsOverApps` is true.
- Confirm or a tap switches `readingsOverApps` in the store of the process. The bar window follows the store at once.
- `PanelHost` gains `performanceBar: StateFlow<Boolean>` and `setPerformanceBar(on: Boolean)`. `Hub` and `OverlayHost` both give the store of the process.
- The tile shows on the home screen and in the Overlay. It is a setting of Atrio, not a Device Function: the Device Page does not show it.

Rejected: a row of the session panel. The owner chose the tile, which the Device Panel of the home screen shows too.

### Session actions

| Row | Effect |
|---|---|
| Resume | Close the Overlay |
| Screenshot | Close the Overlay, remove the bar window and the message window, wait 50 ms, take the screenshot, then show the windows again |
| Record | Close the Overlay and start a recording. During a recording, the row stops it |
| Close the app | Close the Overlay, run the close command, then go home |

Screenshot:

- The service waits until the Overlay window is gone, at most 1 s, then 50 ms more. It then calls `takeScreenshot` on the default display. The file name uses the package that was in front at the confirm. Atrio writes the image as PNG to `MediaStore.Images`, folder `Pictures/Screenshots`, name `Screenshot_<yyyyMMdd-HHmmss>_<package>.png`.
- `onFailure` of the callback, or a failed write, shows "Screenshot failed".

Rejected: `performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)`. It works, but the screenshot UI of the system takes the focus from the app for about 4 s (measured).

Close the app:

- The close command runs on the client `root` with a limit of 5 s: `am force-stop <package>; sleep 0.3; pidof <package>`. An output that is not empty means the app still runs.
- `SessionCommands` in `overlay` builds the command. It refuses a package that does not match `[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+`, and sends nothing for it.
- When the app still runs, when the package check refuses the package, or when the root call fails, the Hub goes home and the message window shows "<label> did not close".
- With nothing in front, the screenshot and the close only close the Overlay. The firmware does not stop an app that has an enabled accessibility service (decompiled).

The record row shows "Record", or "Stop recording" during a recording. The time of the recording shows only in the bar, after the record mark. It counts only the recorded frames, as `mm:ss`, and as `h:mm:ss` from one hour.

Rejected: the time in the record row. "Ferma registrazione 02:00" is 203 dp wide, and the label of a row has 178 dp (measured with the font of the mock).

### Recording in `capture`

`RecordState` is `Idle`, `Starting`, `Recording(recordedMillis, paused)` or `Stopping`. `recordedMillis` counts only the recorded frames, and `Recorder` updates it each second. `Recorder` holds it as a `StateFlow`, and is the one entry point: `start()`, `stop()`, `setPaused(on)`. Its `events` give `Failed`, `NoSound`, `LowSpace` and `Saved`, and the service says them.

Start:

- `Recorder.start` starts `CaptureActivity`: transparent, no history, excluded from recents, in a task of its own. It calls `MediaProjectionManager.createScreenCaptureIntent()`, gives the result to `RecordService`, and finishes.
- `RecordService` is a foreground service of type `mediaProjection`. It shows its notification first, then takes the projection.
- Video: a virtual display of 1920 x 1080 into the input surface of an H.264 encoder: profile High, 16 Mbit/s, a key frame each second, at most 60 frames a second.
- Sound: `AudioRecord` with an `AudioPlaybackCaptureConfiguration` for the usages game, media and unknown, into an AAC-LC encoder: 48 kHz, stereo, 192 kbit/s.
- `MediaMuxer` writes MPEG-4 into a pending `MediaStore.Video` item: folder `Movies/Atrio`, name `Atrio_<yyyyMMdd_HHmmss>.mp4`.
- Without the microphone permission, or when the system refuses the capture of app sound, the recording has no sound, and `events` gives `NoSound`.
- When the capture intent comes back with no result, or the projection fails, the state returns to `Idle`, the notification goes, and `events` gives `Failed`.

Pause:

- The service calls `setPaused(true)` before it adds the Overlay window, and `setPaused(false)` after it removes the window, at the end of the close.
- A recording that starts from the Overlay is paused until the Overlay window is gone.
- While paused, the encoders drop the video frames and the sound. The muxer shifts the next timestamps by the paused time, so the file has no gap and no frame of the Overlay.
- A stop from the Overlay therefore ends the file at the moment the Overlay opened.

Stop:

- `Recorder.stop`, the action of the notification, the screen off, a free space under 500 MB (a check each 10 s with `StatFs`), and the end of the projection by the system each stop the recording.
- The stop drains both encoders, closes the muxer and clears the pending flag. A file with no video frame is deleted.
- A stop during `Starting` cancels the start: the service releases the projection when it comes, deletes the item, and the state returns to `Idle`.
- A start that is still in `Starting` after 60 s ends as a failed start.
- A file with no video frame gives `Failed`, so the owner learns that nothing was saved.
- 500 MB is 500 x 2^20 bytes.
- When the service connects, `Recorder` deletes each pending item of Atrio in `Movies/Atrio`: a process that died left it.
- Notification channel "Recording", low importance, ongoing, with the text "Recording" and one action "Stop".

The bar window, when it is on, shows in the recording.

Rejected: `screenrecord` through the Root Helper. It records no sound, and it stops each file after 180 s.

### Readings of the bar

`DeviceReadings` gains `setBarReadings(on)`. While it is on, a loop of its own runs each second. It reads the frame rate, the CPU load, the memory in use, the temperature and the power into `DeviceState`. The fan speed stays a reading of `setFunctionReadings`. The root call is a function value, and the service gives `ProcessWide.readRoot`.

| Reading | Source | Text |
|---|---|---|
| Frame rate | The counter of `service call SurfaceFlinger 1013`: the first 8 hex digits of the reply. The rate is the change of the counter over the time between two reads | "60 fps" |
| CPU load | The first line of `/proc/stat`: 100 x (1 - change of idle and iowait / change of the total) between two reads | "34%" |
| Memory in use | `ActivityManager.MemoryInfo`: total minus available, in GB of 2^30 bytes, one decimal | "3.1 GB", with the decimal mark of the locale |
| Temperature | `readCpuTemperature()` of phase 1 | "41°" |
| Power | `readBatteryPower()` and its text of phase 2 | "6.2 W" or "+6.2 W" |
| Clock | The system clock, 24 h or 12 h as the system says | "21:47" |

- One call on `readRoot` each second gives the frame rate and the CPU load: `head -n 1 /proc/stat; service call SurfaceFlinger 1013`, with a limit of 1 s. The wrapper of the client joins the two output lines (`docs/device/root-helper.md`).
- A call that hangs holds only the slot of `readRoot`: the bar then hides the two readings until the binder returns.
- The first read gives no frame rate and no CPU load, because both need two reads. A counter that goes back gives no frame rate for that read.
- A read that fails gives null, and the bar hides that reading.
- The frame rate counts the frames that the screen shows. With the Overlay open, it counts the frames of the Overlay too.
- During a recording, the bar starts with the record mark and the time of the recording.
- The look of the bar comes from task 3.1. Its limits: at most 28 dp high, the six readings in the order of the table, Paper text on Ink, the glyphs `Chip`, `Memory` (new), `Temp` and `Bolt`.

Rejected: the reads on the client `root`. A call that hangs holds the slot of its client until the binder returns. The Device Function writes and the close command would then fail with `Busy` while the bar shows.

### Device Page from the Overlay and back

- `Options`, with either panel in focus, reads the task id of the app on the client `root`, with a limit of 1 s: `dumpsys activity activities | grep -m1 topResumedActivity`. The Overlay window leaves the app as the top resumed activity (measured).
- The service keeps the return target in `ProcessWide`, not in the intent: an intent of another app opens the Device Page with no return target.
- `topTaskId` in `overlay/TopTask.kt` takes the id from the text ` t<id>}` of the line that names the package of the app. It ignores the exit code: `grep -m1` can end `dumpsys` with a broken pipe (measured). Any other output gives no id.
- The service then closes the Overlay. It stores the return target (the component of the launcher activity of the app, and the task id when it has one) and starts `HomeActivity` with the action `sh.cappyt.atrio.DEVICE_PAGE`. The Hub takes the target once.
- The Hub opens the Device Page over the home screen and keeps the return target in memory. A new activity of the Hub loses it, and `Back` then shows the home screen.
- `Back` returns to the app. Each other way that closes the page clears the target.
- `Back` on the Device Page with a return target closes the page. With a task id, the Hub calls `ActivityManager.moveTaskToFront(id, 0)`, which needs the permission `REORDER_TASKS`. With no task id, it starts the component with `Apps.start` of phase 1.
- When the task no longer exists, `moveTaskToFront` does nothing, and the home screen stays.
- A `HOME` intent clears the return target.

Rejected: `Apps.start` alone. For an app that a Frontend started with a component and no launcher category, it creates a second instance of the activity (measured). `am task move-to-front` does not exist on this firmware (measured).

### Settings

The settings page gains the section "Overlay" between sound and haptics and Hidden Apps. It holds three rows:

- The switch "Performance bar", for `readingsOverApps`. The store field keeps the name `readingsOverApps`. Only the texts say "performance bar".
- The switch "Home protection", for `homeProtection`.
- The row "Overlay service". It shows "On" when `ProcessWide.overlayConnected` is true. Otherwise it shows "Off" with the action "Turn on" in the legend of the row.
- The switch "Home protection" changes only the store. With the service off, the vendor key keeps its value until the next take.

### Setup step

`OverlaySetup` in `setup` runs on the client `root`.

At each start of the Hub, after the home role step and `HomeHandover.atStart`: when `overlaySetupDone` is false, the steps "Enable" and "Grant" below run.

Enable:

1. `settings get secure enabled_accessibility_services`.
2. When the list does not hold `sh.cappyt.atrio/.OverlayService`: `settings put secure enabled_accessibility_services '<list>:sh.cappyt.atrio/.OverlayService'`. The name stands alone when the list is `null` or empty.
3. `settings put secure accessibility_enabled 1`.

Grant:

1. `pm grant sh.cappyt.atrio android.permission.RECORD_AUDIO`.
2. `pm grant sh.cappyt.atrio android.permission.POST_NOTIFICATIONS`.
3. `appops set sh.cappyt.atrio PROJECT_MEDIA allow`.

Each command that returns with exit code 0 counts. When all count, `overlaySetupDone` becomes true. A failure leaves it false, and the next start tries again.

The action "Turn on" of the settings:

- When the list holds the entry but the service is not connected, it writes the list without the entry, then with it. The system then binds the service again (measured).
- Otherwise it runs the step "Enable".
- When a command fails, it opens `Settings.ACTION_ACCESSIBILITY_SETTINGS`.

Each step keeps every other service of the list. The list text goes into the command in single quotes, and a service name holds no quote.

The list can name the service in the short form `sh.cappyt.atrio/.OverlayService` or in the full form `sh.cappyt.atrio/sh.cappyt.atrio.OverlayService`: the accessibility settings of the system write the full form. Each step and `HomeHandover.atStart` treat both forms as the service. "Turn on" removes every form of the entry, then adds the short form once. It runs in a scope of the process, so leaving the page does not stop it between the two writes.

### Strings

The Overlay reuses `panel_legend_page` ("All settings") and `panel_legend_close` ("Close") of phase 2.

| Key | English | Italian |
|---|---|---|
| `overlay_resume` | Resume | Riprendi |
| `overlay_screenshot` | Screenshot | Screenshot |
| `overlay_record` | Record | Registra |
| `overlay_record_stop` | Stop recording | Ferma registrazione |
| `overlay_close_app` | Close app | Chiudi app |
| `overlay_legend_device` | Device | Device |
| `overlay_legend_session` | Session | Sessione |
| `overlay_home_again` | Press Home again to go home | Premi di nuovo Home per tornare alla home |
| `overlay_not_closed` | %1$s did not close | %1$s non si è chiusa |
| `overlay_screenshot_failed` | Screenshot failed | Screenshot non riuscito |
| `overlay_record_failed` | Recording did not start | Registrazione non avviata |
| `overlay_record_no_sound` | Recording with no sound | Registrazione senza audio |
| `overlay_record_low_space` | Recording stopped: less than 500 MB free | Registrazione ferma: meno di 500 MB liberi |
| `record_channel` | Recording | Registrazione |
| `record_notification` | Recording | Registrazione in corso |
| `record_stop` | Stop | Ferma |
| `settings_overlay` | Overlay | Overlay |
| `settings_readings_over_apps` | Performance bar | Barra performance |
| `settings_home_protection` | Home protection | Protezione Home |
| `settings_overlay_service` | Overlay service | Servizio Overlay |
| `settings_overlay_on` | On | Attivo |
| `settings_overlay_off` | Off | Spento |
| `settings_overlay_turn_on` | Turn on | Attiva |
| `overlay_service_description` | Opens the Overlay with a long press of Home and shows the performance bar. | Apre l'Overlay con una pressione lunga di Home e mostra la barra performance sopra le app. |

### Checks

The rules of the checks of phases 1 and 2 hold. Rules for this change:

- A device check never sends a key or a touch to an app of the owner. The app of a check is the stand-in game.
- Before each key, the script reads the focused window (`dumpsys window | grep -m1 mCurrentFocus`). It sends the key only when the focus is `HomeActivity`, the stand-in game, or a window of Atrio. Otherwise it stops. The Overlay window shows as `Window{<hash> u0 <title>}`, with the title that the service gives it.
- A check sends Home to the key filter with `sendevent /dev/input/event7 1 102 1`, `sendevent /dev/input/event7 0 0 0`, then the same with the value 0. A long press holds the down for 1 s. `input keyevent 3` skips the key filter: a check uses it only to go home past the service.
- A gamepad key reaches the Overlay window with `sendevent` into the same node. `input keyevent` also reaches the focused window.
- A check restarts the process of Atrio with the four steps of the section "Measurements before the wiring".
- The vendor protection acts only on the physical button: a check of it goes to the owner session.
- A check that changes the vendor key, `enabled_accessibility_services`, `accessibility_enabled`, a permission or an app operation of Atrio reads its start value and sets it again at the end.
- A check removes each screenshot and each recording that it made, by its name.
- A check of the sound of a recording plays the 1 kHz tone of the stand-in game. It decodes the audio track of the file, and finds the tone as the strongest band.
- The owner checks in the owner session what needs a real game or the real button: the feel of the long press, the pause of a game, the look of the bar, the sound of a recording.
- The frame check of phase 2 runs again with the Overlay open over the stand-in game: 20 moves in the Device Panel, at most 5% on the line "Janky frames" of Atrio.

## Risks / Trade-offs

- [The process of Atrio dies, and the system does not bind the service again] -> The system binds again after 1 s, 4 s and 16 s, then stops (measured). Home then goes to the system: the short press shows the Hub, and that start binds the service again (measured). The settings show the state, and "Turn on" writes the list again.
- [The service is slow on a key] -> Every key waits for the filter, up to a limit of the system. `onKeyEvent` does no work but the Home rule. A passed key reaches the app after a median of 2 ms (measured).
- [Another key filter, such as Punktfunk or DroidDeck, consumes Home first] -> Neither consumes Home (measured). A new filter that does would block the Overlay. The listener at the Controller Driver is the way around it.
- [A game does not pause under the Overlay] -> The Overlay window takes only the focus: the stand-in game stayed resumed and kept drawing (measured). A game that pauses on a focus loss pauses. Another game keeps running under the veil. The owner session checks a real game.
- [The bar window costs power] -> One Root Helper call each second and four reads in the app, only while the bar window shows. Task 5.5 measures the CPU time of Atrio with the bar window on and off.
- [The firmware does not stop an app with an accessibility service] -> The message names the app. The owner closes it from the recent apps.
- [The service sees the key events of each app] -> It acts only on the Home button and keeps no key. Atrio sends nothing off the device.
- [The service gets the window events of each app] -> It keeps only the package of the app in front.
- [An app forbids the capture of its sound] -> The recording of that app has no sound, and Android gives no sign of it. The owner hears it in the file.
- [The setup step writes system settings] -> It writes until all its commands succeed once, then never again. `HomeHandover.atStart` only reads the list at each start. It keeps every other accessibility service. The owner can turn the service off in the system settings, and the service then gives the Home protection back to the vendor key.
- [The process dies, and the owner turns the service off before it starts again] -> No `onUnbind` runs. The next start of the Hub gives the Home protection back to the vendor key.
- [The microphone permission looks like a microphone use] -> The recording uses only the capture of the apps. The spec of `privacy` states it.
- [A recording fills the storage] -> It stops under 500 MB free.
- [The return from the Device Page starts a new copy of the app] -> `moveTaskToFront` with the task id does not (measured). Only an app whose task id the Hub could not read gets `Apps.start`.
- [The return records an open of the app] -> Only the `Apps.start` route records a start. The app is already the last app opened, so the order of the Library does not change.

## Migration Plan

- This change keeps `versionCode` 1. Install the release build over the installed one with `adb install -r`. The store and the home role stay.
- The new store fields have their defaults, so the store of phase 2 loads. The setup step runs at the first start of this version.
- Rollback: install the release build of phase 2 with `adb install -r`. Then, through the Root Helper or `adb shell`:
  - Write the list of `enabled_accessibility_services` without `sh.cappyt.atrio/.OverlayService`.
  - When `homeProtection` was true, run `settings put system prevent_press_home_accidentally 1`.

## Open Questions

- None. The owner session of task 5.6 checks a real game.
