# Code review report: add-home-hub

Two review agents that did not see the work read the specs and the code. Each wrote adversarial tests, in files named `*ReviewTest.kt` and `*ReviewDeviceTest.kt`. The main session gives each finding a decision. The design holds the rule behind each decision.

| Half | Packages | Reviewer | State |
|---|---|---|---|
| A | base package, `input`, `device`, `setup`, `feedback`, `backdrop` | opus, effort xhigh | Done |
| B | `store`, `apps`, `icons`, `design`, `home`, `library`, `settings` | opus, effort high | Done |

The package `root` had its own review during task 2.2.

## Half A

| Id | Severity | Finding | Decision |
|---|---|---|---|
| A1 | Major | The stick and hat drivers stop only at pause. When the window loses its focus with no pause, the release goes to the other window, and the driver repeats the move 8 times per second with sound and haptics. Seen on the device: 15 moves with the notification shade open and 24 after it closed. | Fix. A driver also stops when the window loses its focus. |
| A2 | Major | The four low-latency audio tracks live as long as the activity. With Atrio in the background they hold 4 of the 7 fast mixer slots of the device. Measured with `dumpsys media.audio_flinger`. | Fix. The Hub holds the tracks only while the activity is resumed. |
| A3 | Major | The page stack is not saved, and entry ids start at 0 in each new activity instance. The state holder restores the state of a dead entry under the same id. Seen on the device: after a recreation, the Library opens with the focus of the old entry. | Fix. The activity saves the stack with its ids, and the state of an entry is saved under its id. |
| A4 | Nit | An action that arrives between a page change and the first frame of the new page gets the default of its action. Seen only with two injected keys 7 to 24 ms apart. | Accept. The design states it. |
| A5 | Nit | The 10 s rule of the temperature is checked only at a read. When reads fail, a temperature of about 13 s stays on the screen. | Fix. A read that fails hides the value at once. |
| A6 | Nit | The stick and the hat have one driver each. Both held give 16 moves per second. | Fix. Each move passes one repeat limit. |
| A7 | Nit | `reset()` writes the stack twice. A reader on another thread can see an empty stack, and `top` throws. | Fix. The stack is one state value with one write per change. |
| A8 | Nit | Each activity instance builds its own Root Helper client, and the home role steps can run twice across a recreation. Inferred. | Fix. One client for the process, and the steps at start run once in a process. |
| A9 | Nit, debug | `atrio.set` keeps a space before a component, and accepts a component with no slash. | Fix. |
| A10 | Nit, debug | A restored activity applies the debug options again. `atrio.page=home` does nothing on a second start. A bad `atrio.time` throws. | Fix. Options come only from a new start intent, and a bad value is ignored. |
| A11 | Nit | The colours of the wallpaper are read twice on the main thread at each start. The store and one setting are read in `onCreate`. | Fix the read of the colours: once, off the main thread, shared. Accept the read of the store: the first frame needs the Pinned Apps. |
| A12 | Nit | The palette timer and the wallpaper listener run while the activity is visible, not only while it is resumed. | Accept. The Backdrop is on the screen in that state. The design now says so. |

Checked with no defect: observers and receivers exist only while a page with the readings row is in front; no frame and no CPU use in the background; a process kill with saved state gives the home screen with no crash; no activity leak after a recreation; the feedback of each outcome; the show-wallpaper flag in each mode; the palette at each minute; the home role steps.

Not checked by the reviewer: audio after a route change, the back gesture of the system, a live wallpaper, the physical buttons.

## Half B

| Id | Severity | Finding | Decision |
|---|---|---|---|
| B1 | Major | In move mode on the home screen, touch cannot move a plate: a tap on a plate does nothing, and the Move entry of the legend has no action. Seen on the device. | Fix. A tap on another plate moves the plate to that place. The Move entry stays a hint. |
| B2 | Major | A package that is disabled or not available for a moment runs the store cleanup, which deletes its pin, its place and its hidden level. An app on a storage that is not ready at boot loses its level. Proved by a JVM test. | Fix. The store removes entries only when the system reports a removed package. |
| B3 | Nit | In move mode the app name and its line stay visible, and the design said that they fade. | Accept the code. The design was wrong: the name tells which plate moves. |
| B4 | Nit | A rename into an activity that is hidden leaves the app in two levels. | Fix. The moved entry wins. |
| B5 | Nit | An owner image does not follow a renamed launch activity, and no code deletes the image of a removed app. | Fix. `apps` reports each rename and removal, and the Hub moves or deletes the image. |
| B6 | Nit | A fully transparent owner image is stored and gives no mask. The row shows no message and no way to remove the file. | Fix. `icons` refuses an image that gives no mask. |
| B7 | Nit | A resolve of the old pack that ends after a pack switch writes its mask into the cache. | Fix. A resolve that began before a clear does not write into the cache. |
| B8 | Nit | An icon on the screen is not resolved again after an app update or after the removal of the selected pack. Inferred. | Fix. The app list has a revision number, and the Hub resolves again when it changes. |
| B9 | Nit | The lists sort a name with an accent after "Z". | Fix. The lists use the collation of the system language. |
| B10 | Nit | While Atrio holds the home role, the about row still offers "Change", and a confirm plays its sound and changes nothing. | Fix. The row has no action then. |
| B11 | Nit | A stored key of the wrong type throws in the constructor of the `Hub`, so the home screen fails at each start. | Fix. Such a value counts as absent. |
| B12 | Nit | A refused start of the Device screen or of the app details page shows no message. Any refused start says "no longer installed", also for an app that is installed. | Fix. Two messages. |
| B13 | Nit | With touch only, "Remove image" is reachable only after the picker opens and closes. | Fix. A long press on a row puts the focus on it and does not confirm. |
| B14 | Nit | The options panel of the Library plate has one row and covers half of the plate in focus. Seen on the device. | Fix. No panel on the Library plate: X opens the settings, and the legend says "Settings". |
| B15 | Nit | The Italian texts say "Sfondo" for Backdrop, and the glossary lists "background" under Avoid. | Accept. The Avoid words are English, and "Sfondo" is the Italian word of the owner. The design now says so. |

Checked with no defect: the Library (focus after a pin and a hide, counts, plural forms, the empty state, legend against handler, the ellipsis of a long label); the home screen (focus after each change of the list, the panel, cancel and keep of a move, the empty dock); the settings (the last Hidden App, back in the menu and in the content, a pack that is removed); each English string has its Italian string, and no text is built from parts; odd icons (1 px, 4096 px, very wide, animated, transparent) and odd pack files (30000 items, a truncated file); a refused start writes no opened time; Atrio is in no list.

Not checked by the reviewer: an app on a storage that is not ready, a disabled app, the removal of a pack, an app update, a second icon pack, the picker flow, and the English layout on the device.

## Resolution

Each finding with the decision "Fix" is fixed, and no review test is ignored.

| Part | Commit | Evidence |
|---|---|---|
| Half A: A1 to A3, A5 to A11 | 9a7ab36 | A1: on the device, a held hat value gives no move after the notification shade takes the focus. A2: with Atrio in the background, `dumpsys media.audio_flinger` lists no track of Atrio, and the free fast slots go from `0xc0` to `0xfc`. A3: the recreation tests pass on the device. The other findings have JVM tests |
| Half B: B1, B2, B4 to B14 | a075f5a | B1: on the device, a tap moves a plate in move mode, and the order in the store changes. B13: a long press on a row moves the focus and opens no picker. B14: the Library plate shows "Impostazioni" for X, and X opens the settings. The other findings have JVM or instrumented tests |
| The Hub connects both halves (B5, B8) | 8f34f30 | An owner image follows a rename and is deleted with its app. An icon on the screen is resolved again when the app list changes |

After the fixes, on `main`: 520 JVM tests and 99 instrumented tests on the device, 0 failures. One measurement test is skipped by design.

No device evidence: A8 (one Root Helper client for the process) and A11 (the colours of the wallpaper off the main thread) are read in the code. B2 has a JVM test, and the scenario run of task 11.2 checks it on the device with a disabled app. B5 and B8 on a real app update are not checked.

