# Verification: add-device-panel

Last run: 2026-12-18 on the Retroid Pocket 6. Release candidate `.scratch/keep/atrio-phase2-candidate.apk` (sha256 starts `ae5c6cdd`) and debug build `.scratch/keep/atrio-phase2-debug.apk` (`b6a320be`), both built from `main` at commit c139eae. The JVM suite passed on that commit with 740 tests.

One line for each scenario of the eight spec deltas, 54 in all. The kind of evidence follows the design section "Checks". The home-screen delta removes a requirement and has no scenario. Its effect shows in the rows "Open from the home screen" and "Device button on the Library": Y opens the Device Panel and no vendor screen.

## Runs

Each device check ran from a script under `.scratch/checks/5.4/` through `tools/with-device`. Each script has a trap that sets every start value again, removes the test tiles and markers, installs the accepted release build, starts the Hub, checks the HOME intent and puts the screen to sleep. The log of a script has the same name with the extension `.log`. Screenshots and `uiautomator` dumps have the script name as prefix.

- **s1a**: release candidate, keys only. Open, close, Home key, legend, way to the Device Page, back on the home screen.
- **s1b**: release candidate, panel writes with keys. Fan row, end of the values, performance mode with the restore order, brightness, volume, tiles, writers outside the Hub.
- **s1c**: release candidate. Fan that follows the performance mode, and the touch paths of the panel.
- **s1e**: release candidate. Volume up key with the panel open.
- **s2a**: release candidate, Device Page. Performance, fan, lights and screen sections.
- **s2b**: release candidate, Device Page. Cold start with no write, readings, battery section with the charge separation.
- **s2c**: release candidate. Content observers of the Hub with the panel open and with another app in front.
- **s3a** and **s3b**: release candidate, Command Tiles. Add, run, long command, failure, 30 s limit, fan mode during a run, remove.
- **s4**: debug build. Library page with `atrio.page`, `atrio.set` and `run-as`.
- **x1 to x5, s1d**: exploration and probe scripts. They write nothing that a row uses, except the screenshot of the volume probe.
- **s5**: debug build and test APK. Five instrumented classes, each with `-e deviceWrite 1`. The test package is removed at the end.

Start values: `.scratch/checks/5.4/start/` holds `settings list` for system, secure and global, the two properties, the music volume and the store files. The end state is in `.scratch/checks/5.4/end/`. The settings that a check changed, and their start values: `performance_mode` 1, `persist.vendor.debug.mode` 1, `fan_mode` 4, `screen_brightness` 148, `joystick_led_light_picker_color` `#ffe051bc,#ffe051bc`, `led_light_brightness_percent` 0.5, music volume 9, and `fan_speed`, `fan_thermal_management_area` and `is_charging_separation`, which were not set. The Pinned Apps are ES-DE then Punktfunk and no app is hidden.

Rules of the evidence:

- A key press that changes a setting is read back with `settings get system <key>`, `getprop`, the node, or `dumpsys`. The screen is read from `uiautomator` text and from screenshots.
- The fan mode that the Hub writes is the vendor setting that the vendor Quick Settings tile also writes. A write by another writer is made with `settings put system` over adb.
- The colour of the stick LEDs, the sound of the fan and the physical volume keys are for the owner session (task 5.6). The checks here read the settings and the nodes.
- The controller style was not changed.

## Scenarios


### app-library

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Pin and hide | Pin | Device and JVM test | Debug build: X on a Library app, then the pin row. `LibraryStateTest.pinnedAppIsTheLastPinnedApp` and `eachRowClosesThePanelAndGivesItsEffect` | pass: s4. X on ARMSX2 opened the options panel with the rows for pin, hide and app info. The pin row made the store `pinned` read ES-DE, Punktfunk, ARMSX2 (`run-as` on `hub.xml`). The line went from "19 app, 0 nascoste" to "18 app, 0 nascoste". The JVM tests passed in the suite of 740. |
| Pin and hide | Hide | Device and JVM test | Debug build: X on a Library app, down, then the hide row. `LibraryStateTest.hideRowMovesTheFocusToTheNextAppAndCountsIt` | pass: s4. The hide row on Azahar made `hidden` hold Azahar in `hub.xml`. The line went to "17 app, 1 nascosta". The app left the grid. |
| Pin and hide | Close the options | Device and JVM test | Debug build: X, then B, and the store before and after. `LibraryStateTest.backClosesThePanelWithNoChange` | pass: s4. After X and B the options panel was gone, the focus ring was on the same plate (ARMSX2), and `pinned` and `hidden` in `hub.xml` equalled the values before. The same held after a long press on a plate and B. |

### command-tiles

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| A tile has a name, a glyph and a command | Add a tile | Device | Release candidate: add a tile with `input text`, open the Device Panel, `am force-stop`, start again | pass for the restart that the check can make: s3a. The tile "Mark" was typed in the editor (name and command). It showed in the commands list and as the fourth tile of the Device Panel. After `am force-stop` and a new start it showed in the panel again. A reboot did not run: `adb reboot` is forbidden here. The tiles are a SharedPreferences file in the private storage, as `hub.xml`, which the reboot run of phase 1 kept. |
| A tile has a name, a glyph and a command | Empty command | Device and JVM test | Release candidate: name only, then Save. `CommandsModelTest.aSaveWithAMissingPartKeepsTheEditorAndNamesThePart` | pass: s3a. Save with the name "Empty" and no command kept the editor open and showed "Inserisci un comando" (screenshot `s3a-02-empty-command.png`). After B the list had no tile "Empty" and said how to add one. |
| Edit and remove | Remove | Device | Release candidate: Remove, then Remove in the question | pass: s3b. The editor of "Sleep20" has a Remove row. The question "Rimuovere questo comando?" had the rows "Rimuovi" and "Tieni". "Rimuovi" removed the tile: the commands list and the Device Panel no longer had "Sleep20" and still had "Sleep300". |
| Edit and remove | Remove, then cancel | Device | Release candidate: Remove, then B in the question | pass: s3b. B in the question kept the tile: the editor was still open, and after B the list still had "Sleep20". The question started on "Tieni". |
| Run a tile | Run | Device and instrumented test | Release candidate: confirm on a tile that writes a marker. `CommandTilesDeviceTest.aTileThatWritesAMarkerIsDone` | pass: s3a. Confirm on "Mark" (`echo marked > /data/local/tmp/atrio-5-4-run;echo hello-out`) made `test -e` find the marker within 3 s. The list shows "Fatto". The editor shows the output "hello-out". The instrumented test passed (s5). The tile showed a ring while it ran (`s3b-01-running.png`). Markers were removed. |
| Run a tile | Long command | Device and instrumented test | Release candidate: a tile with a command of 2000 characters, typed in the editor, whose last statement writes a marker. `RootShellScriptDeviceTest.aCommandOf2000BytesWritesItsMarker` | pass: s3a. The command was `: `, then 1958 letters `x`, then `;echo m > /data/local/tmp/atrio-5-4-long`: 2000 characters in all. The marker existed after the run and the message was "Long: fatto". The instrumented test passed (s5). |
| Result of a run | Command fails | Device and JVM test | Release candidate: a tile with `exit 3`. `CommandTilesTest.anotherExitCodeIsFailed`, `CommandMessagesTest.eachResultHasItsMessage` | pass: s3a. The message was "Fail: fallito con codice 3" (screenshot `s3a-13-fail.png`). The list shows "Fallito con codice 3" for that tile. |
| Result of a run | Root Helper is not available | JVM test | `CommandTilesTest.notAvailableIsUnstarted` and `busyIsUnstarted`, with `CommandMessagesTest.eachResultHasItsMessage` | pass: a failed helper call cannot be made on the device without breaking the helper. `notAvailableIsUnstarted` gives the stored result `unstarted`, and `eachResultHasItsMessage` gives the message "did not start" for it. |
| Time limit of a run | Command that does not end | Device and instrumented test | Release candidate: a tile with `sleep 300`, then a fan change. `RootShellScriptDeviceTest.aSleepEndsAtTheLimitAndLeavesNoProcess` | pass: s3b. The message "Sleep300: ha impiegato troppo tempo" showed 31 to 33 s after the confirm (the poll steps are about 2 s). `ps -A` showed one `sleep 300` before and none after. Right on the fan row then set `fan_mode` 5 within 2 s, and left set it back to 4. The instrumented test passed (s5). |
| A run does not block the Device Functions | Fan mode during a run | Device | Release candidate: a tile with `sleep 20`, then right on the fan row | pass: s3b. 13 s into the run, right on the fan row made `fan_mode` read 5 after 0.87 s. The run then ended with the message "Sleep20: fatto" after 23 s. `fan_mode` was set to 4 again. |
| Only the owner runs a command | Hub starts | Device and JVM test | Release candidate: markers removed, `am force-stop`, start, wait 6 s. `CommandTilesTest.nothingRunsAtStart` | pass: s3a. With the tiles "Mark" and "Long" in the store, the two markers did not exist 6 s after a cold start. |

### device-functions

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Functions of this phase | Fan mode | Device | Release candidate: right on the fan row. `settings get`, and the vendor Quick Settings tile | pass: s1b. Right on Smart made `fan_mode` read 5 and the row showed "Sport". The shade of the system (`cmd statusbar expand-settings`) showed the vendor tile "Fan" with "Sport" (`s1b-02-qs-sport.png`). `fan_mode` is 4 again. |
| Functions of this phase | Charge limit | Device | Release candidate: the switch on the Battery section, and the tile of the panel. `settings get` and the node that Handheld Settings writes | pass: s2b and s1b. The switch made `percent_80_charge_limit` read 0 and `/sys/class/qcom-battery/limit_capacity_charge` read 0. The battery status went from 3 (discharging) to 2 (charging) with a current of +125 mA. The vendor Handheld Settings screen was not opened: the node that it writes is the evidence. The limit is 1 again. |
| Brightness and volume | Volume key | Device | Release candidate: `input keyevent 24` with the panel open, and `cmd media_session volume` | pass for an injected key: s1e and s1b. The second press of the key moved the music volume from 9 to 10 and the slider showed 67%. The first press after a pause changed nothing (the note in `device-facts.md` says the same). `cmd media_session volume --stream 3 --set 4` made the slider show 27% within 2 s. The physical keys are for the owner session (5.6). Owner session of 2026-12-18: with the physical volume keys and the panel open, the owner saw the slider follow each press. |
| Brightness and volume | Brightness | Device | Release candidate: 13 presses left on the brightness slider, and a drag to the left end. `settings get`, `dumpsys power`, `dumpsys display` | pass: s1b and s1c. Both ways made `screen_brightness` read 1. The slider showed 0%. `dumpsys power` read Awake, `dumpsys display` read `mScreenState=ON` with a backlight of 0.0003, and the wakefulness was Awake 3 s later. A write of 148 from adb made the slider show 60% again within 2 s. |
| The value on the screen is the value of the device | Change from the Quick Settings | Device | Release candidate: `settings put system fan_mode 5` with the panel open | pass: s1b. The fan row showed "Sport" in the dump taken 2 s after the write. The writer was adb, which writes the same key as the vendor tile. The panel is a surface with Device Functions, so its observer on `fan_mode` was active (see "Another app is in front"). |
| A failed change is visible | Root Helper is not available | JVM test | `DeviceFunctionsTest.aFailedHelperCallKeepsTheOldValueAndNamesTheFunction`, `aTimeoutIsAFailure`, `FailedWritesTest.eachDeviceFunctionHasAFailedWriteMessage` | pass: the device cannot show it without a broken helper. The first test gives a failed helper call: the state keeps the old fan mode 4 and the failure list names `fan_mode`. `FailedWritesTest` shows that each function, the performance mode included, has a failure message in English and in Italian. |
| Performance mode with the fan that follows | Fan follows | Device | Release candidate: fan Quiet, then right on the performance row. `settings get`, `getprop` | pass: s1c and s1b. With the fan mode Quiet (1), right on Performance gave `performance_mode` 2 and the property 2. After 3 s the firmware had set `fan_mode` 4 and the fan row showed "Smart". The same happened from fan Off. The values were set again in the order `performance_mode`, the property, `fan_mode`. |
| Only the owner changes a function | Hub starts | Device and JVM test | Release candidate: `settings list` system, secure and global and the property before and after a cold start. `DeviceFunctionsTest.theHubWritesNothingAtStart` | pass: s2b. After `am force-stop`, a start and 6 s, the four listings were identical: 0 changed lines. |
| Live readings | Readings are available | Device | Release candidate: the header of the panel against the nodes, 3 samples | pass: s2b. The header showed "33, 3900 giri, +0,1 W", "34, 3600 giri, 0,0 W" and "34, 3900 giri, +0,1 W". The fan node read 3900 at each sample. The temperature of the CPU zones read 34 to 35. The power from `current_now` and `voltage_now` read 0.0 to 0.1 W. The second fan value differs from the node by one fan step, which changes between two reads. |
| Live readings | Another app is in front | Device and instrumented test | Release candidate: `dumpsys content` observers of the Hub pid. `DeviceReadingsDeviceTest.noReadHappensAfterStop` | pass: s2c. With the panel open the Hub held 19 observer lines, among them `fan_mode`, `performance_mode`, `screen_brightness`, `joystick_light_enabled`, `peak_refresh_rate`, `is_charging_separation` and `trigger_input_mode`. With Settings in front it held 2 (`animator_duration_scale` and `focus_change`). The instrumented test passed (s5). The other 4 tests of that class skip without their arguments. |

### device-page

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Page with sections | Open the page | Device | Release candidate: Y then X | pass: s1a. X in the panel closed the panel and opened the Device Page with the menu Prestazioni, Ventola, Luci, Batteria, Controller, Schermo, Comandi. The first entry had the focus (`s1a-09-page.png`). |
| Page with sections | Back from the page | Device | Release candidate: B with the menu in focus | pass: s1a. B closed the page and the home screen showed with ES-DE in focus. |
| Performance section | Select a mode | Device | Release candidate: right on the segmented control. `settings get`, `getprop` | pass: s2a. Right on Performance made `performance_mode` 2 and `persist.vendor.debug.mode` 2, and the control showed "Massima". The values were set again in the order of the design. |
| Fan section | Custom speed | Device | Release candidate: Custom, then 8 presses right on the speed slider. `settings get`, the fan speed node | pass: s2a. `fan_mode` 6, then `fan_speed` 40 and the slider showed 40%. The node `/sys/class/gpio5_pwm2/speed` read 7200 in Custom at 0% and 10200 7 s after the change to 40%. The sound of the fan is for the owner session (5.6). Owner, first use of 2026-12-18: the fan changes as the owner sets it. |
| Fan section | Speed with another mode | Device | Release candidate: two presses right on the slider with the fan mode Smart | pass: s2a. `fan_speed` stayed not set. The slider showed 0% and was dim (`s2a-06-fan-speed-smart.png`). |
| Lights section | Select a colour | Device | Release candidate: LEDs on, then right on the colour row. `settings get` | pass for the setting: s2a. The start colour `#ffe051bc` is not one of the seven, and no colour had the ring. Right gave `#ffffffff,#ffffffff` (white), and right again gave `#ffffff00,#ffffff00` (yellow). Both sticks hold the same value. What a person sees on the sticks is for the owner session (5.6). Owner, first use of 2026-12-18: the stick LEDs show the selected colour. |
| Lights section | Colour of the owner | Device | Debug build of task 6.3: right on the hue slider, then left on the saturation slider. `settings get` | pass: 6.3. The start value `#ff0000ff,#ff0000ff` (hue place 24) became `#ff2b00ff,#ff2b00ff` (250 degrees, place 25) after right on the hue. Left on the saturation then gave `#ff350dff,#ff350dff`: the same hue and a paler colour (95 %). The script set the start value again and read it back. Screenshots in `.scratch/checks/6.3/` (`lights-it.png`, `lights-en.png`). What a person sees on the sticks is for the owner session. |
| Lights section | Colour that is not in the set | Device, JVM | JVM tests of `StickColourTest`. Screenshots after the hue move | pass: 6.3. `e051bc` gives hue place 32 (320) and saturation place 13 (65 %). On the device, `#ff350dff` is not one of the seven: both sliders showed it (250 and 95 %) and the colour row had no ring. |
| Lights section | Saturation to zero and back | Device, JVM | JVM tests of `StickColourTest` and `LedSlidersTest`. Debug build of task 6.4: start value set to `#ff0000ff,#ff0000ff` (240 degrees), 20 presses left on the saturation slider, then one right. `settings get` | pass: 6.4. The saturation 0 gave `#ffffffff,#ffffffff`. One right gave `#fff2f2ff,#fff2f2ff`: hue 240 degrees, saturation 5 %. The script set the start value again and read it back. Script in `.scratch/checks/6.4/`. |
| Battery section | Charge separation | Device | Release candidate: `dumpsys battery` first, then the limit off, then the separation on. `settings get`, nodes, `dumpsys battery` | pass: s2b. At the start USB powered was true, status 3 and level 80, with the limit on. The limit off gave status 2 and +125 mA. The separation on gave `is_charging_separation` 1, `usb_charge_now` 0, status 3, USB powered true and +20 mA. The separation off gave `usb_charge_now` 1, status 2 and +178 mA. The limit was on again and the key `is_charging_separation` is deleted again. |
| Controller section | Controller style | Owner session | Debug build: the owner selects Xbox, then Retro, in the Device Page | pass: owner session of 2026-12-18. `temp_abxy_layout_mode` went from 1 to 0 and back to 1, with the three settings at 1, 0, 0 at the end. In the Xbox style the button that sent `BUTTON_A` confirmed and the button that sent `BUTTON_B` went back. |
| Screen section | Refresh rate | Device | Release candidate: left on the refresh segmented control, and the tile of the panel. `settings get`, `dumpsys display` | pass: s2a and s1b. `peak_refresh_rate` and `min_refresh_rate` read 60.0. `dumpsys display` read `mActiveSfDisplayMode` with `refreshRate=60.000004` (mode 0). Right set `120.00001` again, the start value. |
| Commands section | No Command Tile | Device | Release candidate: the Commands section with no tile | pass: s3a. The section showed "Aggiungi un comando per eseguirlo dal Device Panel" and the row "Aggiungi un comando". |

### device-panel

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Open and close | Open from the home screen | Device | Release candidate: right, then Y on the home screen | pass: s1a. Y opened the panel at the right side. The row Prestazioni had the focus ring. The home screen stayed visible behind it with the name Punktfunk. The legend of the home screen was hidden. |
| Open and close | Close | Device and JVM test | Release candidate: B with the panel open. `ActionRoutingTest.backClosesThePanel` | pass: s1a. After a move down and B, the panel was gone and the home screen had the legend again with Punktfunk in focus. Y a second time also closed it. |
| Open and close | Home button | Device and JVM test | Release candidate: the Home key with the panel open. `ActionRoutingTest.aHomeIntentClosesThePanelAndResetsTheStack` | pass: s1a. After the Home key the Hub was in front, the panel was gone and the home screen showed ES-DE, the first Pinned App. |
| Content | No Command Tile | Device | Release candidate: the panel with no tile. `PanelModelTest.noCommandTileGivesOneRowOfThreeTiles` | pass: s1a. The panel showed the tiles LED, 120 Hz and 80% in one row with no empty place (`s1a-03-panel-open.png`). |
| Change a value in the panel | Next fan mode | Device | Release candidate: right on the fan row with Smart. `settings get` | pass: s1b. `fan_mode` read 5 and the row showed "Sport". |
| Change a value in the panel | End of the values | Device and JVM test | Release candidate: right on the last fan mode and on the last performance mode. `PanelModelTest.rightOnTheLastValueIsRefusedWithNoSound` | pass: s1b. Right on Custom left `fan_mode` at 6. Right on High Performance left `performance_mode` 2, the property 2 and `fan_mode` 4 as they were after 3 s. The values were set again in the design order. |
| Change a value in the panel | Switch a tile | Device | Release candidate: confirm on the LED tile. `settings get`, screenshot | pass: s1b. Confirm made `joystick_light_enabled` read `1,1` and the tile changed from the off colour (44,42,82) to the on colour (172,183,226). The second confirm gave `0,0`. |
| Way to the Device Page | All settings | Device | Release candidate: X with the panel open, and a tap on the footer entry | pass: s1a and s1c. X and the tap each closed the panel and opened the Device Page. |
| Legend and feedback | Legend of the panel | Device | Release candidate: the text of the footer | pass: s1a. The footer showed "X Tutte le impostazioni" and "B Chiudi". |
| Touch in the panel | Drag a slider | Device | Release candidate: `input swipe` on the volume slider, from the thumb to the middle of the track | pass with a note: s1c. The drag ended at the middle of the track and the music volume was 8 of 15 (53%). The middle is between the places 7 and 8, and 8 is one of the two nearest. The drag to the left end of the brightness slider gave `screen_brightness` 1. |
| Touch in the panel | Tap outside | Device | Release candidate: `input tap` on the plate of ES-DE beside the open panel | pass: s1c. The panel closed. The Hub stayed in front, so no app started from the plate. Taps on the arrows of the fan row, on the LED tile and on the footer entry also worked. |

### gamepad-navigation

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Button map | Back on the home screen | Device | Release candidate: B on the home screen | pass: s1a. After B the Hub was the top activity and the home screen was the same. |
| Button map | Back from the Library | Device | Debug build: right, R1, B | pass: s4. With Punktfunk in focus on the home screen, R1 opened the Library and B returned to the home screen with Punktfunk in focus. |
| Button map | Device button on the Library | Device and JVM test | Debug build: Y on the Library, and the store. `LibraryStateReviewTest.theDeviceButtonGoesToTheHubAndChangesNoApp` | pass: s4. Y opened the Device Panel over the Library. `pinned` and `hidden` in `hub.xml` were equal before and after, and the feedback log held one line `sound PageOpen`. The legend and the readings row of the Library were hidden (`s4-01-library-panel.png`). |
| Button legend | Legend on the Library | Device and JVM test | Debug build: the legend texts. `LibraryStateTest.legendNamesTheActionsThatWork` | pass: s4. The legend showed A Apri, X Opzioni, Y Device, L1 Home and B Indietro. With the options panel open it showed Seleziona and Chiudi. |
| Button legend | Controller style changes | Owner session | Debug build: the owner presses the face buttons in the Xbox style | pass: owner session of 2026-12-18. The printed X, Y, A and B sent `BUTTON_Y`, `BUTTON_X`, `BUTTON_B` and `BUTTON_A`. Each code ran the action of its letter, and the legend did not change. |
| Each press acts | Fast presses | Instrumented test and device | Debug build, Library grid, sounds on. `FastInputDeviceTest.fastKeyPresses`: 5 right presses 50 ms apart, then the plate in focus from a screenshot. `FeedbackDeviceTest.fivePressesStartOnTime` (5 presses 50 ms apart) and `twentyPressesStartOnTime` (20 presses 60 ms apart): time from the call on the main thread to the return of `play()`. `IdleLoopTest` (JVM): the time rule of the silent loop | pass: task 6.1. Cause: `AudioTrack.stop` and `play` on a fast track stalled 20 to 38 ms each, about every fourth restart, on the main thread: a feedback call took up to 92 ms, and the input queued behind it. Fix: the track and vibrator calls run on a feedback thread. The focus move sound has two tracks in turn, and a silent loop on the output keeps the fast mixer awake for 10 s after each sound. Before the loop (one track per sound, feedback thread): slowest start 118 ms (20 presses) and 77 ms (5 presses), 2 to 5 late starts over 20 ms. After: slowest start 7.9 and 6.5 ms (20 presses, 2 runs), 9.0 and 11.0 ms (5 presses, 2 runs), 0 late starts, slowest main thread call 0.62 ms. The focus was on the sixth plate and the log had 5 lines `sound FocusMove`. Presses after an idle of 0.3, 0.5, 1, 2, 4 and 8 s started in 5.4 to 11.3 ms (2 runs). The first press after an idle of 13 s starts in 16 to 20 ms (the output was in standby), and the next one in 4 to 5 ms. A press 10 to 12 s after the last one finds the output awake but the mixer idle and can start about 100 ms late. The log shows `loop start` at the start of the Hub and `loop stop` 10.0 s after the last press, and `dumpsys media.audio_flinger` shows the output thread in standby 6 s later. AudioFlinger gave 5 fast tracks (`fastTrackAvailMask=0`) and denied the fast flag to the loop track, which plays as a normal track on the same output Owner session of 2026-12-18: the owner accepts the fast presses with the sounds on. |
| Each press acts | Fast stick pushes | Instrumented test and device | Debug build, Library grid, sounds on. `FastInputDeviceTest.fastStickPushes`: 3 pushes of the stick (`AXIS_X`) and 3 of the D-pad (`AXIS_HAT_X`), each 100 ms apart, injected as joystick motion events. Frame check of phase 1 (`frames20`: 20 moves with `input keyevent`, 5 right and 5 left twice, 0.2 s between presses) on the minified release APK, Library grid, sounds on, 3 runs 12 s apart | pass: task 6.1. The focus moved 3 plates in both cases and the log had 3 lines `sound FocusMove`. Before the fix a feedback call took up to 95 ms (stick) and 88 ms (D-pad). After it, 63 us and 58 us. Janky frames: 0.00 %, 0.00 % and 0.00 % of 321 frames each (99th percentile 15, 11 and 11 ms). The limit is 5 %. The store of the owner held `sounds=false`: the check set it to `true` with the debug build and set it back to `false`, read back |
| Click of a stick | Click with an app in focus | JVM test and device | `KeyMapTest.aClickOfAStickIsTakenWithNoAction` for both sticks. On the debug build, an injected `BUTTON_THUMBL` with the Device Page in front | pass: the test passes, and the injected click ran no action. The owner did not click a stick by hand after the change. |

### root-helper

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Command length | Command over the limit | Instrumented test and device | `RootShellScriptDeviceTest.aCommandOf2000BytesWritesItsMarker`, and the tile "Long" | pass: s5. The command had 2000 to 2200 bytes, the call returned exit code 0 and `test -e` found the marker. The same path ran in the tile "Long" of s3a (see the row "Long command" of command-tiles). |
| Command length | Script file is removed | Instrumented test and device | `RootShellScriptDeviceTest` (the teardown of each test), and `run-as ls files/root/commands` | pass: s5 and s3b. After each of the 5 tests the folder held only `limit.sh`. After the tile runs of s3b, `run-as ls -A files/root/commands` printed `limit.sh` and nothing else. The folder `files/root/functions` did not exist yet. |
| End of a command on the device | Command that does not end | Instrumented test and device | `RootShellScriptDeviceTest.aSleepEndsAtTheLimitAndLeavesNoProcess`, and the tile with `sleep 300` | pass: s5 and s3b. The test got the failure "timeout" within 7 s for a limit of 5 s, `ps` showed no `sleep 300` and the next command `echo next` returned its output. The tile run ended after the 30 s limit with no process left. |
| Output of a command from a script file | Large output | Instrumented test | `RootShellScriptDeviceTest.aLargeOutputComesBackAsAtMost4000Bytes` and `aCutThatBreaksACharacterGivesNoBrokenCharacter` | pass: s5. 100000 bytes of output came back as 3900 to 4000 bytes with exit code 0. A cut inside a multibyte character gave no broken character. |

## Changes after the scenario run

The scenario run and the frame check used the build of commit c139eae. Three commits changed the code after them, from the drift review. The release candidate `.scratch/keep/atrio-phase2-candidate.apk` holds them: it is the build of commit d6d1606.

| Commit | Change | Evidence |
|---|---|---|
| abdf532 | A step on a value that the Hub cannot read writes nothing | JVM tests of `DeviceFunctions`, of the panel model and of the page model. Not seen on the device: each function of the device has a value that the Hub can read |
| e64c775 | A value row has 8 dp between an arrow and the value | Screenshot of the panel on the debug build: no crash, the value pill is wider |
| d6d1606 | `PanelHost` has no function to close the panel or to open the Device Page | No change of behaviour: nothing called them. The JVM tests of the routing pass |

The JVM tests pass on this commit: 743 tests, 0 failures. The owner session uses this build.

## Changes after the first use by the owner

The owner used the release candidate on 2026-12-18 and named three points. Tasks 6.1 to 6.4 changed the code for them: the sounds and the haptics run on a thread of their own with a silent loop that keeps the output awake, L1 and R1 have a bumper cap in the legend, and the lights section has a hue slider and a saturation slider that keep the last hue. Each task has its device check in its issue (#48 to #51), and its scenarios have rows in this file. The 54 scenarios of the first run were not run again after these changes.

The release candidate `.scratch/keep/atrio-phase2-candidate.apk` is now the build of commit 28df6f4. The JVM tests pass on it: 776 tests, 0 failures. The owner session uses this build.

## Frames and memory

Release candidate of phase 2 (`.scratch/keep/atrio-phase2-candidate.apk`, sha256 `ae5c6cdd`), built from `main` at commit c139eae. Checked on 2026-12-18. Atrio in front on the home screen. The store of the owner holds the built-in landscape Backdrop. The Backdrop was not changed.

### Frame check

`dumpsys gfxinfo sh.cappyt.atrio reset` with the Device Panel open (key code 100), then 20 focus moves in the panel (4 down, 4 up, 4 down, 4 up, 4 down), 0.3 s between presses, then `dumpsys gfxinfo`. The script sent only key codes 20 and 19 in the panel.

| Backdrop | Moves | Total frames | Janky frames | Share | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|
| Built-in landscape | 20 | 402 | 5 | 1.24 % | 5 ms | 10 ms | 12 ms | 17 ms |

- The limit is 5 % janky frames. It reads the line "Janky frames" of `gfxinfo`, as the design section "Checks" says. The share is under it: pass.
- The line "Janky frames (legacy)" is not the limit. It reads 44 of 402 (10.95 %). It is given for information only.

### Memory

`dumpsys meminfo sh.cappyt.atrio` with the panel open, PSS in KB.

| State | TOTAL PSS | Java heap | Native heap | Graphics |
|---|---|---|---|---|
| Panel open over the landscape | 96540 | 16196 | 27108 | 38364 |

Phase 1 read 91016 KB total PSS on the home screen with no panel.

### Device state

- `settings list system` before the panel opened and after it closed: equal.
- The panel closed with key code 97. The focus of the home screen was on the same tile (ES-DE) before and after. The screenshots differ only in the temperature and in the drift of a cloud of the Backdrop.
- The screenshots and the raw output are in `.scratch/checks/5.5/` (`run1-*`).

## Owner session

Task 5.6, on 2026-12-18, in one sitting with task 5.4 of `add-home-hub`. The device held the debug build of the release candidate. The log of the session is in `.scratch/checks/session/`.

| Point | Result |
|---|---|
| Buttons in the Retro style | Each face button, L1, R1 and Start ran the action of the legend. L2, R2, M1, M2 and Select ran no action |
| Change of the style in the Device Page | The device held the Xbox style, then the Retro style again |
| Buttons in the Xbox style | The face buttons sent the code of their place. The Hub follows the codes (owner decision) |
| Click of a stick | It confirmed, through the `DPAD_CENTER` of the platform. Owner decision: it does nothing. The code changed after the session: a JVM test covers both sticks, and an injected click of the left stick on the device ran no action |
| Physical volume keys with the panel open | The slider follows each press |
| Sticks | The left stick moves the focus. The right stick has no action in the Hub |
| Colour of the stick LEDs, fan | Accepted in the first use of the same day |
| Sounds, haptics, fast presses | Accepted |
| Device Panel and Device Page | Accepted |

The owner accepts phase 2.

## Changes after the owner session

The last drift review ran after the owner session. Its fixes changed the code in three points. The release build `.scratch/keep/atrio-phase2-candidate.apk` holds them: it is the build of commit 58c3fca. The JVM tests pass on it: 774 tests, 0 failures.

| Change | Evidence | On the device, 2026-12-18 |
|---|---|---|
| The key map has no controller style: the parameter, the empty tables and the observer of the Hub are gone | No change of behaviour: the tables were empty. `KeyMapTest` passes | No check needed |
| The hue track goes from 0 to 350 degrees, as the places of the slider | `StickColourTest.theTracksStartAndEndAtTheRightColours` | pass: in the screenshot of the lights section the track ends at the colour of 350 degrees, and the thumb of 240 degrees sits at 0.69 of the track |
| The silent loop also starts when the sounds setting arrives after the tracks are built | Read of the code: the first sound after a cold start paid the wake of the mixer | pass: debug build, sounds on, after `am force-stop` and a start with no key: the feedback log has `loop start` with no sound line before it, and `loop stop` 10.0 s later |

The scenario "Click with an app in focus" names the home screen. On the release build, an injected click of the left stick on the home screen with ES-DE in focus started no app: the Hub stayed in front.

The owner then tried both by hand on this build: a click of a stick has no action in the Hub, and the right stick works in a game, so the restore of the vendor option "Disable joysticks" holds for both sticks.

The device holds this release build: the hash of the installed APK equals the hash of the file. One start shows no crash, the HOME intent resolves to `sh.cappyt.atrio.HomeActivity`, and `settings list system` is the same before and after the checks. The sounds setting of the owner is off, as before the checks.
