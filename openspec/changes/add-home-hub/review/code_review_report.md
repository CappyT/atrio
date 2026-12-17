# Code review report: add-home-hub

Two review agents that did not see the work read the specs and the code. Each wrote adversarial tests, in files named `*ReviewTest.kt` and `*ReviewDeviceTest.kt`. The main session gives each finding a decision. The design holds the rule behind each decision.

| Half | Packages | Reviewer | State |
|---|---|---|---|
| A | base package, `input`, `device`, `setup`, `feedback`, `backdrop` | opus, effort xhigh | Done |
| B | `store`, `apps`, `icons`, `design`, `home`, `library`, `settings` | opus, effort high | In work |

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

In work.
