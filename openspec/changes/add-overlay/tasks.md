# Tasks

`design.md` holds every decision and value that a task needs. A task makes no decision of its own: when something is not decided, the agent stops and asks.

- Kind: task 3.3 goes to the UI agent. Each other `UI` task and each `logic` task goes to a general agent. A `design` task belongs to the main session.
- Needs: the tasks that must be done first. At most four tasks run at the same time. Two tasks that write the same path never run at the same time.
- Writes: the only paths that the task may create or change. A needed change in another path is a question for the main session.
- Check: what shows that the task is done. Each condition must hold.
- Device: groups 1, 4 and 5 need the device. Groups 2 and 3 run without it, except the device conditions of 3.2, 3.3 and 3.4, which wait for the device.
- The build of the owner and the end state of a device script are in `CLAUDE.md`, section "Device".

Path prefixes:

- `M/` is `app/src/main/kotlin/sh/cappyt/atrio/`
- `T/` is `app/src/test/kotlin/sh/cappyt/atrio/`
- `A/` is `app/src/androidTest/kotlin/sh/cappyt/atrio/`
- `D/` is `app/src/debug/kotlin/sh/cappyt/atrio/`
- `R/` is `app/src/main/res/`

Commands:

- JVM tests: `./gw :app:testDebugUnitTest`.
- Builds: `./gw :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease`. The APKs are `app/build/outputs/apk/debug/app-debug.apk`, `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` and `app/build/outputs/apk/release/app-release.apk`.
- Device check: put the adb commands of the check in one script in `.scratch/checks/<task>/`, and run it as `tools/with-device bash <script>`. `CLAUDE.md` and the design section "Checks" hold the rules.
- One instrumented class: install the debug APK and the test APK with `adb install -r`. Run `adb shell am instrument -w -e class <class> sh.cappyt.atrio.test/androidx.test.runner.AndroidJUnitRunner`. At the end, run `adb uninstall sh.cappyt.atrio.test`. No task runs `connectedDebugAndroidTest`: it removes the store of the owner.
- The stand-in game: install the test APK, then `am start -n sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame`. Its log tag is `AtrioStandIn`.
- An instrumented test that changes the device runs only with the argument `-e deviceWrite 1`. Without the argument, the test skips itself with `assumeTrue`.
- Key codes for `input keyevent`: up 19, down 20, left 21, right 22, A 96, B 97, X 99, Y 100, L1 102, R1 103. They reach the focused window, the Overlay window too.
- Home for the key filter: `sendevent /dev/input/event7 1 102 1`, `sendevent /dev/input/event7 0 0 0`, then the same two with the value 0. A long press waits 1 s between down and up. `input keyevent 3` skips the key filter (design section "Checks").

## 1. Device measurements

- [x] 1.1 `logic` Needs: none. Writes: `D/probe/**`, `app/src/debug/AndroidManifest.xml`, `app/src/debug/res/**`, `A/standin/**`, `app/src/androidTest/AndroidManifest.xml`, `docs/device/input.md`, `docs/device/framework.md`.
  - Build the stand-in game in the test APK, with plain Views: the test APK has no Compose. It is exported, with a `MAIN` and `LAUNCHER` filter. It draws a moving square each frame. It logs each key event, each gamepad motion event and each focus change with the tag `AtrioStandIn`. While it gets the string extra `tone` with the value `on`, it plays a 1 kHz tone with the usage `USAGE_GAME`.
  - Build a probe accessibility service in the debug build. It logs each Home event: action, source, device id, event time, time of arrival, repeat count. It consumes Home down and up only while `Settings.Global` `atrio_probe_consume` is 1. It logs the time between arrival and answer for each other key.
  - Build a probe of the Controller Driver listener for the id `HOME`. Use `Binder.transact` on the binder of `com.ro.mapping.service.ApiService`: the build has no AIDL. Record the interface descriptor and the transaction codes in `docs/device/input.md`.
  - With the stand-in game in front, and with the vendor key at 1 and at 0, measure: whether Home reaches the probe service; the order of the probe service, the Controller Driver listener and Punktfunk; whether a consumed down and up stop the home screen; the source of the gamepad keys; the delay of a passed key; whether `input keyevent 3`, `input keyevent --longpress 3` and a `sendevent` into the input node of the Home button reach the probe as the button does.
  - Record each result in the sections "Home key path" of `docs/device/input.md` and "Accessibility key filter" of `docs/device/framework.md`, with the date. Remove each measured item from its list "To measure on the device".
  - Check:
    - Each item of those two lists has a result, or a line that names what blocks the measurement.
    - The sections name the route of the Home button, the delay of the key filter, and the way a script sends Home: the three first points of the design section "Measurements before the wiring".
    - The script ends with the start value of the vendor key, the start list of `enabled_accessibility_services`, no `atrio_probe_consume` key, the stand-in game stopped, and the build of the owner installed.
- [x] 1.2 `logic` Needs: 1.1. Writes: `D/probe/**`, `app/src/debug/AndroidManifest.xml`, `app/src/debug/res/**`, `docs/device/framework.md`.
  - With the probe service, draw a focusable window of type `TYPE_ACCESSIBILITY_OVERLAY` over the stand-in game. Then do the same with a translucent activity of the debug build in a task of its own.
  - For each, measure: the window draws over the game; the gamepad keys and motion events reach the window and not the game; the game gets a focus loss or a pause; the system bars stay hidden; the windows of Game Assistant draw over the window or under it.
  - Measure whether the probe service can start an activity while the stand-in game is in front.
  - Measure the return of the design section "Device Page from the Overlay and back". Start the stand-in game once from the Hub and once as a Frontend starts a game: `am start -n <component> -f 0x10000000`. Does `LauncherApps.startMainActivity` bring the task back, or start a new copy? Compare `pidof` and the task id before and after.
  - Record each result in the section "Windows over a running app" of `docs/device/framework.md`, with the date.
  - Check:
    - Each item that the steps name has a result. Each other item of the list "To measure on the device" of that section has a result, the line `not needed:` with the design section that makes it unneeded, or a line that names what blocks the measurement.
    - The section names the route for the Overlay window and the route for the return: two points of the design section "Measurements before the wiring".
    - The script ends with the start list of `enabled_accessibility_services`, the stand-in game stopped, and the build of the owner installed.
- [x] 1.3 `logic` Needs: 1.2. Writes: `D/probe/**`, `A/probe/**`, `app/src/debug/AndroidManifest.xml`, `app/src/debug/res/**`, `docs/device/framework.md`, `docs/device/root-helper.md`, `docs/device/device-facts.md`, `docs/device/game-assistant.md`.
  - Readings: run `head -n 1 /proc/stat` and `service call SurfaceFlinger 1013` from the app process and through the Root Helper. With the stand-in game in front, two counter reads 1 s apart must give a rate between 55 and 62. Record the time of one call. Run three Root Helper calls at once from three clients.
  - Close: run `am force-stop` then `pidof` through the Root Helper on the stand-in game. Then measure how a script restarts the process of Atrio while the probe service is on: `am force-stop`, `am kill`, and `kill` of the pid through the Root Helper. For each, record whether the process ends and whether the home role stays.
  - Screenshot: set `canTakeScreenshot` in the config of the probe service. Remove a probe window, wait for the next frame, and call `takeScreenshot`. Record whether the image holds the probe window. Measure `performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)`: the folder, the name of the file, and the UI of the system over the game.
  - Recording: declare `RECORD_AUDIO`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PROJECTION` in the debug manifest, with a probe foreground service of type `mediaProjection` and a probe activity for the capture intent. Run `pm grant` of `RECORD_AUDIO` and `POST_NOTIFICATIONS` and `appops set sh.cappyt.atrio PROJECT_MEDIA allow` through the Root Helper. Does the capture intent then return with no dialog? Does a playback capture hold the tone of the stand-in game?
  - Service: enable the probe service with `settings put secure enabled_accessibility_services` through the Root Helper. Does the system bind it again after the process of Atrio ends? Does a write of the list without the entry, then with it, bind it again?
  - Record each result with its date. In `docs/device/game-assistant.md`, the frame rate of the bar counts the whole screen, as the design section "Readings of the bar" says: replace the line that asks for the frames of the app in front.
  - Check:
    - Each item that the steps name has a result. Each other item of the lists "To measure on the device" of the sections "Foreground app and force stop for a non-system app" of `docs/device/framework.md` and "Readings" of `docs/device/game-assistant.md` has a result, the line `not needed:` with the design section that makes it unneeded, or a line that names what blocks the measurement.
    - Each of the five last points of the design section "Measurements before the wiring" has a result, and so has the restart of the process.
    - The script ends with each permission and app operation of Atrio as it was at the start, the start list of `enabled_accessibility_services`, no screenshot and no recording that the check made, and the build of the owner installed.
- [x] 1.4 `design` Needs: 1.1, 1.2, 1.3. Writes: `openspec/changes/add-overlay/**`, `CLAUDE.md`.
  - Write the routes that 1.1 to 1.3 picked into the design section "Measurements before the wiring" and into the sections that use them.
  - Write into `CLAUDE.md` how a script restarts the Hub while the service is on.
  - When the recording dialog stays, write a delta of the spec `session-actions` and tell the owner.
  - Check:
    - The design has one route for each point, and no open point for groups 4 and 5.
    - `openspec validate add-overlay --strict` passes.

## 2. Logic

- [x] 2.1 `logic` Needs: none. Writes: `M/device/DeviceReadings.kt`, `M/device/BarParsers.kt`, `M/root/LimitScript.kt`, `T/device/**`, `docs/adr/0001-unrestricted-root-helper.md`.
  - Add `setBarReadings(on)` to `DeviceReadings`, as the design section "Readings of the bar" says: the interval of 1 s while it is on, the three new fields of `DeviceState`, the root call as a function value, the reads of the app as function values with the functions of phases 1 and 2 as defaults, and the texts.
  - Add the folder `Readings` of the client `readRoot` to `RootFolders` in `M/root/LimitScript.kt`. In ADR 0001, the Hub has three clients: the third one runs the readings of the bar.
  - Check:
    - JVM tests pass for the frame rate from two replies of `service call SurfaceFlinger 1013`, a counter that goes back, a reply that is not a parcel, and the first read.
    - JVM tests pass for the CPU load from two lines of `/proc/stat`, a line with no change of the total, and a line that does not start with `cpu `.
    - JVM tests pass for the split of one reply into its two lines, and for a failed root call: both readings are null and the other readings stay.
    - JVM tests pass for the text of each reading in English and Italian, and for the memory in use from a total and an available value.
    - A JVM test with a test clock passes: no root call happens while bar readings are off, and one call happens each second while they are on.
    - A JVM test passes: with only the bar readings on, the power is read each second and the fan speed is never read.
- [x] 2.2 `logic` Needs: none. Writes: `M/overlay/HomePress.kt`, `T/overlay/HomePressTest.kt`.
  - Write `HomePress` as the design section "Home key" says, with the long press time and the time as parameters.
  - Check:
    - A JVM test passes for each row of the table of the design section "Home key".
    - JVM tests pass for a repeat down, an up with no down, a down 600 ms old, a second short press at 1.9 s and at 2.1 s after the warning, and a long hold while the Overlay is open.
- [x] 2.3 `logic` Needs: none. Writes: `M/overlay/FrontApp.kt`, `M/overlay/OverlayModel.kt`, `M/overlay/SessionCommands.kt`, `T/overlay/FrontAppTest.kt`, `T/overlay/OverlayModelTest.kt`, `T/overlay/SessionCommandsTest.kt`.
  - Write `FrontApp` of the design section "App in front", with the activity check as a function value.
  - Write `OverlayModel` of the section "Overlay layout and focus", with the rows of the section "Session actions". It takes the handler of the Device Panel as a function value, and `recordedMillis: Long?` of the design section "Packages".
  - Write `SessionCommands` with the close command, its package check and the reading of its output.
  - Check:
    - JVM tests pass for `FrontApp`: an activity of an app, a dialog class, the `HomeActivity` of Atrio, `sh.cappyt.atrio.capture.CaptureActivity`, a window class of the service, and the state before the first event.
    - JVM tests pass for each cell of the action table of `OverlayModel`, for the focus at the open, for the ends of the session rows, and for the `focusKey` after `Library`.
    - JVM tests pass for the record row label with no recording and during a recording, and for the time of the recording at 2 minutes and at 1 hour plus 5 seconds.
    - JVM tests pass for the close command of a valid package, the refused packages `a`, `a;b.c`, `a b.c` and `'a.b'`, an empty output and a pid in the output.
- [x] 2.4 `logic` Needs: none. Writes: `M/capture/**`, `T/capture/**`, `R/values/strings_capture.xml`, `R/values-it/strings_capture.xml`.
  - Write the recording of the design section "Recording in `capture`": `RecordState`, `Recorder` with its events, `CaptureActivity`, `RecordService` with its notification, the encoders, the pause and the shift of the timestamps, the muxer, the `MediaStore` item and the clean-up of pending items.
  - Keep the encoder settings, the file name, the stop rules, the pause and the state changes in plain classes with no Android type, so a JVM test reaches them.
  - Add the strings of the design section "Strings" whose key starts with `record_`, and `overlay_record_failed`, `overlay_record_no_sound`, `overlay_record_low_space`.
  - The manifest entries belong to task 4.2.
  - Check:
    - JVM tests pass for each state change: start, a refused capture, a failed projection, stop, screen off, a free space of 499 MB, the end of the projection by the system, a stop during `Starting`, a pause and a resume.
    - A JVM test passes for the timestamps: 10 s recorded, 5 s paused, 10 s recorded give a last timestamp near 20 s.
    - JVM tests pass for the file name at a fixed time, the encoder settings, and the delete of a file with no video frame.
    - `./gw :app:assembleDebug :app:assembleRelease` passes.
- [x] 2.5 `logic` Needs: none. Writes: `M/setup/OverlaySetup.kt`, `T/setup/**`, `M/device/HomeHandover.kt`, `T/device/HomeHandoverTest.kt`, `M/store/**`, `T/store/**`, `M/device/VendorValues.kt`.
  - Write `OverlaySetup` of the design section "Setup step", with the root call and the connected state as function values.
  - Write `HomeHandover` of the section "Home protection": the take, the give back and `atStart`, with the root call and the reads and writes of the store as function values.
  - Add `VendorKeys.HomeProtection`.
  - Add the store fields, `HubStore.state` and `HubStore.update` of the section "Store of the process".
  - Check:
    - JVM tests pass for the new list from `null`, from an empty text, from one service, from two services, and from a list that already holds the service of Atrio, which sends no `settings put`.
    - JVM tests pass for the order of the commands, for a failure at each step, which leaves `overlaySetupDone` false, and for the action "Turn on" with the entry listed and not connected.
    - JVM tests pass for `HomeHandover`: the take with vendor key 1, with vendor key 0 and `homeProtection` null, and with vendor key 0 and `homeProtection` false; the give back with `homeProtection` true and false; `atStart` with the entry listed and not listed.
    - JVM tests pass for the store with a fake of `SharedPreferences` in `T/store`: a store of phase 2 loads with the defaults of the new fields, each field survives `update` and a new read, and two `update` calls from two threads keep both changes.

## 3. Design and surfaces

- [x] 3.1 `UI` Needs: none. Writes: `docs/design/mock.html`, `docs/design/screens/**`, `docs/design/README.md`.
  - Draw three variants of the compact bar of the design section "Readings of the bar" in a new section of `docs/design/mock.html`, over the game background of the Overlay screen. Each variant has a copy with the record mark.
  - Render each variant at 1920 x 1080 to `docs/design/screens/6-performance-bar-<n>.png` with `google-chrome --headless`.
  - The owner picks one in the main session, and the main session writes the choice in the README section "Overlay".
  - Then replace the bar row of the README section "Overlay" with a table "Performance bar": sizes, place, and the colour token of the record mark. Add the shapes of `Memory`, `Camera` and the record mark to the glyph table.
  - Check:
    - Each variant is at most 28 dp high and shows the six readings in the order of the design.
    - The README holds the sizes and the place of the picked variant, the record mark colour, and the three glyphs.
- [x] 3.2 `UI` Needs: 3.1. Writes: `M/design/ReadingsBar.kt`, `M/design/Glyphs.kt`, `M/design/Tokens.kt`, `T/design/**`, `D/design/**`.
  - Build the bar of `docs/design/README.md` as a component of `design`, with the glyphs `Memory` and `Camera`, the record mark and its colour token. The component takes the texts of the readings, and hides a null reading with no gap.
  - Show it in the gallery with six readings, with two readings hidden, and with the record mark.
  - Check:
    - `./gw :app:testDebugUnitTest :app:assembleDebug` passes.
    - A JVM test passes for the list of shown readings with a null reading at the start, in the middle and at the end.
    - On the device, a screenshot of the gallery shows the bar in its three states. Its sizes equal the README table within 2 px.
- [x] 3.3 `UI` Needs: 2.3, 3.2, 3.4. Writes: `M/overlay/OverlayScreen.kt`, `M/overlay/SessionPanel.kt`, `T/overlay/OverlayScreenTest.kt`, `D/overlay/**`, `app/src/debug/AndroidManifest.xml`, `R/values/strings_overlay.xml`, `R/values-it/strings_overlay.xml`.
  - Build the composables of the design section "Overlay layout and focus": the veil, the bar, the session panel as a `ListPanel` with its legend, and the Device Panel at the right with its two parameters, with the motion of the design.
  - The composable takes the `OverlayModel`, the `DeviceState`, `recordedMillis: Long?` and the Device Panel as a composable value.
  - Add the strings of the design section "Strings" whose key starts with `overlay_`, except those of task 2.4 and `overlay_service_description`.
  - Show the Overlay over the game background in a debug activity `D/overlay/OverlayGalleryActivity.kt`, with a fake `PanelHost`, and declare it in the debug manifest.
  - Check:
    - `./gw :app:testDebugUnitTest :app:assembleDebug` passes, and the import test passes.
    - A JVM test passes for the legend entries of each panel in focus.
    - On the device, a screenshot of the gallery matches `docs/design/screens/5-overlay.png` for the veil, the session panel and the Device Panel within 2 px of the README sizes. The bar matches task 3.2.
- [x] 3.4 `UI` Needs: none. Writes: `M/panel/DevicePanel.kt`, `T/panel/**`.
  - Add the two parameters of the design section "Overlay layout and focus" to `DevicePanel`: `inFocus` and `focusKey`, with their defaults.
  - Check:
    - `./gw :app:testDebugUnitTest :app:assembleDebug` passes, with no change to the tests of phase 2.
    - A JVM test passes for the focus after a new `focusKey`.
    - On the device, a screenshot of the Device Panel on the home screen equals a screenshot of the build of the owner within 2 px.

## 4. Wiring

- [x] 4.1 `logic` Needs: 1.4, 2.1, 2.2, 2.3, 2.5, 3.3, 3.4. Writes: `M/*.kt`, `T/*.kt`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/overlay_service.xml`, `R/values/strings_service.xml`, `R/values-it/strings_service.xml`.
  - Wire the Overlay with the routes of the design section "Measurements before the wiring": `OverlayService` with its config and its manifest entry, the Home route with `HomePress`, `FrontApp` fed by the events, the three windows of the design section "Windows", the screen off and user present rules, and the take, the watch and the give back of `HomeHandover`.
  - Wire `OverlayHost` of the section "Overlay host", the routing of `OverlayModel`, and the readings while the Overlay is open.
  - Add `ProcessWide.store`, `ProcessWide.readRoot` and `ProcessWide.overlayConnected`. `Hub` uses `ProcessWide.store`.
  - Move the key and motion mapping of `HomeActivity` into one adapter that the service uses too.
  - Give `MessageTimer.say` a duration, for the 2 s warning.
  - Add the three keys of the design section "Store of the process" to `atrio.set` in `M/SettingOption.kt`.
  - Add `overlay` and `capture` to the import test with the imports of the design section "Packages". Add the string `overlay_service_description`.
  - Check:
    - The import test passes. A new case shows that a file in `overlay` that imports `capture` fails.
    - JVM tests pass for the wiring of the effects of `HomePress` to the service actions, with a fake of the window manager.
    - JVM tests pass for each new key of `atrio.set`, `home_protection=null` included, and for a value that does not fit.
    - On the device, with the stand-in game in front and the service on, a long press of Home opens the Overlay. The script then sends down, R1, down and right. The stand-in log shows a focus loss and no key and no motion event between the open and the close.
    - On the device, that right changes `settings get system fan_mode`. The script sets the start value again.
    - On the device, the feedback log of the debug build prints one move for down, R1 and down.
    - On the device, B closes the Overlay, and the stand-in game logs the next key.
    - On the device, a short press of Home with `homeProtection` false shows the home screen. With it true, the warning shows first. The script sets the field back with `atrio.set`.
    - On the device, a long press of Home on the home screen does not open the Overlay.
    - Each Home of these checks goes through `sendevent`, as the header says.
    - On the device, with the service on, `settings put system prevent_press_home_accidentally 1` turns `homeProtection` on and the vendor key back to 0 within 2 s. With the service turned off through the list, the vendor key is 1. The script sets the start values again.
- [x] 4.2 `logic` Needs: 4.1, 2.4. Writes: `M/*.kt`, `T/*.kt`, `app/src/main/AndroidManifest.xml`.
  - Wire the session actions of the design section "Session actions" in `OverlayService`, and the recording: the manifest entries of `CaptureActivity` and `RecordService`, the permissions of the recording, the notification, the pause while the Overlay is open, the record mark of the bar, and the events as messages.
  - Check:
    - On the device, the screenshot row over the stand-in game makes one new file in `Pictures/Screenshots`, and the image has no part of the Overlay, the bar or a message. The script removes the file.
    - On the device, the record row starts a recording with no system dialog. After 10 s, the script opens the Overlay for 5 s, resumes, and after 10 s more stops the recording from the Overlay. The file in `Movies/Atrio` is 20 s long within 1 s, and holds the tone of the stand-in game. The script removes the file.
    - On the device, the screen off during a recording stops it, and its file is saved. The script removes the file.
    - On the device, the close row stops the stand-in game: `pidof sh.cappyt.atrio.test` prints nothing, and the home screen is in front.
- [x] 4.3 `UI` Needs: 4.2, 2.5. Writes: `M/*.kt`, `T/*.kt`, `M/overlay/**` except the files of tasks 2.2, 2.3 and 3.3, `T/overlay/**`, `app/src/main/AndroidManifest.xml`, `M/settings/**`, `T/settings/**`, `M/devicepage/DevicePage.kt`, `R/values/strings_settings.xml`, `R/values-it/strings_settings.xml`.
  - Wire the Hub side: the Device Page from the Overlay with its return target and the task id of the design section "Device Page from the Overlay and back", the permission `REORDER_TASKS`, the bar window from the store, the Overlay section of the settings with its strings, `HomeHandover.atStart` and the setup step after the home role step.
  - Check:
    - JVM tests pass for the return target: `Back` with a task id, `Back` with only a component, `Back` with no target, and a `HOME` intent that clears it.
    - JVM tests pass for the task id from the `topResumedActivity` line: the line of the package, a line of another package, a broken pipe after the line, an empty output.
    - On the device, X in the Device Panel of the Overlay shows the Device Page. B brings the stand-in game back to the front, and `pidof` does not change.
    - On the device, the same holds for the stand-in game started with `am start -n <component> -f 0x10000000`, and `dumpsys activity activities` shows one instance of the stand-in game.
    - On the device, with "Performance bar" on, the bar shows over the stand-in game, a tap on the bar reaches the game, and the bar is gone on the home screen. After screen off and unlock, the bar shows again.
    - On the device, the setup step on a store with `overlaySetupDone` false adds the service and keeps each service of the start list.
    - On the device, the Overlay section shows the state of the service, and its action turns the service on.
    - The script ends with the start values of the list, `accessibility_enabled`, the vendor key, the permissions and the app operation of Atrio, and with `overlaySetupDone`, `homeProtection` and `readingsOverApps` at their defaults.

## 5. Integration

- [x] 5.1 `logic` Needs: 4.1, 4.2, 4.3. Writes: `README.md`, `docs/device/input.md`.
  - Describe in `README.md` the Overlay, the bar window, the setup step, the Home protection, the rollback and the stand-in game. Add the buttons of the Overlay to the action column of `docs/device/input.md`.
  - Check:
    - The README names each new store field, the entry of the service, and the two rollback commands of the design section "Migration Plan".
- [x] 5.2 `logic` Needs: 4.1, 4.2, 4.3. Writes: `openspec/changes/add-overlay/review/**`.
  - Independent code review of the change against its specs and design.
  - Check:
    - The review report lists each finding with its file, its severity and a failure scenario.
- [x] 5.3 `logic` Needs: 5.2. Writes: the paths that the main session lists for each accepted finding.
  - Fix the findings of 5.2 that the main session accepts.
  - Check:
    - Each accepted finding has a test or a device check that fails before the fix and passes after it.
    - The JVM tests and the three builds pass.
- [x] 5.4 `logic` Needs: 5.1, 5.3. Writes: `openspec/changes/add-overlay/verification.md`.
  - Run each scenario of the specs of this change on the device with the release build, with the rules of the design section "Checks".
  - Check:
    - `verification.md` lists each scenario with its result and its evidence, or "owner session" for a scenario that needs a real game or the real button.
    - The script ends in the state of `CLAUDE.md` and of the design section "Checks".
- [x] 5.5 `logic` Needs: 5.4. Writes: `openspec/changes/add-overlay/verification.md`.
  - Run the frame check of the design section "Checks". Measure the CPU time of the process of Atrio over 60 s with the bar window on and off, over the stand-in game.
  - Check:
    - At most 5% janky frames, and the numbers of the load are in `verification.md`.
- [x] 5.6 `logic` Needs: 5.5. Writes: `openspec/changes/add-overlay/verification.md`.
  - Owner session: the owner opens the Overlay over a real game, changes the fan mode, resumes, takes a screenshot, records 30 s with sound, closes the game, and looks at the bar window.
  - Check:
    - `verification.md` holds what the owner saw for each step.
- [x] 5.7 `UI` Needs: 5.6. Writes: `M/*.kt`, `T/*.kt`, `M/overlay/OverlayModel.kt`, `T/overlay/OverlayModelTest.kt`, `M/panel/**`, `T/panel/**`, `M/design/Glyphs.kt`, `D/design/**`, `R/values/strings_*.xml`, `R/values-it/strings_*.xml`, `docs/design/README.md`.
  - The owner session asked for three changes, now in the design: `Options` opens the Device Page from both panels of the Overlay (section "Overlay layout and focus"); the tile of the performance bar (section "Tile of the performance bar"); the name "Barra performance" / "Performance bar" in each text of the app.
  - Check:
    - JVM tests pass for `Options` with the session panel in focus, and for the tile: off to on, on to off, and the state from the store.
    - `./gw :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` passes.
    - On the device, X on the resume row of the Overlay over the stand-in game opens the Device Page, and B brings the game back.
    - On the device, the tile in the Device Panel of the Overlay switches the bar window on and off, and the settings switch follows.
    - No text of the app says "Letture" or "Readings" for the bar.
    - The glyph `Bars` is in the glyph table of `docs/design/README.md`.

## Workflow follow-up

- Archive the change with `openspec archive add-overlay` after the owner session, then make the release build the accepted build of phase 3.
