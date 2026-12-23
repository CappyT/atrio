Status: resolved

# Consolidated review report: add-app-profiles

Review mode of the spec review, before implementation. Stage reports: `catalyst_report.md` and `zoom_out_report.md` (stage 5), `comprehension_report.md` (stage 6), `critic_report.md` and `structural_style_report.md` (stage 7), `implementation_readiness_report.md` (tasks). Every reviewer completed. Stage 8 was folded into the rework below, because task 1.1 changed the scope (no import).

## Owner decisions

- The controller style stays in profiles. Task 1.2 measures what an app sees at a style change, and the owner checks a real emulator in the owner session.
- The import from Game Assistant was conditional on rows in its table. Task 1.1 measured 0 rows and no write of a profile value by Game Assistant, so the import is dropped.

## Findings and resolution

| Id | Finding | Sources | Resolution |
|---|---|---|---|
| C1 | A performance write makes System UI rewrite the fan mode; "write only what differs" ends the fan wrong | de-B1, ir-M5 | Fixed: the driver reads again before each write and waits 300 ms after a performance write |
| C2 | A fan speed outside the table throws in `command`, and the saved state replays the crash | de-B2 | Fixed: the driver snaps a read value to the table or drops it; a write never throws out of the driver; writes go through `FunctionControl.write` |
| C3 | Back from the Device Page releases and applies again | de-B3, de-M5, co-1, zo-3 | Fixed: "live return" is a `StateFlow` of `PendingReturn`, true until an app is in front again; it is an input of the rule |
| C4 | The same-front row ends a temporary change of the owner | ic-1, zo-5, st-2, de-M1 | Fixed: the row writes nothing; only an editor save writes the profile again; a second activity of the app is no event |
| C5 | Import table: `profiles` importing `overlay`, `store` holding `profiles` types | zo-1, ir-B1, ir-B2, st-5 | Fixed: `ProfileFront` of `profiles`; the store keeps codec text; `profiles` imports no `device` |
| C6 | No path for a failed write with the Overlay closed; raw commands skip the checks | zo-2, de-M2, ir-M8 | Fixed: the driver owns a `DeviceFunctions` and shows failed writes in the `MessageTimer` of the service |
| C7 | The refresh rate function is a factory | de-M10, ir-M4 | Fixed: the driver builds its functions with the highest rate; `profiles` holds plain `Int` values |
| C8 | `before` breaks the profile validity rules | de-M4, co-7, ir-N6 | Fixed: the state has its own codec form with no validity rule |
| C9 | Store: `apply()` is asynchronous; a rollback erases the profiles | zo-9, de-M3, ir-M9 | Fixed: `updateNow` with `commit()`; the Migration Plan states the loss |
| C10 | A service stop with a profile active leaves an old `before` | co-5, de-M6 | Fixed: `Stop` releases in a scope that outlives the service; spec scenario added |
| C11 | The import: large, no backup, wrong routes, force-stop side effects, 4000-byte output | zo-6, ic-4, de-M7, de-M8, st-7, ir-B4, ir-M1, ir-M2, co-4 | Resolved by the measurement: the import is dropped |
| C12 | The fallback for Game Assistant writes has no trigger | zo-7, de-M9, ic-2 | Resolved by the measurement: Game Assistant writes no profile value |
| C13 | The style write replaces the controller device | zo-4, ir-M3 | Owner decision; task 1.2 measures; risk recorded |
| C14 | `Front` undefined; table order; Q = P on removal | co-2, co-3, co-9, st-3, st-4, zo-10, de-N1 | Fixed: `ProfileFront` and `ProfileEvent` defined; first match wins; `Edited` rows cover a removal |
| C15 | Wrong keys in the checks; absent keys | ir-B3, de-N5 | Fixed: the section "Checks" lists every key that a write touches, with `settings delete` for an absent key; risk recorded |
| C16 | No "High" text; strings in JVM tests | ir-M6 | Fixed: the summary uses "Maximum" (`hub_performance_high`) and takes a text function |
| C17 | No way to open the Device Page on a section with an editor | ir-M7 | Fixed: `Page.Device` takes a start; glyph `Sliders`; Library order |
| C18 | Fan speed as a 22-choice segment | de-N4 | Fixed: a slider, as in the Device Page |
| C19 | Alternatives missing | st-1, de-M11 | Fixed: `Rejected:` lines for base values, the same-front write, the driver place, raw commands, separate editors |
| C20 | A brief foreign activity releases and applies again | ic-3 | Declined: a release within 2 s is the spec; the cost is a few writes |
| C21 | "the Hub" for the driver; "as the levels do"; names and long sentences | st-6, de-N2, st nits | Fixed in the rewrite |
| C22 | Task Writes overlaps, check folders, probe name, key codes | ir nits | Fixed in `tasks.md` |
| C23 | Proposal "five values" | zo, st, de | Fixed |

Every Blocker and Major is fixed, resolved by the measurement of task 1.1, or decided by the owner. `openspec validate add-app-profiles --strict` passes.

## Re-audit

One round, `egm-design`, on the reworked `design.md` and `tasks.md`. C1 to C5, C7 to C12, C14 to C17, C21 and C23 fixed or resolved. Open items and new findings, all fixed:

- C6 and N5 (Major): the driver had no constructor and no failure route. Fix: `ProfileDriver(store, functions, scope)`, `ProcessWide.profileDriver(context)`, `attach(fronts, say)`; a `WriteResult.Failed` or a throw calls `say` with `failedWriteText`.
- C13 and N1 (Major): the style was fifth in the write order. Fix: `ProfileValue.writeOrder` puts `ControllerStyle` first.
- N2 (Major): a first apply with only the performance mode left the fan where System UI put it. Fix: the target of a first apply is `device` with the values of P over it.
- N3 (Major): a profile edited from the Device Page during a live return never applied. Fix: `Edited` carries the live flag; with active P and the Hub in front during a live return, it applies at once.
- N4 (Major): the front and the live flag raced as two flows. Fix: the service builds each `Front` event on its main thread from one front and one live value, and clears the flag after the event of an App front.
- C19 and N6 (Major): the rejection of base values gave no trade-off; no security risk. Fix: the trade-off is stated; a risk line says that only closed-table `Int` values reach the shell.
- N7 (Major): task 4.2 had no way to the package in front. Fix: `ProfileDriver.front`, and `M/OverlayService.kt` in the Writes of 4.2.
- Nit: the header of `tasks.md` said a key from the node takes the style layout; it does not.

Each stage had its one re-audit. Every Blocker and Major is fixed, resolved by a measurement, or decided by the owner.
