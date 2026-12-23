# Verification of App Profiles (task 5.4)

Date: 2026-12-21. Commit `d7857e7`. Device: the Retroid Pocket 6 of the owner (serial).

- Build under test: the release build `app/build/outputs/apk/release/app-release.apk` (sha256 `907c846598c6...`). Each script starts with the build of the owner, installs the release build, and ends with the build of the owner (`.scratch/keep/atrio-phase3-candidate.apk`, sha256 `1ec71f5ee18d...`).
- The debug build runs only in these places, and each use is marked "debug build" below: the read and the clean-up of the store at the start and at the end of every script (`run-as`, `atrio.set`), and the kill of the process in `s4-kill.sh`.
- Evidence directory: `.scratch/checks/p4-5.4/`. Every path in the Evidence column is relative to it. `lib.sh` holds the shared start state, guard and restore trap. Each script writes `<script>.log` (the RESULT lines), a screenshot per step (`<script>-<step>.png`), and for the Overlay scripts `<script>-sampler.txt` (the profile keys every 74 ms, with the device time) and `<script>-logcat.txt`.
- The device language is Italian, so the screenshots show the Italian strings. The stand-in game shows as `sh.cappyt.atrio.test` in the Overlay and as `StandInGame` in the Hub.
- The start values of the device are Standard and Smart for the Overlay scripts (`set_dev 0 4`), as in the specs. The scripts write them with `settings put`, which behaves like the Root Helper. The trap puts back the true start values.
- Times: the logs give the time from the key or the command to the first poll that holds the values. A poll starts after the key press returns, so it can add up to 1 s. The sampler gives the exact change time (see the notes).

## Result

33 scenarios of the specs: 33 pass, 0 fail. 5 more checks that only the device shows: 5 pass. 1 check needs an owner session.

## Scenarios

### app-library

| # | Scenario | Result | Evidence |
|---|---|---|---|
| 1 | Pin | pass | `s1a-hub.log` (`library-pin`, `home-pinned-last`): the count went from "20 app, 0 nascoste" to "19 app, 0 nascoste", the app left the grid, and it is the 4th and last Pinned App; `s1a-hub-d-library-after-pin.png`, `s1a-hub-d-home-focus-pinned.png` |
| 2 | Hide | pass | `s1e-hub.log` (`library-hide`): "20 app, 0 nascoste" became "19 app, 1 nascosta"; `s1e-hub-j-after-hide.png` |
| 3 | App profile | pass | `s1a-hub.log` (`library-app-profile`): the editor of that app opens in the Device Page, with no service notice; `s1a-hub-c-editor-new.png` |
| 4 | Close the options | pass | `s1a-hub.log` (`library-options-rows`, `library-close-options`): rows Fissa in Home, Nascondi, Profilo app, Info app; after B the panel is closed, the same app is in the grid, the count is the same; `s1a-hub-b-library-options.png`, `s1a-hub-b-library-options-closed.png` |

### home-screen

| # | Scenario | Result | Evidence |
|---|---|---|---|
| 5 | Move a Pinned App | pass | `s1b-hub.log` (`home-options-rows`, `home-move`, `home-move-persists`): the stand-in game went one place left, then one place right (back to the last place), and the order held after a new `HomeActivity` (`am start --activity-clear-task`); `s1b-hub-e-home-options.png`, `s1b-hub-e-moving-left.png`, `s1b-hub-e-moving-right.png` |
| 6 | App profile | pass | `s1b-hub-f-home-app-profile.png`: the editor of the stand-in game opens with its saved values Massima and Sport. The script verdict `home-app-profile` in `s1b-hub.log` is FAIL because its text pattern asked for the row "Rimuovi profilo", which is below the visible area. The screenshot shows the correct editor, so the verdict here is pass |

### device-page

| # | Scenario | Result | Evidence |
|---|---|---|---|
| 7 | Open the page | pass | `s1a-hub.log` (`devicepage-opens`): the page opens with Prestazioni, the first section, in focus; `s1a-hub-a-devicepage-open.png` |
| 8 | Back from the page | pass | `s1a-hub.log` (`devicepage-back`): B with the menu in focus closes the page and shows the home screen; `s1a-hub-a-back-from-page.png` |
| 9 | List | pass | `s1b-hub.log` (`profiles-list`): the section lists Impostazioni (Profilo: Performance) before StandInGame (Profilo: Massima, ventola Sport); `s1b-hub-g-section-list.png`. A profile of an app that is not installed stays, with its package name: `s1e-hub.log` (`profiles-not-installed`), `s1e-hub-k-not-installed.png`. The apps are Impostazioni and the stand-in game, in place of Dolphin and RetroArch |
| 10 | No profile | pass | `s1a-hub.log` (`profiles-no-profile`): "Nessun profilo. Creane uno dalle opzioni di un'app o dall'Overlay."; `s1a-hub-a-section-empty.png` |

### session-actions

| # | Scenario | Result | Evidence |
|---|---|---|---|
| 11 | Panel over a game | pass | `s2a-overlay-a-session-noprofile.png`: rows Riprendi, Screenshot, Registra, Modifica profilo, Chiudi app, and no summary under the name |
| 12 | Panel over a game with a profile | pass | `s2a-overlay-c-session-summary.png`: "Profilo: Massima, ventola Sport" under the name of the app |
| 13 | Panel during a recording | pass | `s5-record.log`, `s5-record-b-record-row-stop.png`: after 123 s of recording the bar shows 02:02 and the record row reads "Ferma registrazione". The script removed the file that it made (`Atrio_20261221_184701.mp4`) and its media row; the folder is as at the start |
| 14 | Open the editor | pass | `s2c-style.log` (`editor-opens-top`): with the editor open the top resumed activity is the stand-in game and the focus is the Overlay window; `s2c-style-a-editor-open.png`, `s2a-overlay-b-editor-device-values.png` |
| 15 | Leave the editor | pass | `s2c-style.log` (`editor-leave`), `s2c-style-a-after-b.png`: B shows the session panel, with no profile change; after a save, B shows it with the focus on Modifica profilo (`s2a-overlay-c-session-summary.png`) |

### app-profiles

| # | Scenario | Result | Evidence |
|---|---|---|---|
| 16 | Profile with two values | pass | Hub: `s1a-hub.log` (`profile-two-values-saved`, `profile-two-values`): the list shows "Profilo: Massima, ventola Sport", and the editor shows Massima, Sport and "Non cambiare" on the other value rows (the fan speed row is hidden, so the fourth "Non cambiare" is that row); `s1a-hub-c2-reopen.png`. Overlay: `s2a-overlay-c-editor-saved.png` |
| 17 | No value | pass | `s1a-hub.log` (`profile-no-value`): with every row on "Non cambiare" the save row is greyed and A on it does nothing; `s1a-hub-c1-all-keep.png`, `s1a-hub-c1-all-keep-after-a.png` |
| 18 | Start a game with a profile | pass | `s2a-overlay.log` (`apply`, `apply-order`): from Standard and Smart the device held performance 2 and fan 5 0.44 s after the stand-in game got the window focus. No sampler read held fan 5 before performance 2; `s2a-overlay-sampler.txt` |
| 19 | App with no profile | pass | `s2a-overlay.log` (`no-profile-app`): Impostazioni with no profile in front for 4 s, every sampler read held performance 0 and fan 4. A write of an equal value is not visible with this check |
| 20 | Back to the Hub | pass | `s2a-overlay.log` (`release-hub`): after a short Home press the device held Standard and Smart within 0.59 s |
| 21 | From one profile to another | pass | `s2a-overlay.log` (`switch-profile`): from the stand-in game (Maximum, Sport) to Impostazioni (Performance only) the device held performance 1 and fan 4 (Performance and Smart) 0.17 s after the start command. The second app is Impostazioni, a system app (see the notes) |
| 22 | Back from the second app | pass | `s2a-overlay.log` (`switch-back`): leaving Impostazioni for the Hub gave performance 0 and fan 4 within 0.49 s |
| 23 | Change the fan in the Overlay | pass | `s2b-session.log` (`temp-change-stays`, `temp-change-released`, `profile-still-sport`): fan 1 (Quiet) stayed for 3 s after B in the game; after Home the device held 0 and 4 within 0.62 s; the next start of the game gave performance 2 and fan 5 again, so the profile still holds Sport; `s2b-session-1-overlay-fan-quiet.png` |
| 24 | Save during a temporary change | pass | `s2b-session.log` (`save-keeps-temp`, `save-keeps-until-leave`, `save-then-release`): profile of Maximum only, Quiet set in the Overlay, save with the Digital trigger mode: 3 s later the device held fan 1, performance 2 and trigger 1; fan 1 stayed while the game was in front; after Home the device held 0 and 4 within 0.69 s; `s2b-session-3-editor-with-digital.png`, `s2b-session-3-after-save.png` |
| 25 | Change the brightness in a game | pass | `s2b-session.log` (`brightness-stays`): brightness 103 -> 204 (80%) in the Overlay; after Home it was 204 while the values of before returned; `s2b-session-4-brightness-set.png`. The script put 103 back |
| 26 | Device Page from the Overlay | pass | `s2b-session.log` (`devicepage-b-keeps`, `devicepage-holds`, `devicepage-home`): performance 2 in every sampler read from X to 2 s after B; Home on the Device Page gave 0 and 4 within 0.58 s; `s2b-session-5-devicepage.png` |
| 27 | Atrio restarts after a game | pass (debug build for the kill) | `s4-kill.log` (`restart-after-game`): SIGKILL of the process with the profile active (state `active=sh.cappyt.atrio.test;before...` on disk), the system bound the service again within 1 s, the game kept its values, and after Home the device held 0 and 4 within 1.01 s |
| 28 | Screen off in a game | pass | `s2b-session.log` (`screen-off-on`): screen off for 5 s (`Asleep`), then wake and `wm dismiss-keyguard`: performance 2 held at the first read 1.19 s after the unlock and 4 s later. The sampler shows no change at all from screen off to the end, so nothing was released |
| 29 | New profile from the Overlay | pass | `s2a-overlay-b-editor-device-values.png`: the device held High Performance, and the performance row shows "Massima". B left with no change |
| 30 | Remove a profile | pass | Overlay: `s2b-session.log` (`remove-releases`): A on the remove row with the game in front gave 0 and 4 within 0.78 s; `s2b-session-2-editor-remove-focus.png`, `s2b-session-2-after-remove.png`. Hub: `s1d-hub.log` (`profile-remove-hub`), `s1d-hub-i-after-remove.png`. The store has no profile key at the end of every script (`*-final-hub.xml`) |
| 31 | Custom fan mode | pass | `s1a-hub.log` (`profile-custom-fan`): with the fan row on Manuale the row "Velocità manuale" shows a slider with a value, and it has no "Non cambiare"; `s1a-hub-c3-custom-fan.png`. B left the editor with no change (`editor-back-no-change`) |
| 32 | Service off | pass | `s1c-hub.log` (`profile-service-off`), `s1c-hub-h-service-off.png`: with the service out of the list the editor from the Library shows "I profili richiedono il servizio Overlay". With the service on, the screenshot of the editor has no such text (`s1a-hub-c-editor-new.png`) |
| 33 | Service turned off in a game | pass | `s2b-session.log` (`service-off`): the device held 0 and 4 within 0.47 s after the service left the list. The same path in `s3-restart.log` |

## Checks that only the device shows

| # | Check | Result | Evidence |
|---|---|---|---|
| 34 | Restart of Atrio with a profile active and the Hub in front | pass | The four steps of `CLAUDE.md`, release build: `s3-restart.log` (`restart-four-steps`). Step 1 (list without the service) already gave 0 and 4 in 0.47 s, so this run shows the service-off release, not a release at the restart. The values stayed after step 4 with the Hub in front. The restart itself, debug build: `s4-kill.log` (`restart-hub-front`): SIGKILL with the profile active, `am start` of the Hub, the new process read the state on disk and gave 0 and 4 back, with the first change 0.26 s after the Hub was in front (`s4-kill-sampler.txt`) |
| 35 | A save while the app is in front keeps a temporary fan change | pass | Row 24: `s2b-session.log` (`save-keeps-temp`) |
| 36 | The screen off and on with a profile active: the values hold after the unlock | pass | Row 28: `s2b-session.log` (`screen-off-on`) |
| 37 | The fan mode after a performance write: the device ends with the fan mode of the target | pass | `s2b-session.log` (`fan-after-performance`): the device held Standard and Quiet, the profile holds only performance 2. The sampler shows 0/1, then 2/4 at +0.26 s (System UI), then 2/1 at +0.55 s (the driver). The final fan mode is 1, the fan mode of before. With a fan value in the profile, the final fan mode is the profile value: row 18 (fan 4 at +0.17 s, fan 5 at +0.48 s). Release: `fan-release` |
| 38 | Controller style and refresh rate apply and release | pass | `s2c-style.log` (`style-applies`, `refresh-applies`, `style-releases`): profile of the Xbox style and 60 Hz. At +0.17 s after A on Save: `temp_abxy_layout_mode` 1 -> 0, `flip_button_layout` 1, `min_refresh_rate` and `peak_refresh_rate` 60.0. After Home: style 1, flip 0, rates 120.00001, the first style change 0.26 s after the press; `s2c-style-sampler.txt`. The stand-in game kept the focus |

## Owner session

| # | Check | Result | Evidence |
|---|---|---|---|
| 39 | The controller style written by a profile, with a real emulator: the layout of each style, and whether the emulator keeps the controller after the style change | owner session | The stand-in game only shows that the writes land (row 38). A key from the controller node does not pass the Controller Driver, so only a real press in a real emulator shows the layout. Task 5.5 |

## Notes

- Not a defect, tooling: a UI dump (`uiautomator dump`) suspends the accessibility services while it runs. The editor then shows the service notice for a moment. The screenshots are taken before each dump, so they show the true state.
- The speed row of the custom fan mode starts at 50% when the device is not in that mode (commit `b61e4f8`, test `theDeviceSpeedCountsOnlyInTheCustomMode`). The screenshot `s1a-hub-c3-custom-fan.png` is older and shows 0%.
- Observation, accepted in the design risks: a release writes the read value of a key that was absent. After a profile with the trigger mode, `trigger_input_mode` is 2 where it was absent (`s2b-session.log`, `save-then-release`). The trap of the script deletes the key.
- The sampler gives the exact change times. In row 18 and in `s2a-overlay.log` (`save-applies`), A on Save gave performance 2 at +0.17 s and fan 5 at +0.48 s. The 1.28 s in the log includes the polling delay of the script.
- Deviation from "stand-in game only": the second app of rows 21, 22 and 19 is Impostazioni (`com.android.settings`), a system app. It is not an app of the owner, no key goes to it, and `am start` brings it in front. Its profile was made in the Library editor and removed at the end. Dolphin and RetroArch were never used.
- Real emulator: rows 16 to 38 use the stand-in game, so a real emulator can still behave differently (owner session, row 39).
- Script verdicts that were wrong, and what replaced them: `s1a-hub.log` (the first run of section A to D had `devicepage-back` in the wrong text order; this log is the second run, which passes). `s1a-hub.log` ends with a FAIL of `home-options-rows`: the key variable `K_X` was not defined; `s1b-hub.log` repeats it with the fix and passes. `s1b-hub.log` has the `home-app-profile` FAIL of row 6. `s1c-hub.log` covers only the service-off check. `s1d-hub.log` covers Remove. `s1e-hub.log` covers hide and the uninstalled app. Their `.sh` files hold the exact steps that ran.
- Store incident, fixed: an exploration run pinned the stand-in game and the restore read the store before the Hub had handled the uninstall. The owner store kept a dangling pin of `sh.cappyt.atrio.test`. `clean.sh` removed it with the Hub running (`clean.log`), and `lib.sh` now waits 5 s after the uninstall. Every later run ends with an empty diff of the store against `ground-truth-hub.xml`, the store as it was before the first script.

## End state

The last script (`s2c-style.log`, section "restore") read: the build of the owner installed (sha256 `1ec71f5ee18d...`), Atrio the holder of the home role, the service bound, the list of `enabled_accessibility_services` and `accessibility_enabled` as at the start, the vendor key 0, no profile key in the store (empty diff to `ground-truth-hub.xml`), every Check key at its start value (`performance_mode` 1, `fan_mode` 4, `fan_speed` and `trigger_input_mode` absent, refresh rates 120.00001, style 1, flip 0, brightness 103, `persist.vendor.debug.mode` 1), no diff in permissions and app ops, the stand-in game uninstalled, no crash, the screen off.

## Owner session

On 2026-12-23 the owner tested this phase on the console and accepted it. The owner gave no result for each step, so it is not recorded whether an emulator keeps the controller after a change of the style.

Task 3.2 has no screenshot of its gallery. The screenshots of the real editor in the Overlay replace it (`.scratch/checks/p4-4.2/check-b-editor.png`): a panel of about 803 px and rows of about 120 px, as in the design. They do not show the service notice.
