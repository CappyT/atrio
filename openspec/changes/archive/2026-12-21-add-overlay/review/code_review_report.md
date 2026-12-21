# Code review of the Overlay wiring (task 5.2)

Reviewer: independent agent, model opus, effort xhigh, in its own worktree on 74bb63c. Diff: `git diff 9d0f0a6 74bb63c -- app/src/main app/src/test`. The reviewer wrote 134 adversarial JVM tests; 6 failed, one per proven defect.

| Id | Severity | Place | Failure scenario | Proof |
|---|---|---|---|---|
| R1 | important | `OverlayController.kt:76`, `OverlayService.kt:153` | Home held over a game, power pressed within 400 ms: the timer opens the Overlay with the screen off, over the keyguard. The Device Panel and its Command Tiles work with no unlock | `screenOffWhileHomeIsHeldDoesNotOpenTheOverlayLater` failed |
| R2 | important | `OverlaySetup.kt:25,30`, `HomeHandover.kt:35` | The system settings write the full form `sh.cappyt.atrio/sh.cappyt.atrio.OverlayService`. "Turn on" then binds nothing, the setup step adds a second entry, `atStart` writes the vendor key 1 while the service runs | `turnOnRebindsAServiceThatTheSystemSettingsListedInTheFullForm`, `theSetupStepDoesNotAddASecondEntryForAServiceListedInTheFullForm`, `atStartSeesAServiceListedInTheFullForm` failed |
| R3 | important, plausible | `OverlayWindows.kt:234-238` | The Overlay window consumes every key, so the volume keys do nothing while the Overlay is open | Needs the device: task 5.4 |
| R4 | nit | `SettingsPage.kt:187-188` | "Turn on" stops between its two writes when the owner leaves the page: the service stays out of the list | `aTurnOnThatEndsEarlyNeverLeavesTheListWithoutTheService` failed |
| R5 | nit, plausible | `OverlayController.kt:76` | A screen off during the close leaves the fading window, which can show over the keyguard at wake | `screenOffDuringTheCloseRemovesTheWindowAtOnce` failed |
| R6 | nit, plausible | `OverlayService.kt:223-226` | A reopen during the fade clears `overlayPresent` for the new Overlay | Needs the window manager |
| R7 | nit, plausible | `OverlayWindows.kt:173-174` | A view added but not yet attached is never removed | No realistic trigger found |
| R8 | nit | `HomeActivity.kt:139` | Any app can send `ACTION_DEVICE_PAGE` with a return target | Code reading |

Capabilities: overlay and hub-settings not met before the fixes (R1, R2a); the others met.

## Resolution

The main session accepted all eight findings. The design sections "Overlay service", "Setup step" and "Device Page from the Overlay and back" hold the new rules (commit 32c0297). Task 5.3 fixes them, each with a test that fails before the fix.

Task 5.3 fixed all eight findings in commit bd36b81. Each fix has a JVM test that failed before it (R3, R6, R7, R8: the helper class did not exist) and passes after it. R3 gets its device check in task 5.4.
