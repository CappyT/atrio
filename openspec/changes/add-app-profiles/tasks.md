# Tasks

`design.md` holds every decision and value that a task needs. A task makes no decision of its own: when something is not decided, the agent stops and asks.

- Kind: each `UI` task and each `logic` task goes to a general agent. A `design` task belongs to the main session.
- Needs: the tasks that must be done first. At most four tasks run at the same time. Two tasks that write the same path never run at the same time.
- Writes: the only paths that the task may create or change. A needed change in another path is a question for the main session.
- Check: what shows that the task is done. Each condition must hold.
- Device: groups 1, 4 and 5 need the device. Groups 2 and 3 run without it, except the device conditions of 3.2.
- The build of the owner and the end state of a device script are in `CLAUDE.md`, section "Device". The build of the owner is the release build of phase 3: the Overlay service is on, and the vendor key of the Home protection is 0.

Path prefixes:

- `M/` is `app/src/main/kotlin/sh/cappyt/atrio/`
- `T/` is `app/src/test/kotlin/sh/cappyt/atrio/`
- `A/` is `app/src/androidTest/kotlin/sh/cappyt/atrio/`
- `D/` is `app/src/debug/kotlin/sh/cappyt/atrio/`
- `R/` is `app/src/main/res/`

Commands:

- JVM tests: `./gw :app:testDebugUnitTest`.
- Builds: `./gw :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease`.
- Device check: put the adb commands of the check in one script in `.scratch/checks/<task>/`, and run it as `tools/with-device bash <script>`. `CLAUDE.md` and the design section "Checks" hold the rules. The scripts of phase 3 in `.scratch/checks/4.1/` to `5.4/` hold working restore traps.
- The stand-in game: install the test APK, then `am start -n sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame`. Its log tag is `AtrioStandIn`. Remove it at the end with `adb uninstall sh.cappyt.atrio.test`.
- Profile values on the device: `settings get system performance_mode`, `fan_mode`, `fan_speed`, `peak_refresh_rate`, `controller_style`, `trigger_input_mode` (`docs/device/device-facts.md`).

## 1. Device measurements

- [ ] 1.1 `logic` Needs: none. Writes: `docs/device/game-assistant.md`, `D/probe/**`, `app/src/debug/AndroidManifest.xml`.
  - Read the Game Assistant table of the owner through the Root Helper (the probe of phase 3 runs a root command), and record its row count and its columns per row, with no package name of the owner in the docs.
  - Record whether `sqlite3` exists on the device for the Root Helper, and the path, owner, mode and SELinux context of `configs.db`.
  - With a copy of `configs.db` saved first: insert one row for the stand-in game with the Retro style and the digital trigger mode. Start the stand-in game, then the Hub, then the stand-in game. Record each write of the six profile values by Game Assistant, with its time after the change of the app in front (`settings` before and after, and `logcat` of Game Assistant).
  - Turn the screen off, wait 5 s, turn it on and unlock. Record each write of the six values, with its time after the unlock.
  - Delete the row with `sqlite3`, then `am force-stop com.rp.gameassistant`. Record whether Game Assistant still writes a value at the next change of the app in front.
  - Check:
    - `docs/device/game-assistant.md` holds each result with its date and its evidence file.
    - The routes of the first three rows of the design table "Measurements before the wiring" each have a result.
    - The script ends with `configs.db` equal to the copy (`sha256sum`), with its owner, mode and context, the six values at their start values, and the build of the owner installed.
- [ ] 1.2 `logic` Needs: 1.1. Writes: `docs/device/device-facts.md`, `D/probe/**`.
  - With the stand-in game in front, write the six profile values with six Root Helper calls, then with one call of the six commands joined by `&&`. Record the time of each way.
  - Write the controller style while the stand-in game is in front. Record the key codes that the stand-in game logs for A before and after, and whether its controller disconnects.
  - Check:
    - The last two rows of the design table each have a result in `docs/device/device-facts.md`, with the date.
    - The script ends with the six values at their start values and the build of the owner installed.
- [ ] 1.3 `design` Needs: 1.1, 1.2. Writes: `openspec/changes/add-app-profiles/**`.
  - Write the routes that 1.1 and 1.2 picked into the design table and into the sections that use them.
  - Check: `openspec validate add-app-profiles --strict` passes, and the design has no open route for groups 4 and 5.

## 2. Logic

- [ ] 2.1 `logic` Needs: none. Writes: `M/profiles/AppProfile.kt`, `M/profiles/ProfileCodec.kt`, `M/profiles/ProfileRules.kt`, `T/profiles/**`.
  - Write the model of the design section "Profile model", `ProfileCodec` of the section "Store", and `ProfileRules.step` of the section "Rule of apply and release".
  - Check:
    - A JVM test passes for each row of the table of the section "Rule of apply and release".
    - JVM tests pass for the order of the writes, a value of before that the Hub could not read, a profile with the fan speed and no custom fan mode, and an empty profile.
    - JVM tests pass for the codec: each value, a text that does not parse, an unknown name, and a round trip.
- [ ] 2.2 `logic` Needs: none. Writes: `M/store/**`, `T/store/**`, `M/SettingOption.kt`, `T/SettingOptionTest.kt`.
  - Add the four fields of the design section "Store" to `HubState` and `HubStore`, and the keys of `atrio.set`. `ProfileCodec` comes from task 2.1: until it lands, write the store code against its signature from the design, and run the tests after 2.1.
  - Check:
    - JVM tests pass: a store of phase 3 loads with the defaults, each field survives `update` and a new read, a profile text that does not parse drops that profile only, and `removePackage` keeps the profile.
    - JVM tests pass for `atrio.set profile:<package>=<text>` and `=null`.
- [ ] 2.3 `logic` Needs: none. Writes: `M/profiles/GameAssistantImport.kt`, `T/profiles/GameAssistantImportTest.kt`.
  - Write the parse and the merge of the design section "Import from Game Assistant", with the root call as a function value. The routes of the read and the empty step come from task 1.3: write both routes of the design table behind one interface, and pick the route by a parameter.
  - Check:
    - JVM tests pass for rows with null columns, a value that its function does not take, a package that already has a profile, an empty table, a failed read, and a failed empty step.
- [ ] 2.4 `logic` Needs: 2.1. Writes: `M/profiles/ProfileEditorModel.kt`, `M/profiles/ProfileSummary.kt`, `T/profiles/**`, `R/values/strings_profiles.xml`, `R/values-it/strings_profiles.xml`.
  - Write the model of the editor of the design section "Editor", the summary of the section "Session panel", and the strings of the section "Strings".
  - Check:
    - JVM tests pass for the start values with and without a profile, the fan speed row that shows only with the custom fan mode, the save that is disabled with every row on "Do not change", and the moves of the focus.
    - JVM tests pass for the summary in English and Italian, with one value, six values, and the fan speed.

## 3. Design and surfaces

- [ ] 3.1 `UI` Needs: none. Writes: `docs/design/mock.html`, `docs/design/screens/**`, `docs/design/README.md`.
  - Draw two variants of the editor in the Overlay, in place of the session panel, over the game background of the Overlay screen: one with one row per value and the value on the right, as in the Device Panel; one with the label above the value. Draw the section "App profiles" of the Device Page with a list and with the editor open. Draw the session panel with the summary of a profile and the row "Edit profile", with the glyph `Sliders`.
  - Render each to `docs/design/screens/7-profile-<n>.png` with `google-chrome --headless`. The owner picks the variant in the main session.
  - Then write the sizes of the picked variant and the glyph `Sliders` in `docs/design/README.md`.
  - Check: each render fits 1920 x 1080 with the performance bar, and the README holds the sizes of the picked variant.
- [ ] 3.2 `UI` Needs: 2.4, 3.1. Writes: `M/profiles/ProfileEditor.kt`, `M/design/Glyphs.kt`, `T/profiles/**`, `D/profiles/**`, `app/src/debug/AndroidManifest.xml`.
  - Build the editor composable of the picked variant, and a debug gallery activity that shows it with a profile, with no profile, and with the custom fan mode.
  - Check:
    - `./gw :app:testDebugUnitTest :app:assembleDebug` passes, and the import test passes.
    - On the device, a screenshot of the gallery matches the README sizes within 2 px.

## 4. Wiring

- [ ] 4.1 `logic` Needs: 1.3, 2.1, 2.2, 2.3. Writes: `M/*.kt`, `T/*.kt`, `T/ImportTableTest.kt`.
  - Wire `ProfileDriver` of the design section "Driver" in the Overlay service, `ProcessWide.returnPending`, and the import of the section "Import from Game Assistant". Add `profiles` to the import table.
  - Check:
    - JVM tests pass for the driver with a fake front, a fake store and a fake root: each input of the section "Driver", a failed write, and a restart with an active state.
    - On the device, a profile of the stand-in game with the High Performance mode and the Sport fan mode applies within 2 s after the stand-in game is in front, and the values of before return within 2 s after a short Home press.
    - On the device, the Device Page opened from the Overlay keeps the profile, and the values of before return after a Home press on the Device Page.
    - On the device, after screen off, screen on and unlock, the values of the profile hold within 5 s.
    - On the device, a restart of Atrio with a profile active (the four steps of `CLAUDE.md`) and a Home press give the values of before.
    - On the device, the import of a copy of the Game Assistant table with one row for the stand-in game makes its profile and empties the table. The script puts the original `configs.db` back.
- [ ] 4.2 `UI` Needs: 3.2, 4.1. Writes: `M/*.kt`, `T/*.kt`, `M/overlay/**`, `T/overlay/**`, `R/values/strings_overlay.xml`, `R/values-it/strings_overlay.xml`.
  - Wire the session panel of the design section "Session panel": the summary, the row "Edit profile", and the editor in place of the panel.
  - Check:
    - JVM tests pass for the rows, the focus after back from the editor, and L1 and R1 with the editor open.
    - On the device, the editor opens over the stand-in game, a save of the High Performance mode applies it, and B shows the session panel with the summary.
- [ ] 4.3 `UI` Needs: 3.2, 4.1. Writes: `M/devicepage/**`, `T/devicepage/**`, `M/home/**`, `T/home/**`, `M/library/**`, `T/library/**`, `M/Hub.kt`, `R/values/strings_devicepage.xml`, `R/values-it/strings_devicepage.xml`, `R/values/strings_home.xml`, `R/values-it/strings_home.xml`, `R/values/strings_library.xml`, `R/values-it/strings_library.xml`.
  - Wire the Hub of the design section "Hub": the row "App profile" in both options panels, the section "App profiles" of the Device Page, and the editor in the content side of the page.
  - Check:
    - JVM tests pass for the rows of both options panels, the list of the section in the order of the names, a profile of an app that is not installed, and the empty text.
    - On the device, "App profile" on a Library app opens the editor of that app, and a save shows the profile in the section.

## 5. Integration

- [ ] 5.1 `logic` Needs: 4.1, 4.2, 4.3. Writes: `README.md`, `GLOSSARY.md`.
  - Describe App Profiles in `README.md`: what a profile holds, when it applies, the three ways to the editor, the import from Game Assistant, the store fields, and the rollback.
  - Check: the README names each new store field and the rollback of the design section "Migration Plan".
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
  - Owner session: the owner makes a profile for a real game from the Overlay, plays, goes home, edits the profile from the Library, and looks at the section of the Device Page.
  - Check: `verification.md` holds what the owner saw for each step.

## Workflow follow-up

- Archive the change with `openspec archive add-app-profiles` after the owner session and the drift check, then make the release build the build of the owner.
