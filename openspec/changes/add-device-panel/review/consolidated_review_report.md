# Consolidated review report: add-device-panel

Review of `design.md` and `tasks.md` before implementation, 2026-12-18. Ten reviewers ran, each in a new context, and none failed. The stage reports are in this folder and git ignores them: `zoom_out_report.md`, `comprehension_report.md`, `critic_report.md`, `intermediate_zoom_out_report.md`, `implementation_readiness_report.md`.

| Stage | Target | Reviewers | Blocker | Major | Nit |
|---|---|---|---|---|---|
| 5 Zoom out | `design.md` | zoom-out, inventive catalyst | 0 | 7 | 7 |
| 6 Comprehension | `design.md` | comprehension | 0 | 13 | 15 |
| 7 Critic | `design.md` | design, structural, style | 0 | 29 | 37 |
| 8 Intermediate zoom out | `design.md` | zoom-out | 0 | 1 | 7 |
| Implementation readiness | `tasks.md` | implementation readiness, codebase details, style | 2 | 30 | 21 |

## Findings

The column "Sources" is the traceability to the stage reports.

### Design

| Id | Priority | Finding | Sources |
|---|---|---|---|
| D1 | Major | A running Command Tile holds the one slot of the Root Helper client for up to 30 s. Each Device Function write then fails after 5 s. The design states the limit as a fact of the helper, but the helper runs two calls at once. The risk is not listed. | zoom-1-2, inv-1-1, comp-1-2, design-1-2, struct-1-7, style-1-3, style-1-5, zoom-2-1 |
| D2 | Major | The rule for the value that a control shows contradicts itself. The sliders that write through the helper, two quick presses on a value row, and a held direction have no rule. | inv-1-3, comp-1-4, design-1-7, struct-1-1, style-1-4, zoom-2-2 |
| D3 | Major | No rule matches a stored value to a value of the table: `120.00001`, colours in lower case or with no alpha, a float, a key that is not set. A step from a value outside the table is not defined. | design-1-8, struct-1-3, struct-1-4, comp-1-14, comp-1-15, comp-1-16, comp-1-17, impl-1-5 |
| D4 | Major | The write of the performance property is not defined: its command, its place in the one command and its read. A join with `;` applies a write of several keys partly. | comp-1-3, design-1-9, style-1-10, comp-1-12 |
| D5 | Major | The owner and the lifetime of the Device Functions and of a tile run are not stated. A run ends when the activity is created again. `PanelHost` does not give the panel its data. | zoom-1-3, design-1-4, zoom-2-6, impl-1-7, code-1-7 |
| D6 | Major | The design does not name the phase 1 code that the new code reuses: `VendorSettings`, `VendorKeys`, `VendorModes`, the mode strings, `OptionRow`, `Switch`, `ListPanel`, `MenuPage`, the options logic of the home screen, the glyphs. | zoom-1-4, zoom-2-8, code-1-6, code-1-3 |
| D7 | Major | The brightness has a second write path with a manifest permission and a grant that runs once in a process and is never tried again. The grant contradicts "the Hub writes nothing when a surface opens". | zoom-1-5, design-1-10, comp-1-18, struct-1-10, impl-1-4 |
| D8 | Major | The Root Helper client gets three transports and a flag with one caller. The limit script has no file name, no exact reply form and no mark for an end by the limit. Its output has no bound before the binder. The reason for the constant folder path is false. | zoom-1-1, inv-1-2, design-1-5, design-1-16, design-1-17, struct-1-11, style-1-6, style-1-7, style-1-8, zoom-1-8, zoom-2-7, comp-1-11, comp-1-20, impl-1-3, code-1-4 |
| D9 | Major | The result messages of a Command Tile do not cover a run that did not start and a run that may still go on. | design-1-3 |
| D10 | Major | The activity consumes Enter, the arrow keys and Escape before a text field gets them, so the owner cannot type a command of several lines. | design-1-6 |
| D11 | Major | The Device Page changes the controller style with one press, but the key codes of each style are not measured. The sentence about the source of an event contradicts phase 1. A held direction can repeat after the input device changes. | design-1-11, zoom-2-4, style-1-9, design-1-12 |
| D12 | Major | The routing of Y contradicts itself. The options panel of the Library and the actions that the Device Panel does not use have no rule. | comp-1-6, struct-1-2, design-1-14 |
| D13 | Major | Gaps of the Device Page and the panel: the colour dots (values and gamepad use), the legend of the page, two focus rules of the specs, the feedback in the panel, the editor (back, focus after Save, glyph choice, the message that names what is missing). | struct-1-5, comp-1-5, struct-1-6, struct-1-14, struct-1-15, struct-1-16, comp-1-22, impl-1-10, impl-1-16, design-1-23 |
| D14 | Major | Most decisions record no rejected option: the panel as a layer, the read-value rule, the system keyboard, the store of the tiles, the power from current and voltage. | design-1-1, struct-1-8 |
| D15 | Major | Terms: "first value" has two meanings. "Screen", "tile", "panel" and "fan speed" each name several things. The Hub, Atrio and the type `Hub` are not told apart. "Shared package" and "base type" are not defined. `commands` cannot reach the glyphs of `design`. | style-1-1, style-1-2, comp-1-1, comp-1-7, comp-1-8, comp-1-9, comp-1-13, comp-1-26, impl-1-6, struct-1-9, struct-1-13 |
| D16 | Nit | The readings rule and the goal "no work" need a scope. `devicepage` imports `panel` for rows that have no name. ADR 0001 keeps the 250 byte rule. The rollback leaves out the grant, the vendor values and the script folder. The power text switches sign near zero. A fan change right after a performance change can be lost. The separation check cannot pass at the charge limit. The failure of `am start` through the helper has no rule. The store has no key table. Writing: long sentences, passive voice, history phrasing, repeated facts, vague words, two percent formats, the vendor spelling `atcion`, open questions with no point in time. | zoom-1-6, zoom-1-7, zoom-1-9, zoom-1-10, inv-1-4, zoom-2-3, zoom-2-5, comp-1-10, comp-1-19, comp-1-21, comp-1-23, comp-1-24, comp-1-25, comp-1-27, comp-1-28, design-1-13, design-1-15, design-1-18, design-1-19, design-1-20, design-1-21, design-1-22, struct-1-12, struct-1-17, struct-1-18, struct-1-19, struct-1-20, style-1-11 to style-1-23 |

### Tasks

| Id | Priority | Finding | Sources |
|---|---|---|---|
| T1 | Blocker | Task 1.1 removes the failure "too long", but four uses are outside its Writes: `M/setup/HomeSetup.kt`, `T/setup/HomeSetupTest.kt` and `strings_setup.xml` in both languages. | impl-1-1, code-1-1 |
| T2 | Blocker | The check of task 3.1 presses Y on the Library, where Y still hides the app in focus. The check fails and changes the store of the owner. | impl-1-2, code-1-2 |
| T3 | Major | The check of 1.1 names the exit code of `timeout`, which the design rejects. Its words do not match the design: no threshold, characters for bytes, one file for three, no tolerance. | impl-1-3, code-1-4, tstyle-1-1, tstyle-1-2 |
| T4 | Major | File owners: the manifest, the grant rule, the rule for the value after a slider change, the split of brightness and volume, `VendorValues.kt` against `DeviceReadings.kt`, `DeviceValuesTest.kt`. | impl-1-4, impl-1-5, code-1-6, tstyle-1-12 |
| T5 | Major | The store schema of the Command Tiles and the type of the glyph are not decided. | impl-1-6 |
| T6 | Major | Task 3.1 does not list the members of `PanelHost`, the owner of an action that the panel does not use, of the slide and of the legend fade, and the rule that puts `panel` in the import test. | impl-1-7, code-1-7, code-1-5 |
| T7 | Major | Needs: 4.3 checks through the panel and does not need 4.1. 5.2 runs before the fixes of 5.5. 5.3 and 5.6 write one file at the same time. The Writes of 5.5 is not a path list. | impl-1-8, impl-1-10, impl-1-12, code-1-8, code-1-9, code-1-10 |
| T8 | Major | Restores: a key that was not set, the start value of the charge limit, the Pinned Apps after the pin check. | impl-1-9, impl-1-11, code-1-16 |
| T9 | Major | Task 2.1 adds glyphs that exist in `design/Glyphs.kt`. Only power, network and rocket are new. | code-1-3 |
| T10 | Major | Check wording: several conditions in one sentence, several names for one thing, `deviceWrite` with no definition, the list of 4.2, the claim of 4.3, "back in the panel" of 4.4, the memory of 5.3, "no ignored review test" of 5.5, "under `tools/with-device`". | tstyle-1-3 to tstyle-1-11, code-1-12, impl-1-13, code-1-11 |
| T11 | Nit | Missing commands (the test APK build, the gallery start, the sound line). The change of `root-helper.md` in 1.1. The running state of the tile. The folders of the review tests. The rows of the owner session. The locale of the power text. The private "App info" start. The `CLAUDE.md` line that names `connectedDebugAndroidTest`. | impl-1-13 to impl-1-19, code-1-13 to code-1-17, tstyle-1-13 to tstyle-1-16 |

## Resolution

Status: resolved on 2026-12-18, before the re-audit of the task list. Categories: FIX (the files of the change now hold the fix), DECLINE (a Nit with no change). No finding was contested.

Owner decisions of 2026-12-18:

- D1: two clients of the Root Helper, one for the Command Tiles only. Rejected by the owner: one slot with the risk accepted, and rows that are off during a run.
- D7: the screen brightness goes through the Root Helper, as each other vendor setting. Task 1.2 measures that path first.
- D11: the controller style stays in the Device Page. The owner session of phase 1 (task 5.4 of `add-home-hub`) runs in one sitting with the owner session of this change, before the owner accepts it.

| Id | Category | Resolution |
|---|---|---|
| D1 | FIX | Design section "Root Helper clients": two clients in `ProcessWide`, each with one command at a time. New requirement "A run does not block the Device Functions" in the `command-tiles` spec. ADR 0001 states the two clients. The sentence about the helper limit is gone. |
| D2 | FIX | Design, "Read and show": a control shows the state flow. Each slider shows the place of a move during the move and the state flow 500 ms after it. A step starts from the value that waits. This keeps the simpler remedy of zoom-2-2 and adds no public pending value. |
| D3 | FIX | The table of the Device Functions has a column "Read" with the compare rule and the meaning of a setting that is not set. A step from a value outside the table selects the first value. |
| D4 | FIX | The command of the performance mode is written out, with `getprop` as its last statement. Settings join with `&&`. The table names the system property. A new risk covers a write that stops in the middle. |
| D5 | FIX | The class `Hub` owns `DeviceFunctions`. The runner and the store of the Command Tiles are one object in `ProcessWide` (zoom-2-6). The design lists each member of `PanelHost`. |
| D6 | FIX | New design section "Reuse of phase 1". |
| D7 | FIX | Owner decision. The brightness is a row of the Device Functions table. The permission, the grant and their risk are gone from the design and from the proposal. |
| D8 | FIX | The client has `run` and `runScript`, with no flag. The limit script has a file name, a reply form, the code `T` for an end by the limit and a cut to the last 4000 bytes. New requirement "Output of a command from a script file" in the `root-helper` spec. The constant folder stays as a parameter of the client (zoom-2-7). |
| D9 | FIX | Result table with four messages, and the new scenario "Root Helper is not available" in the `command-tiles` spec. One run is in flight at a time, so no run loses its limit in a wait. |
| D10 | FIX | Design, editor: with the text focus, each key event goes to the text field, and only the back action stays with the Hub. Task 4.3 checks a second line with `input keyevent 66`. |
| D11 | FIX | Owner decision. Design, "Controller style and key codes". The sentence about the source of an event follows phase 1. The activity resets the stick drivers when an input device goes away. |
| D12 | FIX | Design sections "Device Panel", "Library page" and "Home screen": the page takes Y while its options panel or move mode is active, and the Device Panel uses a named set of actions. |
| D13 | FIX | The colour values, the colour row as a control, the legend of the page and of the editor, the focus rules, the feedback in the panel, the glyph row, the three save messages, back in the editor. |
| D14 | FIX | A "Rejected" entry for the read-value rule, the brightness from the app, the confirm of a style change, `power_now`, one client, rows that are off, `timeout`, DataStore, the panel as a page, a keyboard of the Hub. |
| D15 | FIX | New list "Terms of this file" in the Context. The model of a tile keeps a glyph name, and `design` maps it. |
| D16 | FIX and DECLINE | Fixed: the goal and the readings rule, no import of `panel` in `devicepage`, ADR 0001, the rollback, the power text near zero (zoom-2-5), the risk of a lost fan change (zoom-2-3, no sequencer), the separation check, the failure rule of `am start`, the key table of the store, the note on the vendor spelling, the open questions. Declined: the copy of interaction rules that the specs do not hold (zoom-1-9), as in the phase 1 design. The names of the H3 sections (struct-1-17). |
| T1 | FIX | Task 1.1 writes the four `setup` paths. |
| T2 | FIX | Task 3.1 sends no Y on the Library, and its check says so. Task 4.4 checks Y there. |
| T3 | FIX | The check of 1.1 names the reply code `T`, counts bytes, names the three files and gives 7 s. |
| T4 | FIX | No task writes the manifest. 1.2 owns the brightness, `VendorValues.kt` and `DeviceValuesTest.kt`, and keeps each public name. 1.3 owns the volume and the readings. 3.1 owns the rule for when they run. |
| T5 | FIX | The design has the key table and the glyph name. |
| T6 | FIX | Task 3.1 lists its parts: `ProcessWide`, the import test rows, the layer, `PanelHost`, the text focus state. |
| T7 | FIX | 4.3 needs 4.1 and 4.2. The review (5.2) and its fixes (5.3) come before the verification (5.4), the frames (5.5) and the owner session (5.6), which run in sequence. 5.3 writes the files that the report names. |
| T8 | FIX | The header has the start value rule and the restore of the Pinned Apps and the Hidden Apps. The check of 1.2 changes a setting to "another" value. |
| T9 | FIX | Task 2.1 adds three glyphs and reuses the others. |
| T10 | FIX | Each check is a list with one condition for each line, with the words of the design. `-e deviceWrite 1` is defined in the header. |
| T11 | FIX | The header has the build, the gallery start, the feedback log and the key codes. 2.1 has the running state of the tile. 5.2 names the folders and the `@Ignore` rule. 5.6 names its scenarios. `CLAUDE.md` has one rule for instrumented tests. |

### Re-audit of the task list

One re-audit ran after the fixes: `egm-implementation-readiness` and `egm-codebase-details`, round 2, on `tasks.md`. No Blocker. Each Major is fixed.

| Finding of round 2 | Resolution |
|---|---|
| The folder parameter of `RootShell` breaks three callers outside the Writes of 1.1 | FIX. The folder is the last constructor parameter with the folder of the client `root` as its default. `run` gives `runScript` its limit, rounded up to whole seconds. |
| The JVM tests of 1.2 cannot fake the final class `VendorSettings` | FIX. `device` declares the interface `VendorSource`, `VendorSettings` implements it, and `DeviceFunctions` takes it. |
| Task 1.3 cannot let the readings run for a third page inside its Writes | FIX. That rule is in 3.1 only. 1.3 adds `setFunctionReadings(on)`. |
| The fade of the page legend has no mechanism and no owner on the Library | FIX. The class `Hub` exposes the state, and each page hides its legend: the home screen in 3.1, the Library in 4.4 with a check. |
| The shapes of three new glyphs, and the sizes of the colour row and of the running ring, are not decided | FIX. `docs/design/README.md` has the three shapes and the two sizes. Task 2.1 no longer writes that file. |
| Task 2.1 cannot write the strings of the gallery | FIX. Its Writes hold `strings_design.xml` in both languages. |
| The Device Page cannot reach the store of the Command Tiles | FIX. The class `Hub` exposes the Command Tile object to the pages (3.1). |
| Nits: the restore order after a performance change, the render against the section table, the charger, the Backdrop of the frame check, the sounds setting for the feedback log | FIX in the design section "Checks" and in the tasks. |

## Drift review before the archive

Run on 2026-12-18, after tasks 1.1 to 5.5. Two reviewers that did not write the documents or the code compared `design.md`, the eight spec files, `tasks.md`, `docs/design/README.md` and `README.md` with the code. 22 differences, none of the kind "missing". The two reports are in this folder and git ignores them.

| Kind | Count | Resolution |
|---|---|---|
| The document states the behaviour, and the code differs | 2 | Code fixed. A step on a value that the Hub cannot read wrote the first value of the order, for example fan mode Off: it writes nothing now (abdf532). A value row had 4 dp between an arrow and the value, where the design reference gives 8 dp (e64c775). |
| A design choice | 1 | Owner decision: the panel leaves back, the secondary action and the options action to its host. `PanelHost` lost the two functions that nothing called, and the design states the contract. |
| The code is right, and the document is stale or silent | 19 | Owner decision: align each document. The design has the rules of the codec and of the store for a damaged file, a refused glyph and a changed tile, the event of a removed tile, the live `Hub` that shows a message, the read rule of an on or off function, the measured brightness write, the length of the longest command, the probe and the zero limit of `runScript`, the containers of three controls, the name field that keeps 24 characters, the title of the remove question, two legend states, and the label "Maximum" of the third performance mode. `README.md` has the result in the row and the output in the editor, the pages of `atrio.panel`, and X on the Library plate. |

No divergence is open.
