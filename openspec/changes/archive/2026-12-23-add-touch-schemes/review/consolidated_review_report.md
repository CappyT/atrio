# Spec review of add-touch-schemes

Date: 2026-12-22. Three fresh reviewers read the change: design, codebase details and implementation readiness. The stages for scope, comprehension, structure and style did not run. The owner was away, so the main session took each decision, and the design section "Owner decisions taken by default" lists the ones that the owner can change.

Each finding below is fixed in the change files.

| # | Priority | Finding | Reviewer | Fix |
|---|---|---|---|---|
| 1 | Blocker | An absent `atrioOn` turned a built-in scheme off | design, readiness | "Text form": absent is true. A built-in scheme keeps the switch |
| 2 | Blocker | The last empty scheme had no binder at the switch to Game Assistant and at `detach` | all | "Driver": `release()` is one ordered step |
| 3 | Blocker | The settings page cannot reach the switch: the import rule allows only `Hub` | readiness | "Game Assistant": `Hub` exposes the state and the switch |
| 4 | Major | Handheld Settings also sends schemes in its mouse mode | design, codebase | "Driver": the driver follows the key |
| 5 | Major | The scheme stayed active on the lock screen | design | "Driver": locked gives the empty scheme |
| 6 | Major | A front that is not known left an old scheme in the Hub | design | "Driver": the empty scheme, and `releaseAtStart` |
| 7 | Major | A failed send was not tried again with the Overlay open | design | "Driver": three retries and a message |
| 8 | Major | The state of Game Assistant could be stale | design, readiness | "Game Assistant": the triggers of a read |
| 9 | Major | A held input could keep its touch at a change of scheme | design | "Driver": code 7, and device check 8 |
| 10 | Major | Portrait had no defined places | design, readiness | Non-goal, with a message |
| 11 | Major | One B press or the screen off lost the work | design | The work stays in memory for each app |
| 12 | Major | The fallback does not hold A, B, X and Y | codebase | `docs/device/touch-schemes.md`, and device check 2 |
| 13 | Major | A JSON null differs between Android and the test library | codebase | "Text form": `isNull` |
| 14 | Major | The type table was not complete | codebase | `docs/device/touch-schemes.md` |
| 15 | Major | Editor: duplicate inputs, steps, late rows and the state after each action were open | readiness | "Editor model": the action table |
| 16 | Major | No strings, no marker sizes | readiness | "Strings", "Overlay" |
| 17 | Major | Tasks with no check, no way to store a scheme from a script | readiness | `tasks.md`, "Text form" |
| 18 | Nit | Range of the turbo tap, size limit, "lossless", match flag, existing code | codebase | Fixed in place |
