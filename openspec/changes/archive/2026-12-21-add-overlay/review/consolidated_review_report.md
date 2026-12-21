Status: resolved

# Consolidated review report: add-overlay

Review mode of the spec review, before implementation. Stages: 5 zoom out (`zoom_out_report.md`), 6 comprehension (`comprehension_report.md`), 7 critic (`critic_report.md`), 8 intermediate zoom out (`intermediate_zoom_out_report.md`), implementation stage on `tasks.md` (`implementation_readiness_report.md`). Every reviewer completed. No reviewer failed.

Category: PROPOSE FIX (valid, fix), CONTEST (wrong, with evidence), ESCALATE (needs the user), DECLINE (Nit, recorded).

## Blockers

| Id | Finding | Sources | Category |
|---|---|---|---|
| C1 | No `Rejected:` alternatives for the main decisions | de-B1, st-B1, zo-6, iz-5 | PROPOSE FIX: add them for the Home trigger, the window type, the app in front, the recording, one process, the readings client |
| C2 | The Device Panel has no parameter for the focus flag, the Overlay legend and a focus reset; "no change to the panel" is false | de-M4, cd-B2, iz-2, sy-N15 | ESCALATE: changes a design goal |
| C3 | No process store: a second `HubStore` never sees the switch and its write clears the file | zo-4, de-M3, cd-B3, iz-3 | PROPOSE FIX: `ProcessWide.store`, used by `Hub` and `OverlayService` |
| C4 | 1.3 Check needs `game-assistant.md`, not in its Writes; steps and Checks of 1.2 and 1.3 do not match | ir-B1, cd-B4, ir-M3, ir-M4, cd-M1 | PROPOSE FIX: each measurement task names its items; Writes complete |
| C5 | The 4.1 Check sends A on the resume row, which closes the Overlay | cd-B1, sy2-B1 | PROPOSE FIX: a key sequence that keeps the Overlay open |
| C6 | An Overlay entry in the gallery of `D/design` breaks the import test | ir-B2 | PROPOSE FIX: `D/overlay/OverlayGalleryActivity.kt` in the debug manifest |

## Majors

| Id | Finding | Sources | Category |
|---|---|---|---|
| C7 | The takeover of the vendor protection is the expected case; `HomePress` reads a key that the takeover sets to 0; no undo on service loss or rollback | zo-1, ic-3, de-M7, iz-1, st-M6, ir-M5, co-4 | ESCALATE: changes the design decision that the owner made ("respect the setting") in its mechanism |
| C8 | The 1 Hz poll shares the slot of client `root` with the Device Function writes | zo-2, ic-1, de-M8, iz-4, cd-N5 | ESCALATE: a third client changes ADR 0001 |
| C9 | `BarReadings` duplicates `DeviceReadings` | zo-3, ic-7, iz-3 | PROPOSE FIX: the bar readings go into `DeviceReadings` behind `setBarReadings(on)` |
| C10 | Failed writes and tile results from the Overlay go nowhere visible; a second message mechanism | zo-5, de-M11, cd-M5, cd-M12 | PROPOSE FIX: `OverlayHost` collects them while open; the message window uses `MessageTimer`; `capture` exposes events |
| C11 | `FrontApp` takes Atrio's own activities as the app in front | zo-n6, de-M5 | PROPOSE FIX |
| C12 | `HomePress` rows overlap; a down older than the filter limit desyncs it | de-M6, st-M4, ic-2 | PROPOSE FIX: first matching row wins, exclusive conditions, stale down passes |
| C13 | "Turn on" does nothing when the entry is listed but unbound; "On" must mean bound | de-M9 | PROPOSE FIX |
| C14 | No trigger shows the bar again after unlock | de-M10, iz-n8 | PROPOSE FIX: screen off hides, user present shows |
| C15 | No failure detection for the screenshot; the message window can be in the image | de-M12, st-M9, de-N5 | PROPOSE FIX |
| C16 | Silent recordings for apps that block playback capture | de-M13 | PROPOSE FIX: a risk entry, no warning |
| C17 | Game Assistant windows may sit over the Device Panel | de-M14 | PROPOSE FIX: add to 1.2 |
| C18 | The goal "no window while closed" conflicts with the message window | st-M3 | PROPOSE FIX: narrow the goal |
| C19 | The recording fallback breaks the spec "no system dialog" with no delta plan | st-M2 | PROPOSE FIX: 1.4 writes the delta when the dialog stays |
| C20 | Risks miss key privacy, silent capture, window events, an unfinished recording, the service permission | st-M5, de-N6, de-N10 | PROPOSE FIX |
| C21 | The power risk names a check that does not measure it; "five file reads" | zo-n4, st-M7, sy-M8, co-n12 | PROPOSE FIX |
| C22 | Package of the recording service differs between proposal and design | zo-n3, st-M8, de-N8 | PROPOSE FIX: `capture`; fix the proposal |
| C23 | Manifest declarations not listed | st-M10 | CONTEST: `proposal.md` lists them and the wiring task owns the manifest (design "Packages"). The service permission goes into C20 |
| C24 | The firmware skips `am force-stop` for Atrio once its service is on: restart checks pass without a restart | iz-6 | PROPOSE FIX: a check restarts the Hub with `kill` through the Root Helper; 1.3 measures it; `CLAUDE.md` rule |
| C25 | Key latency of the filter on game keys is not measured; does the gamepad carry `SOURCE_KEYBOARD` | de-M2, ic-2 | PROPOSE FIX: add to 1.1 |
| C26 | Scripts cannot exercise the driver route with `input keyevent` | de-M1, ir-M2, cd-M7 | PROPOSE FIX: 1.1 measures `input` and `sendevent` into the Home node; checks use the route that reaches the filter, else the owner session |
| C27 | Comprehension gaps: Root Helper, Controller Driver, `PanelHost`, Game Assistant, glossary terms | co-2, co-3, co-5, co-7, co-n16 | CONTEST: the design delegates its base on purpose (Context, first bullets) to the phase 1 and 2 designs, `GLOSSARY.md` and `docs/device/`. A human reader of the change has them. Stage 8 agrees |
| C28 | Point count "three" against seven rows; the rebind measurement in no table | co-1, st-M1, sy-M7, zo-n2, de-N1 | PROPOSE FIX |
| C29 | "the app" means two things; "app in front" excludes the Hub but `FrontApp` tracks it | co-6, sy-M11 | PROPOSE FIX |
| C30 | Terms: "bar over apps" for the bar and the switch; "Home protection"; client names; action names against letters | sy-M1..M4, st-N4, st-N5, co-n10 | PROPOSE FIX: action names from `Action`, letters once |
| C31 | "All settings" labels the Device Page | sy-M5 | CONTEST: phase 2 uses `panel_legend_page` "All settings" / "Tutte le impostazioni" on the Device Panel (`strings_panel.xml`); the Overlay reuses that string |
| C32 | Unmeasured facts written as facts (400 ms, firmware skip) | sy-M9 | PROPOSE FIX: mark them |
| C33 | Long sentences | zo-style, sy-M10, st-N10, sy2-M1 | PROPOSE FIX |
| C34 | Stand-in game constraints: plain Views, exported, launcher entry, motion events, tone usage, a Frontend-style start | ir-M1, cd-M2, cd-M3, ir-M3, cd-M4 | PROPOSE FIX |
| C35 | Stop during `Starting` has no rule | ir-M6 | PROPOSE FIX |
| C36 | Record state input type for 2.3 and 3.3 | ir-M7 | PROPOSE FIX: `recordingSince: Long?`; `overlay` no longer imports `capture` |
| C37 | Record mark colour and session glyphs undecided; reuse `ListPanel` | ir-M8, cd-M8 | PROPOSE FIX: 3.1 records the colour; glyphs `Play`, `Camera` (new), record mark, `Close`; session panel is a `ListPanel` |
| C38 | Setup check restores only the list | ir-M9 | PROPOSE FIX |
| C39 | No method to prove the tone in the file | ir-M10 | PROPOSE FIX: decode the audio track and check the energy at 1 kHz |
| C40 | Controller Driver binder only in the git-ignored decompile; AIDL off | ir-M11, cd-M13 | PROPOSE FIX: 1.1 records descriptor and codes in `input.md`; raw `Binder.transact`, no AIDL |
| C41 | Routing table names keys, not actions | cd-M6 | PROPOSE FIX |
| C42 | No `VendorKeys` constant for the vendor protection | cd-M9 | PROPOSE FIX: task 2.5 |
| C43 | No debug option for the new store fields; restart of the process | cd-M10 | PROPOSE FIX |
| C44 | Store round trip test tool | cd-M11 | PROPOSE FIX: a fake in `T/store` |
| C45 | Task style: "whole surface", tolerances, owner choice place, contradicting Check, missing cleanup, import test wording | sy2-M3..M9 | PROPOSE FIX |
| C46 | Recording shows the Overlay when stopped from it | ic-4 | ESCALATE: owner-visible |

## Nits

| Id | Finding | Category |
|---|---|---|
| C47 | Strings table in the design | DECLINE: texts are decisions of the owner; phase 2 kept them in the design too. Duplicates of `panel_legend_*` are removed (PROPOSE FIX) |
| C48 | Message 3 s against the 2 s rule | PROPOSE FIX: the warning shows for 2 s |
| C49 | `pidof` race | PROPOSE FIX: 300 ms wait |
| C50 | Root `screencap` file owner and MediaStore | PROPOSE FIX: the fallback writes through the app |
| C51 | Bar 8 dp against README 14 dp | PROPOSE FIX: 3.1 decides and replaces the README row |
| C52 | Frame counter against `game-assistant.md:53` | PROPOSE FIX: the doc line becomes a question; the design wins |
| C53 | `/proc/stat` fallback probably empty | PROPOSE FIX: the fallback is "hidden" |
| C54 | ic-5, ic-6, ic-8 (takeScreenshot API, per-layer counter, kill -9) | DECLINE: routes are measured first (stage 8) |
| C55 | Path form `R/xml`, flags column, "gains two", `Chip`, `homeProtection` type, "storage full", "returns" | PROPOSE FIX |
| C56 | Other implementation Nits (string file, README row, rebind owner, 5.3 bounds, memory default) | PROPOSE FIX |

## Traceability

Each source id above maps to its stage report: `zo-*`, `ic-*` to stage 5; `co-*` to stage 6; `de-*`, `st-*`, `sy-*` to stage 7; `iz-*` to stage 8; `ir-*`, `cd-*`, `sy2-*` to the implementation stage.

## Resolution

Owner decisions on the ESCALATE items (2026-12-19):

- C2: the Device Panel gains `inFocus`, `legend` and `focusKey`, with defaults that keep phase 2 as it is. Design "Overlay layout and focus", new task 3.4.
- C7: Atrio takes the Home protection over from the vendor key. Design "Home protection", setup step, Migration Plan; `home-screen` and `hub-settings` deltas; proposal.
- C8: a third Root Helper client `readRoot` runs the readings. Design "Readings of the bar" and "Packages"; task 2.1 updates ADR 0001; 1.3 measures three calls at once, fallback `commandRoot`.
- C46: the recorder pauses while the Overlay is open. Design "Recording in `capture`"; new requirement "No Overlay in a recording" in `session-actions`; tasks 2.4 and 4.2.

Fixes applied (PROPOSE FIX):

- C1: `Rejected:` paragraphs for the Home protection, the trigger, the process, the app in front, the window type, the recording and the readings client.
- C3: design "Store of the process"; tasks 2.5 and 4.1.
- C4: tasks 1.1 to 1.3 name each measured item, and their Writes cover their Checks.
- C5: the 4.1 Check sends down, R1, down, right with the Overlay open.
- C6: the Overlay gallery is `D/overlay/OverlayGalleryActivity.kt` (task 3.3).
- C9: `DeviceReadings.setBarReadings(on)` replaces `BarReadings`.
- C10: `OverlayHost` collects failed writes and tile messages while open; the message window shows a `MessageTimer`; `Recorder.events`.
- C11, C12, C13, C14, C15, C17, C18, C19, C20, C21, C22, C24, C25, C26, C28, C29, C30, C32, C33: design sections "Terms", "Measurements before the wiring", "Home key", "App in front", "Windows", "Session actions", "Setup step", "Risks", proposal.
- C16: risk entry for apps that forbid the capture of their sound.
- C34 to C45, C56: tasks.md (stand-in constraints, record time as `Long?`, glyphs and colour in 3.1, setup check end state, tone check, binder by `Binder.transact`, action names, `VendorKeys.HomeProtection`, `atrio.set` fields, store fake, task style).
- C47: duplicate legend strings removed; the table stays.
- C48 to C53, C55: the warning shows 2 s; `sleep 0.3` before `pidof`; `takeScreenshot` saved by Atrio; bar place from 3.1; the frame line of `game-assistant.md` becomes the design rule (task 1.3); CPU fallback is "hidden"; path and naming Nits.

Contested (CONTEST, with evidence):

- C23: the proposal lists the manifest entries, and the design gives the manifest to the wiring task. The service permission is now in the design.
- C27: the design delegates its base to the phase 1 and 2 designs, `GLOSSARY.md` and `docs/device/` (section "Context"). Stage 8 agrees.
- C31: phase 2 labels the Device Page "All settings" in `panel_legend_page`; the Overlay reuses it.

Declined (DECLINE): C54 (ic-5 partly applied through `takeScreenshot`; ic-6 and ic-8 wait for the measurements).

## Re-audit of design.md

One round, `egm-design`. Each consolidated finding is fixed or contested with accepted evidence. Two new findings, both fixed:

- N1 Blocker: the handover ran only at the start of the process, before the step that enables the service, so the first start gave the vendor key back at once. Fix: `HomeHandover` runs in `onServiceConnected` (take), while connected (watch with `VendorSettings.observeInt`) and in `onUnbind` (give back). The start step covers only a process that died without `onUnbind`. Design "Home protection", "Overlay service", "Setup step", "Risks"; `home-screen` delta; tasks 2.5 and 4.1.
- N2 Major: the bar needs the power, which only `setFunctionReadings` read. Fix: `setBarReadings` reads temperature and power on its own 1 s loop; the fan speed stays under `setFunctionReadings`. Task 2.1 test.
- Nit: the proposal said "three points"; it now says ten.

## Re-audit of tasks.md

One round, `egm-implementation-readiness`. C5, C6, C34, C35, C37 to C45 and C56 fixed. Open items and new findings, all fixed:

- C4 rest: the Checks of 1.2 and 1.3 accept `not needed:` with the design section, or what blocks the item. The window item of `framework.md` names the stand-in game, not the emulators of the owner.
- C36 and new 5 (Major): the Overlay gets `recordedMillis: Long?`, the milliseconds of recorded frames, updated each second.
- New 1 (Blocker): `RootFolders` lives in `M/root/LimitScript.kt`; task 2.1 writes that file.
- New 2 (Blocker): task 1.3 writes the debug manifest and resources for the probe permissions, the projection service and `canTakeScreenshot`.
- New 3 (Major): `HomeHandover` moves to `device`, which may import `root`; the store comes in as function values.
- New 4 (Major): the `atrio.set` keys `readings_over_apps`, `home_protection` (with `null`) and `overlay_setup_done` move to task 4.1.
- New 6 (Major): no `SessionActions` file; task 4.2 wires the session actions in `OverlayService`.

Each stage had its one re-audit. Every Blocker and Major is fixed, contested with evidence, or decided by the owner.
