# Consolidated review report: add-home-hub

Goldfish review of the change before implementation. Each reviewer ran in a fresh context with the change files, the glossary, the ADRs and the device docs.

| Stage | Target | Reviewers | Report |
|---|---|---|---|
| 5 Initial zoom out | `design.md` | zoom-out, inventive-catalyst | `zoom_out_report.md` |
| 6 Comprehension | `design.md` alone | comprehension | `comprehension_report.md` |
| 7 Critic | `design.md` | design, structural, style | `critic_report.md` |
| 8 Intermediate zoom out | `design.md` after fixes | zoom-out | `intermediate_zoom_out_report.md` |
| Implementation, round 1 | `tasks.md` | implementation-readiness, codebase-details, style | `implementation_readiness_report.md` |
| Implementation, round 2 | `tasks.md` after fixes | implementation-readiness, codebase-details | this file, findings F17 to F24 |

The stage reports stay local: git keeps only this file.

## Findings

| Id | Priority | Finding | Sources |
|---|---|---|---|
| F1 | Blocker | Root Helper client: a timed-out call and the next call can cross (shared file names, a second command to a helper that still runs the first). No flag value, weak exit code rule | D1, C1 |
| F2 | Major | The client used a script-file transport for every call, before any measurement, against ADR 0001 | Z2, D2, S3 |
| F3 | Major | Device readings polled the Root Helper every 3 s for values that have change events, with no time limits | Z5, C2, D3, D4, I1 |
| F4 | Major | Home button after a start from the Library returned to the Library. Back on the home screen was undefined | D5, D6 |
| F5 | Major | A change of the vendor controller style can swap confirm and back | D7, K-M5 |
| F6 | Major | A live wallpaper kept drawing under the opaque landscape. "Translucent" was ambiguous | Z6, C3, D8 |
| F7 | Major | The 4.5 to 1 text contrast had no design. No fallback when the wallpaper gives no colours | D9, D10, C6, R-M6, R-M7 |
| F8 | Major | Icon source order: spec, design and design reference disagreed | Z3, D15, S4, M6 |
| F9 | Major | No `targetSdk`, no package visibility queries, no vibrate permission, no `minSdk` | D11, K-M1, R-M16 |
| F10 | Major | Compose in a debuggable build is slow: wrong build for the frame check and for daily use | D13 |
| F11 | Major | The landscape had no frame rate, no cache of static layers, no pass limit, no palette values | D14, C4, Z7, R-M8, K-M7 |
| F12 | Major | Later phases could not extend the design: one-step back path, key map bound to the activity | D18 |
| F13 | Major | The document did not stand alone: undefined terms, unnamed sources, no link to the phase plan | M1 to M7, S1, S2, S5 |
| F14 | Major | Home role setup: the reviewers proposed an adb step in place of the Root Helper | Z1 |
| F15 | Blocker | Tasks: no file paths, no owner for the shared files and the wiring, no dependency list, requirements with no task, checks that cannot run | R-B1 to R-B4, K-B1 to K-B3 |
| F16 | Major | Tasks: wrong order, undefined contracts, undecided values (settings keys, sounds, masks, veil, palettes) | R-M1 to R-M15, K-M2 to K-M18, Y-M1 to Y-M15 |
| F17 | Blocker | Round 2: the import table forbade a page to import `Hub`, which every page takes | round 2 B1 |
| F18 | Blocker | Round 2: no task could write both the theme and the manifest. The debug manifest had one writer | round 2 B2, B3 |
| F19 | Major | Round 2: the mesh reference cannot match at 0.001 (the mock rounds to 0.1, needs a DOM, JSON needs a parser) | round 2 M3, M4 |
| F20 | Major | Round 2: no task read the controller style key or the wallpaper colours. The stick fallback was never measured | round 2 M5, M6, M7 |
| F21 | Major | Round 2: the freshness rule hid event-driven readings after 6 s | round 2 M8 |
| F22 | Major | Round 2: the about row could not run the home role steps again. Checks named no command or no precondition | round 2 M9, M10, M2, M5 |
| F23 | Major | Round 2: README and integration checks ran on the wrong build or before the code existed | round 2 M1, M11 |
| F24 | Major | Round 2: spec and design disagreed on the focus after back from the Library | round 2 M12 |
| F25 | Nit | Style: long sentences, two meanings of "intent", "page" against "screen", terms that drift | Y, M8 to M18 |

## Resolution

| Id | Category | Resolution |
|---|---|---|
| F1 | Fixed | Inline transport with flag `"1"`. One call in flight. A stuck call blocks new calls with "busy" until it returns. Exit code after a marker. Spec `root-helper` gained the stuck-call and exit-code scenarios |
| F2 | Fixed | Script-file transport moved to phase 2, with the file-access measurement in task 2.1. The client refuses a command over the measured limit |
| F3 | Fixed | Receiver for battery, observer for the modes, one helper command per tick, skipped tick while a call runs. The read path is measured once in task 8.1, and the code has only the path that works |
| F4 | Fixed | Reset on every `HOME` intent. Back on the home screen is consumed. Both are spec scenarios |
| F5 | Fixed | Owner session records the codes per style (task 5.1). `device` reads the style key, and the key map and the legend follow it |
| F6 | Fixed | Transparent window background, no translucent attribute. The activity clears the show-wallpaper flag with the landscape |
| F7 | Fixed | Veil alpha function with text bands, Accent and Plate rules in HSL, mock values as fallback, JVM contrast tests |
| F8 | Fixed | One order everywhere: owner image, monochrome layer, icon pack, silhouette |
| F9 | Fixed | `minSdk` 33, `targetSdk` 33, queries and vibrate permission in the manifest of task 1.1 |
| F10 | Fixed | A `release` build type: not debuggable, minified, signed with the debug key |
| F11 | Fixed | Port of the mock generator with a reference file, time table for four palettes, cached static layers, clouds at 12 frames per second, 5 % janky frames as the limit. The owner approves the three new palettes |
| F12 | Fixed | A small page stack in place of one state value. The `input` package does not depend on the activity |
| F13 | Fixed | Context section links glossary, roadmap, ADR 0001 and device docs. Each decision names its rejected option |
| F14 | Contested | The owner decided on 2026-12-17 that Atrio gives itself its permissions through the Root Helper, with no manual setup. The decision stays. The fallback is now the system role dialog |
| F15 | Fixed | Tasks rewritten: path prefixes, a Writes list per task, group 1 and task 9.2 own the shared files, a Dependencies section, tasks for owner images and touch, a rule for scenarios that the device cannot produce |
| F16 | Fixed | Needs per task, at most three tasks at a time. The design now holds the contracts (`Hub`, `PageStack`, page composables) and the values (settings keys, sounds, mask rule, veil, palette times) |
| F17 | Fixed | Pages may import `Hub`, `Page` and `PageStack`. The test checks only `sh.cappyt.atrio.` imports and allows `R` and `BuildConfig` |
| F18 | Fixed | Task 1.1 writes the theme. Task 7.2 may write the debug manifest. The show-wallpaper flag is set in code |
| F19 | Fixed | The reference script runs the generator code between two markers of the mock, records unrounded points, and writes a plain text file |
| F20 | Fixed | Task 8.1 measures and reads the style key. Task 7.1 owns the wallpaper colours reader. The owner session of task 5.1 measures the stick fallback |
| F21 | Fixed | The age rule (10 s) covers only values that the timer reads |
| F22 | Fixed | `setup` has a second entry point for the about row. Debug log tags for input, feedback and setup. Checks name their commands and preconditions |
| F23 | Fixed | The README task moved to the integration group. The design names the build of each check |
| F24 | Fixed | Spec: after back from the Library the focus is where it was |
| F25 | Fixed in part | Design and tasks rewritten in short sentences, with "action" for input and "page" for the stack. Not audited again |

## Open items

- Not checked in this phase: the scenarios with a live wallpaper, unless the owner installs a live wallpaper app.
- Two owner sessions are part of the plan: the button capture (task 5.1) and the palette approval (task 7.2).
- No third review round ran. Round 2 findings were fixed and validated with `openspec validate --strict`, without a new goldfish pass.
