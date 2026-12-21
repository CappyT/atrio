# Tasks

`design.md` holds every decision and value that a task needs. A task makes no decision of its own: when something is not decided, the agent stops and asks.

- Kind: each `UI` task and each `logic` task goes to a general agent. A `design` task belongs to the main session.
- Needs: the tasks that must be done first. At most four tasks run at the same time. Two tasks that write the same path never run at the same time.
- Writes: the only paths that the task may create or change. A needed change in another path is a question for the main session.
- Check: what shows that the task is done. Each condition must hold.
- Device: groups 1, 4 and 5 need the device. Groups 2 and 3 run without it, except the device condition of 3.2.
- The build of the owner and the end state of a device script are in `CLAUDE.md`, section "Device". The build of the owner is the release build of phase 3: the Overlay service is on, and the vendor key `prevent_press_home_accidentally` is 0.

Path prefixes:

- `M/` is `app/src/main/kotlin/sh/cappyt/atrio/`
- `T/` is `app/src/test/kotlin/sh/cappyt/atrio/`
- `A/` is `app/src/androidTest/kotlin/sh/cappyt/atrio/`
- `D/` is `app/src/debug/kotlin/sh/cappyt/atrio/`
- `R/` is `app/src/main/res/`

Commands:

- JVM tests: `./gw :app:testDebugUnitTest`.
- Builds: `./gw :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease`.
- Device check: put the adb commands of the check in one script in `.scratch/checks/p4-<task>/`, and run it as `tools/with-device bash <script>`. `CLAUDE.md` and the design section "Checks" hold the rules. The scripts of phase 3 in `.scratch/checks/4.1/` to `5.4/` and of task 1.1 in `.scratch/checks/p4-1.1/` hold working restore traps.
- The stand-in game: install the test APK, then `am start -n sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame`. Its log tag is `AtrioStandIn`. Remove it at the end with `adb uninstall sh.cappyt.atrio.test`.
- A root command from a script: the debug probe `ControllerProbeService` runs one with the action `ROOT` (see `.scratch/checks/p4-1.1/`).
- Key codes for `input keyevent`: up 19, down 20, left 21, right 22, A 96, B 97, X 99, Y 100, L1 102, R1 103. They reach the focused window.
- A key from the controller node: `sendevent /dev/input/event7 1 <code> 1`, `sendevent /dev/input/event7 0 0 0`, then the same with the value 0. This path does not pass the Controller Driver, so it does not take the layout of the controller style (`docs/device/handheld-settings.md`). Home is code 102 there.

## 1. Device measurements

- [x] 1.1 `logic` Needs: none. Writes: `docs/device/game-assistant.md`, `D/probe/**`, `app/src/debug/AndroidManifest.xml`.
  - Measure what Game Assistant writes per app, and read its table.
  - Check: `docs/device/game-assistant.md`, section "Per-app table", holds the results with their date and evidence.
- [x] 1.2 `logic` Needs: none. Writes: `docs/device/handheld-settings.md`, `D/probe/**`.
  - With the stand-in game in front, send A from the controller node, then write the other controller style through the Root Helper, then send A again. Record the key code and the device id that the stand-in game logs for each A, the time from the write to the new device, and whether the stand-in game gets each key.
  - Do the same with a write of the trigger mode, with a trigger press from the controller node.
  - Check:
    - `docs/device/handheld-settings.md` holds each result with its date and its evidence file.
    - The script ends with the start values of the keys of the design section "Checks", and the build of the owner installed.
- [x] 1.3 `design` Needs: 1.2. Writes: `openspec/changes/add-app-profiles/**`.
  - Write the result of 1.2 into the design section "Measurements before the wiring" and the risks.
  - Check: `openspec validate add-app-profiles --strict` passes.

## 2. Logic

- [x] 2.1 `logic` Needs: none. Writes: `M/profiles/AppProfile.kt`, `M/profiles/ProfileCodec.kt`, `M/profiles/ProfileRules.kt`, `T/profiles/AppProfileTest.kt`, `T/profiles/ProfileCodecTest.kt`, `T/profiles/ProfileRulesTest.kt`.
  - Write the model of the design section "Profile model", the codec of the section "Codec", and the rule of the section "Rule of apply and release", with the signatures of the design.
  - Check:
    - A JVM test passes for each row of the table of the section "Rule of apply and release", and for a first match where two rows could match.
    - JVM tests pass for `writeOrder`, for a first apply of a profile with only the performance mode (the fan mode of `device` stays in the target), and for `Edited` from the Hub with a live return while P is active.
    - JVM tests pass for the release after a switch between two profiles, a removal while the app is in front, `Edited` for an app with no profile and no active package, `Stop` with and without an active package, `Front(Hub, false)` after a live return, and a value missing from `device`.
    - JVM tests pass for the validity of a profile: empty, fan speed with the custom fan mode, fan speed with another fan mode.
    - JVM tests pass for the codec: each value, an unknown name, a number that its value does not take, a refresh rate of 90, a profile that is not valid after the drop, a state with a fan speed and no custom fan mode, and a round trip of a profile and of a state.
- [x] 2.2 `logic` Needs: 2.1. Writes: `M/store/**`, `T/store/**`, `M/SettingOption.kt`, `T/SettingOptionTest.kt`.
  - Add the two fields of the design section "Store" to `HubState` and `HubStore`, `HubStore.updateNow`, and the keys of `atrio.set`. `atrio.set` checks a profile text with `ProfileCodec.profile`.
  - Check:
    - JVM tests pass: a store of phase 3 loads with the defaults, each field survives `updateNow` and a new read, and `removePackage` keeps the profile.
    - JVM tests pass for `atrio.set profile:<package>=<text>`, a text that is not valid, `profile:<package>=null` and `profile_state=null`.
- [ ] 2.3 `logic` Needs: 2.1. Writes: `M/profiles/ProfileEditorModel.kt`, `M/profiles/ProfileSummary.kt`, `T/profiles/ProfileEditorModelTest.kt`, `T/profiles/ProfileSummaryTest.kt`, `R/values/strings_profiles.xml`, `R/values-it/strings_profiles.xml`.
  - Write the model of the design section "Editor", the summary of the section "Session panel", and the strings of the section "Strings".
  - Check:
    - JVM tests pass for the start values with and without a profile, a start value that the choices do not hold, the fan speed row that shows only with the custom fan mode and always holds a speed, the save that is disabled with every row on "Do not change", and the moves of the focus.
    - JVM tests pass for the summary with a fake text function: one value, six values, and the fan speed.

## 3. Design and surfaces

- [x] 3.1 `UI` Needs: none. Writes: `docs/design/mock.html`, `docs/design/screens/**`, `docs/design/README.md`.
  - Draw two variants of the editor in the Overlay, in place of the session panel, over the game background of the Overlay screen: one with one row per value and the value on the right, as in the Device Panel; one with the label above the value. Draw the section "App profiles" of the Device Page with a list and with the editor open. Draw the session panel with the summary of a profile and the row "Edit profile", with the glyph `Sliders`.
  - Render each to `docs/design/screens/7-profile-<n>.png` with `google-chrome --headless`. The owner picks the variant in the main session.
  - Then write the sizes of the picked variant and the glyph `Sliders` in `docs/design/README.md`.
  - Check: each render fits 1920 x 1080 with the performance bar, and the README holds the sizes of the picked variant.
- [ ] 3.2 `UI` Needs: 2.3, 3.1. Writes: `M/profiles/ProfileEditor.kt`, `M/design/Glyphs.kt`, `D/profiles/**`, `app/src/debug/AndroidManifest.xml`.
  - Build the editor composable of variant A, the glyph `Sliders`, and a debug gallery activity that shows the editor with a profile, with no profile, with the custom fan mode, and with the service off.
  - Check:
    - `./gw :app:testDebugUnitTest :app:assembleDebug` passes, and the import test passes.
    - On the device, a screenshot of the gallery matches the README sizes within 2 px.

## 4. Wiring

- [ ] 4.1 `logic` Needs: 2.1, 2.2. Writes: `M/ProfileDriver.kt`, `M/OverlayService.kt`, `M/ProcessWide.kt`, `M/HomeActivity.kt`, `M/Hub.kt`, `M/overlay/ReturnTarget.kt`, `T/ProfileDriverTest.kt`, `T/ImportTableTest.kt`, `T/overlay/ReturnTargetTest.kt`.
  - Wire `ProfileDriver` of the design section "Driver" with its three methods, `ProcessWide.profileDriver`, the attach and the detach in the Overlay service, the live return of the section "Live return", and `profiles` in the import table with the imports of the section "Packages".
  - Check:
    - JVM tests pass for the driver with a fake event flow, a fake store, fake writes and a fake `say`: each event, the read before each write, the write order, the wait after a performance write, a failed write and its text, an exception in a write, a value that its function does not take, a start with a saved state, `edited` with no service attached, and `detach` while an apply runs (no write after the release).
    - JVM tests pass for the `Front` events of the service: an App front then the clear of the live flag, and a live flag that turns false while the Hub is in front.
    - JVM tests pass for the live return: set, an app in front, a `HOME` intent, a close with no return, and a new `HomeActivity`.
    - On the device, a profile of the stand-in game with the High Performance mode and the Sport fan mode, set with `atrio.set`, applies within 2 s after the stand-in game is in front, and the values of before return within 2 s after a short Home press.
    - On the device, a change of the fan mode in the Overlay over the stand-in game stays until Home, then the values of before return.
    - On the device, the Device Page opened from the Overlay and B keep the profile: the performance mode does not change in between (`settings get` each 100 ms).
    - On the device, the Device Page opened from the Overlay and a Home press give the values of before.
    - On the device, the service turned off during a profile gives the values of before.
- [ ] 4.2 `UI` Needs: 3.2, 4.1. Writes: `M/overlay/OverlayModel.kt`, `M/overlay/OverlayScreen.kt`, `M/overlay/SessionPanel.kt`, `T/overlay/**`, `M/OverlayHost.kt`, `M/OverlayController.kt`, `M/OverlayService.kt`, `T/OverlayControllerTest.kt`, `R/values/strings_overlay.xml`, `R/values-it/strings_overlay.xml`.
  - Wire the session panel of the design section "Session panel": the summary, the row "Edit profile", and the editor in place of the panel. The host gets the package of the app in front from `ProfileDriver.front`.
  - Check:
    - JVM tests pass for the rows, the editor mode of `OverlayModel`, the focus after back from the editor, and `Home` and `Library` with the editor open.
    - On the device, the editor opens over the stand-in game, a save of the High Performance mode applies it, and B shows the session panel with the summary.
- [ ] 4.3 `UI` Needs: 3.2, 4.1. Writes: `M/Hub.kt`, `M/HomeActivity.kt`, `M/devicepage/**`, `T/devicepage/**`, `M/home/**`, `T/home/**`, `M/library/**`, `T/library/**`, `T/PageStackTest.kt`, `R/values/strings_devicepage.xml`, `R/values-it/strings_devicepage.xml`, `R/values/strings_home.xml`, `R/values-it/strings_home.xml`, `R/values/strings_library.xml`, `R/values-it/strings_library.xml`.
  - Wire the Hub of the design section "Hub": the row "App profile" in both options panels, `openDeviceSection`, the section "App profiles" of the Device Page, and the editor in the content side of the page.
  - Check:
    - JVM tests pass for the rows of both options panels, the start read once by the Device Page, the list of the section in the order of the Library, a profile of an app that is not installed, and the empty text.
    - On the device, "App profile" on a Library app opens the editor of that app, and a save shows the profile in the section.

## 5. Integration

- [ ] 5.1 `logic` Needs: 4.1, 4.2, 4.3. Writes: `README.md`.
  - Describe App Profiles in `README.md`: what a profile holds, when it applies and when the values of before return, the three ways to the editor, the store fields, and the rollback of the design section "Migration Plan".
  - Check: the README names each new store field and the rollback.
- [ ] 5.2 `logic` Needs: 4.1, 4.2, 4.3. Writes: `openspec/changes/add-app-profiles/review/**`.
  - Independent code review of the change against its specs and design.
  - Check: the report lists each finding with its file, its severity and a failure scenario.
- [ ] 5.3 `logic` Needs: 5.2. Writes: the paths that the main session lists for each accepted finding.
  - Fix the findings of 5.2 that the main session accepts.
  - Check: each accepted finding has a test that fails before the fix, and the JVM tests and the three builds pass.
- [ ] 5.4 `logic` Needs: 5.1, 5.3. Writes: `openspec/changes/add-app-profiles/verification.md`.
  - Run each scenario of the specs of this change on the device with the release build.
  - Check: `verification.md` lists each scenario with its result and its evidence, or "owner session" for a scenario that needs a real game.
- [ ] 5.5 `logic` Needs: 5.4. Writes: `openspec/changes/add-app-profiles/verification.md`.
  - Owner session: the owner makes a profile for a real emulator from the Overlay, with a controller style, plays, goes home, edits the profile from the Library, and looks at the section of the Device Page.
  - Check: `verification.md` holds what the owner saw for each step, and whether the emulator kept the controller after the style change.

## Workflow follow-up

- Run the spec review in drift mode, then archive the change with `openspec archive add-app-profiles`, and make the release build the build of the owner.
