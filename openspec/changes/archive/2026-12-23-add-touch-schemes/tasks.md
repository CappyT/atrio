# Tasks

`design.md` holds every decision and value that a task needs. When something is not decided, stop and ask.

- The path prefixes, the commands and the rules for a device script are in `openspec/changes/add-app-profiles/tasks.md` and `CLAUDE.md`.
- Groups 1 to 4 run without the device. Group 5 needs it.

## 1. Logic

- [x] 1.1 Needs: none. Writes: `M/schemes/TouchScheme.kt`, `M/schemes/SchemeJson.kt`, `M/schemes/SchemeParcel.kt`, `T/schemes/**`, `T/ImportTableTest.kt`, `gradle/libs.versions.toml`, `app/build.gradle.kts`.
  - Write the model, the text form and the parcel form.
  - Check: JVM tests pass for a round trip of a scheme with each kind of element, the defaults of an absent field, `atrioOn` included, a byte order mark, a broken text, a null macro name, the clamp of a place, and the exact sequence of the parcel for a scheme with one stick and one key and for the empty scheme.
- [x] 1.2 Needs: 1.1. Writes: `M/schemes/SchemeEditorModel.kt`, `T/schemes/SchemeEditorModelTest.kt`.
  - Write the editor model.
  - Check: JVM tests pass for each page, each row, the free inputs, the limits of the sliders and of the place, each line of the action table, an input that two elements hold, the late built-in rows, and the save and remove effects.
- [x] 1.3 Needs: 1.1. Writes: `M/store/HubState.kt`, `M/store/HubStore.kt`, `M/SettingOption.kt`, `T/store/**`, `T/SettingOptionTest.kt`.
  - Add the field `schemes` and the debug setting.
  - Check: JVM tests pass for a write and a read of two schemes, and for the debug setting with a valid text, a broken text and `null`.

## 2. Driver

- [x] 2.1 Needs: 1.1, 1.3. Writes: `M/SchemeDriver.kt`, `T/SchemeDriverTest.kt`.
  - Check: JVM tests pass for each row of the table of the section "Driver", an equal state that sends nothing, a new binder, a failed call, the retries and their message, the end of the mouse mode, `release` before the switch, `releaseAtStart` and `detach`.
- [x] 2.2 Needs: 2.1. Writes: `M/ControllerClient.kt`, `M/GameAssistant.kt`, `M/BuiltInSchemes.kt`, `M/ProcessWide.kt`, `M/OverlayService.kt`, `M/HomeActivity.kt`, `M/Hub.kt`, `M/device/VendorValues.kt`, `app/src/main/AndroidManifest.xml`, `T/GameAssistantTest.kt`.
  - Check: JVM tests pass for the commands and the result of the switch, and the builds pass.

## 3. Surfaces

- [x] 3.1 Needs: 1.2. Writes: `M/schemes/SchemeMarkers.kt`, `M/schemes/SchemeEditorBinding.kt`, `M/profiles/ProfileEditor.kt`, `M/profiles/ProfileEditorBinding.kt`, `M/design/Glyphs.kt`, `T/schemes/**`, `D/profiles/**`, `R/values*/strings_schemes.xml`.
  - Check: JVM tests pass for the view of each page and for a tap on each kind of row, and the builds pass.
- [x] 3.2 Needs: 2.2, 3.1. Writes: `M/overlay/**`, `M/OverlayHost.kt`, `M/OverlayWindows.kt`, `T/overlay/**`, `D/overlay/**`.
  - Check: JVM tests pass for the new row, the open, each action with the editor open, and the focus after the close.
- [x] 3.3 Needs: 2.2. Writes: `M/settings/**`, `T/settings/**`, `R/values*/strings_settings.xml`.
  - Check: JVM tests pass for the row with each state and its action.

## 4. Integration

- [x] 4.1 Needs: 3.2, 3.3. Writes: `README.md`.
  - Check: the README names the editor, the switch of Game Assistant, the new store field and the rollback.
- [x] 4.2 Needs: 3.2, 3.3. Independent code review and its fixes.
  - Check: each accepted finding has a test that fails before the fix, and the JVM tests and the three builds pass.

## 5. Device

- [x] 5.1 Needs: 4.2. Writes: `D/probe/**`, `.scratch/checks/p5/**`.
  - Write the scripts for the checks of the design section "Device checks", ready to run.
- [x] 5.2 Needs: 5.1 and the device. Writes: `openspec/changes/add-touch-schemes/verification.md`, `docs/device/touch-schemes.md`.
  - Run each device check and the scenarios that the stand-in game can show. `verification.md` lists the ones that did not run.
- [x] 5.3 Needs: 5.2. Owner session: the owner makes a scheme for a real game, plays with it, and turns Game Assistant off.
