# Tasks

`design.md` holds every decision and value that a task needs. A task makes no decision of its own: when something is not decided, the agent stops and asks.

- Kind: a `UI` task that draws a whole surface goes to the UI agent. Each other `UI` task and each `logic` task goes to a general agent.
- Needs: the tasks that must be done first. At most four tasks run at the same time.
- Writes: the only paths that the task may create or change. A needed change in another path is a question for the main session.
- Check: what shows that the task is done. Each condition must hold.

Path prefixes:

- `M/` is `app/src/main/kotlin/sh/cappyt/atrio/`
- `T/` is `app/src/test/kotlin/sh/cappyt/atrio/`
- `A/` is `app/src/androidTest/kotlin/sh/cappyt/atrio/`
- `D/` is `app/src/debug/kotlin/sh/cappyt/atrio/`
- `R/` is `app/src/main/res/`

Commands:

- JVM tests: `./gw :app:testDebugUnitTest`.
- Builds: `./gw :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease`. The APKs are `app/build/outputs/apk/debug/app-debug.apk`, `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` and `app/build/outputs/apk/release/app-release.apk`.
- Device check: put the adb commands of the check in one script in `.scratch/checks/<task>/`, and run it as `tools/with-device bash <script>`. `CLAUDE.md` holds the rules for the end of a device script.
- One instrumented class: install the debug APK and the test APK with `adb install -r`. Run `adb shell am instrument -w -e class <class> sh.cappyt.atrio.test/androidx.test.runner.AndroidJUnitRunner`. At the end, run `adb uninstall sh.cappyt.atrio.test`. No task runs `connectedDebugAndroidTest`: it removes the store of the owner.
- An instrumented test that changes the device runs only with the argument `-e deviceWrite 1`. Without the argument, the test skips itself with `assumeTrue`.
- Start of the Hub over adb: `am start -n sh.cappyt.atrio/.HomeActivity -a android.intent.action.MAIN -c android.intent.category.HOME`. Debug options go in as string extras (`--es`), on the debug build only.
- Gallery of the debug build: `am start -n sh.cappyt.atrio/.design.GalleryActivity`.
- Feedback log of the debug build: `adb logcat -s AtrioFeedback`. The open of a page or of the panel prints `sound PageOpen` while the sounds setting is on.
- Key codes for `input keyevent`: up 19, down 20, left 21, right 22, A 96, B 97, X 99, Y 100, L1 102, R1 103, Start 108, the Home key 3.
- Start value: a device check follows the design section "Checks". It reads the start value of each setting that it changes, and it sets that value again at its end.
- Pinned Apps and Hidden Apps of the owner: a check that changes them sets them again with the debug option `atrio.set` (`pinned=<components>` and `hidden=<components>`, see `README.md`).

## 1. Device logic

- [x] 1.1 `logic` Needs: none. Writes: `M/root/**`, `T/root/**`, `A/root/RootShellScriptDeviceTest.kt`, `M/setup/HomeSetup.kt`, `T/setup/HomeSetupTest.kt`, `R/values/strings_setup.xml`, `R/values-it/strings_setup.xml`, `docs/device/root-helper.md`. Change the client as the design section "Root Helper clients" says: the folder parameter with its default, `run` with its inline rule, `runScript` with the limit script, and the removal of files at creation. Remove the failure "too long", its use in `setup` and its two strings. Write the limit script from the measured recipe, and record its text and the results of this task in a new section "Limit script" of `docs/device/root-helper.md`. Check:
  - JVM tests pass for these cases. A command whose wrapped form has 255 bytes goes inline. A command whose wrapped form has 256 bytes goes through a script file. `runScript` sends `sh <limit script> <script> <seconds>` with no wrapper. The reply code `T` becomes the failure "timeout". A reply with an exit code and an output becomes that result. The client deletes the script, the output file and the end file after the call. A new client deletes each file in its folder. `RootShell()` with no argument compiles, and no file outside the Writes changes.
  - On the device, with `-e deviceWrite 1`: a command of 2000 bytes that writes the marker `/data/local/tmp/atrio-1-1` with its last statement returns exit code 0, and the marker exists. The test removes the marker.
  - On the device: `runScript` of `sleep 300` with a limit of 5 s returns the failure "timeout" within 7 s. After it, `ps -A` shows no `sleep 300`, and the next command returns its result.
  - On the device: `runScript` of a command that prints 100000 bytes returns an output of at most 4000 bytes.
  - On the device: the folder of the client holds only `limit.sh` after each test.
- [x] 1.2 `logic` Needs: none. Writes: `M/device/DeviceFunction*.kt`, `M/device/VendorSource.kt`, `M/device/VendorValues.kt`, `M/device/VendorSettings.kt`, `T/device/DeviceFunction*Test.kt`, `T/device/DeviceValuesTest.kt`, `A/device/DeviceFunctionsDeviceTest.kt`, `A/device/BrightnessPathMeasureTest.kt`, `docs/device/device-facts.md`. First step: measure the write of `screen_brightness` through the Root Helper, with `-e deviceWrite 1`. `settings put system screen_brightness 40` through the helper must change the brightness that `dumpsys display` shows. Record the result in the section "Write paths" of `docs/device/device-facts.md`. If the screen does not follow, stop and report. Then write the table and the class `DeviceFunctions` of the design section "Device Functions in `device`", with the reuse rules of the section "Reuse of phase 1". `VendorKeys`, `VendorModes` and `ModeValue` keep each public name and member. The class takes as parameters: the root call as a function value, a `VendorSource`, the highest rate of the display as a function value, and a coroutine scope. Check:
  - JVM tests pass for the command text of each function and each value of the table.
  - JVM tests pass for the read rule of each row: a setting that is not set, `120.00001`, a colour in upper case, a colour with no alpha, a decimal number, a raw duty over 100, a value outside the table.
  - JVM tests pass for a failed helper call, an exit code that is not 0, a read that differs from the asked value, and a performance output that differs from the asked number.
  - JVM tests pass for a new value that replaces a value that waits, and for a step that starts from the value that waits.
  - The existing tests of `T/device/DeviceValuesTest.kt` pass.
  - On the device, with `-e deviceWrite 1`, the instrumented test changes the fan mode to another mode and reads it with `settings get system fan_mode`. It does the same for the charge limit. It sets both start values again.
- [x] 1.3 `logic` Needs: none. Writes: `M/device/DeviceReadings.kt`, `M/device/ReadingParsers.kt`, `M/device/Power.kt`, `M/device/Volume.kt`, `T/device/ReadingParsersTest.kt`, `T/device/PowerTest.kt`, `T/device/VolumeTest.kt`, `A/device/VolumeReadingsDeviceTest.kt`. Write the volume of the design section "Volume in `device`" and the two new readings of the section "Live readings", with the text of the power. Add `setFunctionReadings(on)`, which turns the two new readings on and off. Do not change `T/device/DeviceValuesTest.kt`. Check:
  - JVM tests pass for the fan speed parser, and for the power from a current and a voltage.
  - JVM tests pass for the text of the power: a draw, a charge, a number that rounds to zero, and the Italian decimal comma.
  - JVM tests pass for the volume index of a slider place.
  - On the device, with `-e deviceWrite 1`, the instrumented test sets the volume to another index and reads it from `AudioManager`. It gets the change event for `cmd media_session volume --stream 3 --set <index>`. It sets the start volume again.
  - On the device, the fan speed and the power are not hidden.
- [x] 1.4 `logic` Needs: 1.1. Writes: `M/commands/**`, `T/commands/**`, `A/commands/**`. Write the Command Tiles of the design section "Command Tiles in `commands`": the model, the codec with the key table, the store, and the runner with its results and its events. The runner takes the `runScript` call as a function value. Check:
  - JVM tests pass for the codec in both directions, and for the id of a new tile.
  - JVM tests pass for the refused blank name, the refused blank command and the limit of 24 characters.
  - JVM tests pass for a confirm on the tile that runs, and for a confirm on another tile during a run.
  - JVM tests pass for each row of the result table, and for an output that is cut to its last 4000 characters.
  - On the device, with `-e deviceWrite 1`, a tile whose command writes the marker `/data/local/tmp/atrio-1-4` gives the result `done`, and the marker exists. The test removes the marker and the tile.

## 2. Design components

- [x] 2.1 `UI` Needs: none. Writes: `M/design/**`, `D/design/**`, `T/design/**`, `R/values/strings_design.xml`, `R/values-it/strings_design.xml`. Add the components that the design section "Device Panel in `panel`" lists under "New components in `design`", with the states that it gives for the tile. Add the glyphs `Power`, `Network` and `Rocket` with the shapes of the glyph table of `docs/design/README.md`, and the function that gives the glyph of a Command Tile glyph name. Reuse each glyph that the design section "Reuse of phase 1" lists. Show each new component in the gallery, in each of its states. Check:
  - `./gw :app:testDebugUnitTest :app:assembleDebug` passes.
  - A JVM test passes for the glyph of each glyph name and of a name that is not in the set.
  - On the device, a screenshot of the gallery shows each new component in each state.
  - The sizes of each component in the screenshot equal the tables of `docs/design/README.md` within 2 px.

## 3. Wiring

- [x] 3.1 `logic` Needs: 1.1, 1.2, 1.3, 1.4, 2.1. Writes: `M/*.kt`, `T/*.kt`, `D/DebugOptions.kt`, `app/src/release/kotlin/sh/cappyt/atrio/DebugOptions.kt`, `M/panel/PanelHost.kt`, `M/panel/DevicePanel.kt`, `M/devicepage/DevicePage.kt`, `M/home/**`, `T/home/**`, `M/apps/AppInfo.kt`, `T/apps/AppInfoTest.kt`, `R/values/strings_hub.xml`, `R/values-it/strings_hub.xml`, `R/values/strings_home.xml`, `R/values-it/strings_home.xml`. Wire the change in the base package:
  - `ProcessWide`: the two clients with their folders, and the Command Tile runner with its store.
  - The import test: `commands` and `panel` as rows of the table, `devicepage` as a page, with the imports of the design section "Packages".
  - `Page.Device`, and the state "Device Panel open" with each close rule of the design section "Device Panel in `panel`".
  - The action handler of the panel as a layer before the page handler, and the default of the secondary action.
  - The layer of the panel: the slide and the tap outside. The home screen hides its legend while the panel is open.
  - The class `Hub` exposes the Command Tile object to the pages.
  - `PanelHost` with each member that the design lists, and its implementation by the class `Hub`.
  - The `DeviceFunctions`, the volume and the flag of the new readings: they run while a surface with Device Functions is in front. The readings of phase 1 also run on the Device Page.
  - The message of each Command Tile result event.
  - The text focus state: the key events and the stick drivers follow the rule of the design section "Device Page in `devicepage`". The stick drivers reset when an input device goes away.
  - The mode texts of the base package call the map of `VendorModes`.
  - The home screen: remove the start of the vendor Handheld Settings. Y does nothing while the options panel or the move mode is active.
  - Move the "App info" start to `M/apps/AppInfo.kt`.
  - The debug option `atrio.panel` with the value `open`.
  - `DevicePanel` and `DevicePage` as placeholders that show the title "Device" of `strings_hub.xml`.

  Check:
  - JVM tests pass for the default of the secondary action on the home screen and on a page that does not handle it.
  - JVM tests pass for the panel layer: the panel handler gets each action, and the page handler gets none.
  - JVM tests pass for each close rule: back, the secondary action, the options action, a `HOME` intent, the stop of the activity.
  - JVM tests pass for Y during the options panel and during the move mode of the home screen.
  - The import test passes, and a new case shows that a base type in `panel` fails.
  - On the device, key code 100 on the home screen shows the panel placeholder, and the feedback log prints `sound PageOpen` once.
  - On the device, key code 97 closes the placeholder, and the focus of the home screen is the same.
  - On the device, key code 99 in the panel shows the page placeholder.
  - On the device, the Home key with the panel open shows the home screen with no panel.
  - On the device, this task sends no Y on the Library: the Library still hides an app on Y until task 4.4.

## 4. Surfaces

- [x] 4.1 `UI` Needs: 3.1. Writes: `M/panel/**` except `PanelHost.kt`, `T/panel/**`, `R/values/strings_panel.xml`, `R/values-it/strings_panel.xml`. Build the Device Panel of the design section "Device Panel in `panel`". Check:
  - The visual check against `docs/design/screens/3-device-panel.png` passes for the panel, the header, the two value rows, the two sliders, the tiles and the footer.
  - JVM tests pass for the focus moves of the panel, and for the rows of tiles with 0, 2 and 7 Command Tiles.
  - JVM tests pass for a step at the end of the values, and for a step from a value outside the table.
  - On the device, right on the fan row changes `settings get system fan_mode` to the next mode. The script sets the start value again.
  - A JVM test passes for right on the last performance mode: nothing changes. The scenario run (5.4) checks it on the device, with the restore order of the design section "Checks".
  - On the device, right on the brightness slider changes `settings get system screen_brightness`. The script sets the start value again.
  - On the device, the volume slider follows `cmd media_session volume --stream 3 --set <index>`. The script sets the start volume again.
  - On the device, confirm on the function tile of the stick LEDs changes `joystick_light_enabled`. The script sets the start value again.
  - On the device, a tap outside the panel closes it, and the page behind does not change.
- [x] 4.2 `UI` Needs: 3.1. Writes: `M/devicepage/**` except the files named `Command*.kt`, `T/devicepage/**` except the files named `Command*Test.kt`, `R/values/strings_devicepage.xml`, `R/values-it/strings_devicepage.xml`. Build the Device Page of the design section "Device Page in `devicepage`", where the section table wins over the render, with each section except the content of the commands section, which shows its empty text. Check:
  - The visual check against `docs/design/screens/4-device-page.png` passes for the menu, the header and the segmented control.
  - JVM tests pass for the moves in the content, for left at the first value, and for left on a switch.
  - On the device, one change of each of these controls shows on the device, and the script sets each start value again. The performance mode: `settings get system performance_mode` and `getprop persist.vendor.debug.mode`. The fan mode: `fan_mode`. The Custom speed: `fan_speed`. The temperature source: `fan_thermal_management_area`. The LED colour: `joystick_led_light_picker_color`. The LED brightness: `led_light_brightness_percent`. The charge limit: `percent_80_charge_limit`. The trigger mode: `trigger_input_mode`. The refresh rate: the active mode of `dumpsys display`.
  - On the device, the Custom speed slider takes no change while the fan mode is Smart.
  - On the device, the check of the charge separation follows the design section "Checks". When the device is not on the charger, report "not checked".
  - On the device, the change of the controller style is not sent. The owner session (5.6) checks it, with touch as the way back.
  - On the device, each of the four vendor rows opens its screen, and the Home key returns to the Hub.
- [x] 4.3 `UI` Needs: 4.1, 4.2. Writes: `M/devicepage/Command*.kt`, `T/devicepage/Command*Test.kt`, `M/devicepage/DevicePage.kt`, `R/values/strings_devicepage.xml`, `R/values-it/strings_devicepage.xml`. Build the commands section and its editor. Check:
  - JVM tests pass for the states of the editor: each message of a save with a missing part, back with changes, the focus after a save, the remove question.
  - On the device, add a tile with `input text` for its name and its command. The tile shows in the commands section and in the Device Panel, also after `am force-stop` and a start.
  - On the device, with the text focus in the command row, `input keyevent 66` adds a second line.
  - On the device, "Save" with no command shows "Enter a command" and saves nothing.
  - On the device, "Remove" then back keeps the tile. "Remove" then "Remove" removes it.
  - On the device, a confirm on the tile in the Device Panel writes the marker `/data/local/tmp/atrio-4-3`. The row of the tile shows the result, and the editor shows the output. The script removes the marker and the tile.
- [x] 4.4 `UI` Needs: 3.1. Writes: `M/library/**`, `T/library/**`, `R/values/strings_library.xml`, `R/values-it/strings_library.xml`. Change the Library page as the design section "Library page" says. Use the "App info" start of `apps`. Hide the legend and the readings row of the page while the Device Panel is open. Check:
  - JVM tests pass for each row of the options panel, for back, and for Y while the options panel is open.
  - On the device, key code 99 on an app opens the options panel. Its pin row makes the app the last Pinned App.
  - On the device, the hide row hides the app.
  - On the device, key code 97 closes the options panel, and the app stays in the grid.
  - On the device, key code 100 opens the Device Panel, and no app changes its level. A screenshot shows no legend and no readings row of the Library beside the panel.
  - On the device, the legend shows Open, Options, Device, Home and Back.
  - The script sets the Pinned Apps and the Hidden Apps of the owner again.

## 5. Integration

- [x] 5.1 `logic` Needs: 4.1, 4.2, 4.3, 4.4. Writes: `README.md`, `docs/device/input.md`. Update the controls table and the debug options. Describe the Device Panel, the Device Page and the Command Tiles. Check: each command of the changed parts of `README.md` runs with the result that `README.md` states.
- [x] 5.2 `logic` Needs: 4.1, 4.2, 4.3, 4.4. Writes: `openspec/changes/add-device-panel/review/code_review_report.md`, and review test files named `*ReviewTest.kt` under `T/` and `*ReviewDeviceTest.kt` under `A/`, each in the folder of its package. A review agent that has not seen the work reads the specs and the code of this change, and reports each defect with its file and line. Each review test that fails today has `@Ignore`. The main session writes the report with a decision for each finding. Check: the report lists each finding with its decision, and no finding is open.
- [x] 5.3 `logic` Needs: 5.2. Writes: the files that the report names in its findings with the decision "fix", and the review test files of 5.2. Fix each of those findings. Remove the `@Ignore` of each review test that the fix makes pass. Check: `./gw :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` passes, and no review test has `@Ignore`. On the device, each finding that the reviewer saw on the device no longer shows with the same sequence.
- [x] 5.4 `logic` Needs: 5.1, 5.3. Writes: `openspec/changes/add-device-panel/verification.md`. List each scenario of the eight spec deltas with its kind of evidence from the design section "Checks". Run each device check on the release build, and on the debug build where a check needs a debug option. Check: `verification.md` has one line for each scenario, with pass, fail or "not checked" and the reason. No line says fail. Each setting of the device has its start value.
- [x] 5.5 `logic` Needs: 5.4. Writes: `openspec/changes/add-device-panel/verification.md`. Run the frame check of the design section "Checks" on the release build: open the panel with key code 100 on the home screen. The store of the owner holds the built-in landscape Backdrop: when it holds another, record that Backdrop and do not change it. Read the memory of the Hub with the panel open (`dumpsys meminfo sh.cappyt.atrio`). Check: `verification.md` has the share of the line "Janky frames" and the memory value. The share is at most 5 %.
- [x] 5.6 `logic` Needs: 5.5, and task 5.4 of `add-home-hub` in the same sitting. Writes: `openspec/changes/add-device-panel/verification.md`. Owner session. The owner changes the controller style in the Device Page and reads the legend. The owner looks at two colours of the stick LEDs, hears the fan in the Sport and the Quiet mode, presses the volume keys with the panel open, and uses the panel and the page with the gamepad. Check: the lines of `verification.md` for the scenarios "Controller style", "Select a colour", "Custom speed" and "Volume key" have their result, and the owner accepts the panel and the page.

## 6. Owner feedback

- [x] 6.1 `logic` Needs: 5.5. Writes: `M/feedback/**`, `M/input/**`, `M/design/Motion.kt`, `M/StickDriver.kt`, `M/ActionRouting.kt`, `M/HomeActivity.kt`, `M/Hub.kt`, `T/feedback/**`, `T/input/**`, `T/*.kt`, `A/feedback/**`, `A/FastInputDeviceTest.kt`, `openspec/changes/add-device-panel/verification.md`. Find the cause of the skipped animations and sounds with fast presses, as the design section "Owner feedback after the first use" says, and fix it. First step: a repeatable run on the device that shows the fault with numbers, before a change of code. If the cause is in a file outside the Writes, stop and report. Check:
  - The report names the measured cause, with the numbers before the fix.
  - A JVM test or an instrumented test fails before the fix and passes after it.
  - On the device, five right presses 50 ms apart on the Library grid move the focus by five apps, and the feedback log prints `sound FocusMove` five times.
  - On the device, three pushes of the stick 100 ms apart move the focus by three apps. An instrumented test sends the motion events.
  - On the device, no call of the feedback takes more than 4 ms on the main thread during the five presses.
  - On the device, the frame check of the design section "Checks" passes during 20 presses 60 ms apart on the Library grid: at most 5 % on the line "Janky frames".
  - `./gw :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` passes.
  - `verification.md` has the rows of the two scenarios of the requirement "Each press acts".
- [x] 6.2 `UI` Needs: 5.5. Writes: `M/design/Legend.kt`, `M/design/Tokens.kt`, `D/design/**`, `T/design/**`, `M/input/KeyMap.kt`, `T/input/KeyMapTest.kt`, `M/Hub.kt`, `M/panel/PanelHost.kt`, `docs/design/README.md`. Give the legend entry of a shoulder button the bumper cap of the design section "Owner feedback after the first use". Add the sizes to the legend table of `docs/design/README.md`. Check:
  - A JVM test passes for the kind of each button of the legend: L1 and R1 are shoulder buttons, A, B, X and Y are face buttons.
  - On the device, a screenshot of the home screen shows R1 in a bumper cap with its outer top corner at the right, and A, X and Y in round caps.
  - On the device, a screenshot of the Library shows L1 in a bumper cap with its outer top corner at the left.
  - The sizes of the bumper cap in the screenshot equal the design within 2 px.
  - `./gw :app:testDebugUnitTest :app:assembleDebug` passes.

- [x] 6.3 `UI` Needs: 6.2. Writes: `M/device/DeviceFunction*.kt`, `M/device/LedColour.kt`, `T/device/**`, `M/design/SliderRow.kt`, `M/design/Tokens.kt`, `D/design/**`, `T/design/**`, `M/devicepage/**` except the files named `Command*.kt`, `T/devicepage/**` except the files named `Command*Test.kt`, `R/values/strings_devicepage.xml`, `R/values-it/strings_devicepage.xml`, `openspec/changes/add-device-panel/verification.md`. Add the colour of the owner for the stick LEDs, as the design section "Owner feedback after the first use" says. The slider of `design` gains an optional track of colours. Check:
  - JVM tests pass for the conversion in both directions: each colour of the vendor set, `e051bc`, white, black, and a grey.
  - JVM tests pass for the command text of a colour from a hue and a saturation, and a text that is not six hex digits never reaches the command.
  - JVM tests pass for the places that the two sliders show for `e051bc`, for a move of the hue from white, and for the stop at each end.
  - On the device, right on the hue slider changes `joystick_led_light_picker_color`, and the new value has the hue of the next place. The script sets the start value again.
  - On the device, left on the saturation slider changes `joystick_led_light_picker_color` to a paler colour of the same hue. The script sets the start value again.
  - On the device, a screenshot shows the two sliders with their colour tracks, in Italian and in English.
  - `./gw :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` passes.
  - `verification.md` has the rows of the scenarios "Colour of the owner" and "Colour that is not in the set".

- [x] 6.4 `UI` Needs: 6.3. Writes: `M/device/LedColour.kt`, `T/device/**`, `M/devicepage/**` except the files named `Command*.kt`, `T/devicepage/**` except the files named `Command*Test.kt`, `openspec/changes/add-device-panel/verification.md`. Keep the last hue place in the lights section, as the design section "Owner feedback after the first use" says. Check:
  - JVM tests pass for: a fall of the saturation to 0 and a rise give the hue place of before, the hue slider shows the last hue place for a grey, the saturation track of a grey uses the last hue place, a move of the hue from a grey still gives the full saturation, and a grey gives place 0 when no hue was kept.
  - On the device, with a colour of 240 degrees: left on the saturation slider to 0 gives `ffffff`, and one right gives a colour of 240 degrees. The script sets the start value again.
  - `./gw :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` passes.
  - `verification.md` has the row of the scenario "Saturation to zero and back".
- [x] 6.5 `logic` Needs: 5.6. Writes: `M/input/KeyMap.kt`, `M/HomeActivity.kt`, `M/Hub.kt`, `T/input/KeyMapTest.kt`, `docs/device/input.md`. Record the key codes that the owner session measured, keep one key map for each style, and take a click of a stick with no action. Check:
  - A JVM test passes for a click of each stick, and a JVM test passes for the action of each code.
  - `docs/device/input.md` has the code of each button for the Retro and the Xbox style.
  - On the device, a click of the left stick on the home screen starts no app.

## Workflow follow-up

- Run the `spec-review` skill in drift mode on this change.
- Archive `add-home-hub` first, then run `openspec validate --all` and archive this change.
