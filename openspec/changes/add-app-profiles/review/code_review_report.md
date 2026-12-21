# Code review of the App Profiles (task 5.2)

Reviewer: independent agent, model opus, effort xhigh, in its own worktree on c5a462d. Diff: `git diff 7c5ad91 c5a462d -- app/src/main app/src/test app/src/debug`. 13 adversarial JVM tests, 6 failed, one per proven defect.

| Id | Severity | Place | Failure scenario | Proof |
|---|---|---|---|---|
| P1 | important | `ProfileRules.kt:62`, `switch()` :37-38 | A save while the app is in front targets `before + P`, so it ends a temporary change of a value that P does not hold (fan back to Smart) | `aSaveWhileTheAppIsInFrontKeepsATemporaryFanChangeThatTheProfileDoesNotHold` failed |
| P2 | important | `ProfileDriver.kt:124-129` | An absent key with no default, or a value outside the table (style 2, Disconnect), is not in `before`: the profile writes its value, and the release never gives it back | `anAbsentPeakRefreshRateIs...`, `anAbsentPerformanceKey...`, `theDisconnectStyleComesBackAtTheRelease` failed |
| P3 | nit, plausible | `ReturnTarget.kt:84-93`, `Hub.kt:400` | A live return whose task is gone never ends: the profile stays over the Hub | `aBackWhoseMoveTaskBringsNoAppStillEndsTheLiveReturn` failed |
| P4 | nit | `ProfileEditorModel.kt:33,74` | A custom-fan profile with no speed gets a speed at any save | `aSaveOfACustomProfileWithNoSpeedKeepsItWithNoSpeed` failed |
| P5 | nit | `ProfileDriver.kt:131` | A vendor fan speed of 37 returns as 35 | Documented by a passing test |
| P6 | nit, plausible | `OverlayHost.kt:129`, `ProfileDriver.kt:97-101` | A save at the moment of a front change can queue `Edited` after `Front(Hub, false)` | Code reading |
| P7 | nit, plausible | service attach | A restart with the Hub in front releases only at the next window change | Code reading |
| P8 | nit | `Hub.kt:304,310`, `OverlayHost.kt:259,267` | `commit()` on the main thread | Code reading |

## Resolution

- Accepted and fixed in task 5.3: P1, P2, P3, P6, P7, P8. The design sections "Rule of apply and release", "Driver", "Live return" and "Editor" and the requirement "Apply when the app comes to the front" hold the new rules.
- Declined: P4 (the spec says the speed row holds a speed with the custom mode), P5 (the design accepts the snap to a step of 5).

Task 5.3 fixed P1, P2, P3, P6, P7 and P8 in commit bc6418f. P1, P2 and P3 have tests that failed before. P6 has a test of the rule; the race itself is between two threads and is checked by reading. P7 has tests of the parse and of the first event; the read in `OverlayService` and the P8 dispatch are glue with no JVM test, and task 5.4 runs them on the device.
