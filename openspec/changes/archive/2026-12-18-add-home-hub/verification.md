# Verification: add-home-hub

Last run: release build of `main` at commit 3d7f37d, 2026-12-17.

One line for each scenario of the eight specs. The kind of evidence follows the design section "Checks". Task 11.2 fills the Result column: pass, fail, or "not checked" with the reason.

## Runs

Some device checks share one run, because they change the state of the device and set it back.

- **Home role run**, on the release build: give the home role to Atrio, run the checks, then give it back to `com.android.launcher3` and read `dumpsys role`.
- **Lawnicons run**: disable, enable, remove and install the icon pack `app.lawnchair.lawnicons` (2.19.0, the file of its release `v2.19.0`). The pack is installed and enabled at the end.
- **Reboot run**: set a known store, run `adb reboot` once, wait for the device, and read the store and the pages again.

## Scenarios


### app-icons

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Icon source order | App with a monochrome layer | Device | Instrumented test: `io.unom.punktfunk` resolves from its monochrome layer | pass: `AppIconDeviceTest.punktfunkGivesItsMonochromeLayer` and `IconPackDeviceTest.resolverGivesTheMonochromeSourceForPunktfunkAndTheSilhouetteForEsDe` passed on the device. |
| Icon source order | App without a monochrome layer, pack has it | Device | Instrumented test with the Lawnicons pack selected: `org.ppsspp.ppsspp` resolves from the pack | pass: `IconPackDeviceTest.lawniconsGivesTheMaskOfPpsspp` passed. With the pack selected, the icons list shows "Pacchetto di icone" for Calendario. |
| Icon source order | No source but the colour icon | Device | Instrumented test: `org.es_de.frontend` resolves as a silhouette | pass: `AppIconDeviceTest.esDeHasNoMonochromeLayerAndGivesASilhouette` passed. The ES-DE plate shows a one-colour "ES" glyph, and the icons list shows "Sagoma" for Calendario with no pack. |
| Icon pack choice | Pack is uninstalled | Device | Lawnicons run: select the pack, remove `app.lawnchair.lawnicons`, and the icons section shows "Nessuno" and the other sources | pass: with the pack selected, `adb uninstall` made the icons section show "Nessuno", and Calendario went from "Pacchetto di icone" to "Sagoma". The store still holds the pack name. |
| Owner-picked icon | Pick an image | Device | Instrumented test: an owner image gives its mask and its file. On the debug build, one pick by hand through the system picker | pass: `IconPackDeviceTest.ownerImageGivesItsMaskAndIsOnDiskUnderTheNameRule` passed. The orchestrator opened the system picker (`com.android.documentsui/.picker.PickActivity`) from the ARMSX2 row of the icons section on the debug build, and picked `landscape-1900.png` with a tap. The store got `files/icons/dc53b0be289b7c13.png`, the row showed the mask and "Tua immagine", and X on the row removed the file again. |
| Icon colour | Focus changes | Device | Screenshot: the glyph of the plate in focus is dark, and the others are light | pass: on the home screen the plate in focus has a dark glyph on a cream plate and the others a light glyph on purple. After a move to the right the two swap. |

### app-library

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Three visibility levels | App is installed | Device | Lawnicons run: install the pack again with the Library open, and it shows in the grid with no restart | pass: with the Library open (18 apps), `adb install` of Lawnicons showed it in the grid 4 s later (19 apps), with no key press and no restart. |
| Three visibility levels | App is removed | Device | Lawnicons run: pin Lawnicons, remove the package, and it leaves the home screen, the Library and the store | pass: `adb uninstall` of Lawnicons removed it from the pinned list in the store and from the home screen (3 plates to 2). The same removal at Library level (19 to 18 apps) and at Hidden level (hidden set empty again) also removed it. |
| Library page | Open the Library | Device | Screenshot of the Library: name order, no Pinned App, no Hidden App | pass: 21 apps in case-insensitive name order, ARMSX2 to WG Tunnel. With 4 Pinned Apps the grid shows 17 and none of them. With Azahar hidden it shows 19, "1 nascosta", and no Azahar. |
| Library page | More apps than fit | Device | Screenshots with 21 apps: the app in focus stays in view down to the last row | pass: with 21 apps and 6 per row, down x3 scrolled the grid to rows 3 and 4. The focus ring stayed in view on the 4th row, and the scroll thumb moved. |
| Start an app from the Library | Start | Device | Confirm on `com.android.settings` in the Library: it is the activity in front | pass: confirm on Impostazioni in the Library: `com.android.settings/.Settings` was the resumed activity. |
| Pin and hide | Pin | Device | X on a Library app: it is the last Pinned App on the home screen | pass: with ES-DE pinned, X on ARMSX2 in the Library gave the order ES-DE, ARMSX2 on the home screen and in the store, and the Library count fell by one. |
| Pin and hide | Hide | Device | Y on a Library app: it leaves the grid, and the hidden count grows by one | pass: Y on Azahar: it left the grid, the line went from "20 app, 0 nascoste" to "19 app, 1 nascosta", and the store held it in the hidden set. |
| Levels survive a restart | Reboot | Device | Reboot run: the Pinned Apps, their order and the Hidden Apps are the same after `adb reboot`. | pass: orchestrator run of 2026-12-17 on the debug build, with the store set to Pinned Apps ES-DE and Punktfunk, Hidden App Azahar and `sounds=false`. One `adb reboot` with Atrio as the home app. After the boot `HomeActivity` was in front with no start command, `dumpsys role` named `sh.cappyt.atrio`, the store file read with `run-as` was byte-equal to the file before the reboot, and the home screen showed ES-DE then Punktfunk. A system dialog "Use USB for" covered the Hub after the boot and took the key presses, so the Library was not captured after the boot. The force-stop check also passed on the release build: after `am force-stop` and a new start the five Pinned Apps were in the same order and the hidden ES-DE was still hidden ("15 app, 1 nascosta"). |
| Levels survive an app that is not available | App returns | Device | Lawnicons run: pin Lawnicons, run `pm disable-user` on it, and it leaves the home screen while the store keeps it. After `pm enable` it is a Pinned App at the same place. `AppListsReviewTest` covers the store | pass: with Lawnicons pinned at place 2, `pm disable-user` took it off the home screen (2 plates) and the store kept it. After `pm enable` it was a Pinned App at place 2 again. |
| Levels survive an app update | Renamed start activity | JVM test | `HubStateTest` and `AppListsTest`: a renamed launch activity keeps its level and its place | pass: `HubStateTest.renamedLaunchActivityKeepsLevelAndPlace` and `AppListsTest.cleanupAfterARenamedLaunchActivity` passed. |
| The Hub does not list itself | Atrio in the app list | Device | Instrumented test and screenshot: no list has `sh.cappyt.atrio` | pass: `AppsTest.noListHasAtrio` and `AppsReviewDeviceTest.listsHoldNoDuplicateAndNotAtrio` passed. The 21 apps of the Library screenshots do not include Atrio. |

### backdrop

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| System wallpaper as Backdrop | Live wallpaper is set | Not checked | No live wallpaper app is on the device | not checked: no live wallpaper app is on the device. With the system wallpaper selected, the window has the show-wallpaper flag and the static wallpaper of the owner shows. |
| Built-in landscape | Built-in Backdrop is selected | Device | Screenshot: the landscape fills the screen. `dumpsys window`: the window has no show-wallpaper flag | pass: the landscape fills the screen. `dumpsys window` for the Hub window has no SHOW_WALLPAPER flag, on the debug and on the release build. With the system wallpaper selected the flag is there. |
| Built-in landscape | Live wallpaper under the landscape | Not checked | No live wallpaper app is on the device. The flag check of the row above is the part that can run | not checked: no live wallpaper app is on the device. The flag part ran: no SHOW_WALLPAPER flag with the landscape selected. |
| Time of day | Night | JVM test | `LandscapePaletteTest`: 23:00 gives the night palette. Debug screenshot at 23:00 | pass: `LandscapePaletteTest.eachTimeOfDayHoldsItsPalette` (23:00 gives Night) and `nightIsDark` passed. The debug screenshot at 23:00 shows the dark night landscape. |
| Time of day | Between two times of day | JVM test | `LandscapePaletteTest`: at 21:00 each colour is between dusk and night | pass: `LandscapePaletteTest.betweenTwoTimesOfDayEachColourIsBetweenTheirValues` passed for 21:00. The screenshots at 20:30 and 21:00 are between dusk and night. |
| Slow motion | A game is in the foreground | Device | `dumpsys gfxinfo`: no new frame while another app is in front for 5 s | pass: release build, Settings in front: `dumpsys gfxinfo` showed 1637 total frames at 30 s and 1637 again 10 s later. |
| Readable interface | Bright wallpaper | JVM test | `VeilTest`: Paper text over the veil on white reaches 4.5 to 1 in both bands. The wallpaper of the owner is not changed | pass: `VeilTest.paperIsReadableOnWhiteInEachTextBand` (both bands, at least 4.5 to 1) and `paperIsReadableOnWhiteUnderTheFullVeil` passed. The wallpaper of the owner was not changed. |
| Readable interface | Built-in landscape at each time of day | JVM test | `LandscapePaletteTest`: each palette at each text row, for each minute of the day | pass: `LandscapePaletteTest.textIsReadableAtEachTextRowAtEveryMinute` passed for all 1440 minutes. |
| Accent from the Backdrop | Wallpaper changes | Not checked | It needs a change of the wallpaper of the owner. The listener is read in the code review | not checked: it needs a change of the wallpaper of the owner. The listener is read in the code review. |
| Accent from the Backdrop | Wallpaper gives no colour | JVM test | `BackdropColorsTest`: no system colours give the default accent | pass: `BackdropColorsTest.noSystemColoursGiveTheMockValues` passed (default accent F7C98B). |

### gamepad-navigation

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| One element in focus | Screen opens | Device | Screenshot of each page at its open: one element has the focus ring | pass: the screenshots of the home screen, the Library and the settings at their open each show one focus ring (ES-DE plate, ARMSX2 plate, "Sfondo" menu entry). |
| Move the focus | Press right | Device | Right on the home screen: the second plate has the focus | pass: right on the home screen: log `action=MoveRight page=Home outcome=Moved`, and the second plate (Punktfunk) is large with the ring. |
| Move the focus | End of the row | Device | Right on the last plate: the log says the focus did not move, and the screenshot is the same | pass: right on the last plate (Library plate): log `action=MoveRight page=Home outcome=Silent`, and the plate row of the screenshot is pixel-identical to the one before. |
| Button map | Back on the home screen | Device | B on the home screen: the Hub stays in front | pass: B on the home screen: log `action=Back page=Home outcome=NotHandled`, and `HomeActivity` stayed the resumed activity. |
| Button map | Back from the Library | Device | B on the Library: the home screen shows with the focus where it was | pass: with the third plate (RetroArch) in focus, R1 then B returned to the home screen with RetroArch in focus. |
| Button legend | Legend on the Library | Device | Screenshot of the Library: the legend has open, pin, hide, home and back | pass: the legend of the Library shows A Apri, X Fissa in Home, Y Nascondi, L1 Home and B Indietro. |
| Button legend | Controller style changes | Owner session | Task 5.4: the owner presses the buttons in the Retro and the Xbox style, with the debug build in front and `logcat -s AtrioInput` | pass: owner session of 2026-12-18. In the Xbox style the printed A sent `BUTTON_B` and went back, and the printed B sent `BUTTON_A` and confirmed: the Hub follows the codes, and the legend kept its letters. `docs/device/input.md` has each measured code. |
| Touch | Tap a plate | Device | `input tap` on a Pinned App that is not in focus: the app starts | pass: a tap on the second plate (Impostazioni, not in focus) made `com.android.settings/.Settings` the resumed activity. |
| Touch | Tap a legend entry | Device | `input tap` on the Library entry of the legend: the Library opens | pass: a tap on the "R1 Libreria" entry: log `action=Library page=Home outcome=Opened`, and the Library showed. |
| Touch | Long press a plate | Device | `input swipe` of 800 ms on a Pinned App: the options open | pass: an 800 ms press on the fourth plate (not in focus) opened the options panel "Dolphin Emulator" with Sposta, Rimuovi dalla Home, Nascondi, Info app and Impostazioni di Atrio. |
| Sound feedback | Sounds off | Device | Debug build with `sounds=false`: a move gives no sound line in `logcat -s AtrioFeedback` | pass: with `sounds=false`, three moves gave 3 `haptic tick` lines and no `sound` line. With sounds on the same moves gave 3 `sound FocusMove` lines. |
| Haptic feedback | Haptics off | Device | Debug build with `haptics=false`: a move gives no haptic line in `logcat -s AtrioFeedback` | pass: with `haptics=false`, three moves gave 3 `sound FocusMove` lines and no haptic line. |

### home-screen

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Default home | Home button from another app | Device | Home role run: with `com.android.settings` in front, the Home key shows the home screen of Atrio | pass: release build, Atrio as holder: Settings started from a plate, then the Home key: `HomeActivity` was the resumed activity and the home screen showed. |
| Default home | Home button after a start from the Library | Device | Home role run: start an app from the Library, press Home, and the home screen shows | pass: Settings started from the Library, then the Home key: the home screen showed, not the Library. |
| Default home | Home button on a page of the Hub | Device | Home role run: Home on the Library and on the settings shows the home screen with the first Pinned App in focus | pass: with the third plate in focus, Home on the Library and Home on the settings page each showed the home screen with ARMSX2, the first Pinned App, in focus. |
| Setup as default home | Root Helper works | Device | Home role run: after `pm clear` and one start, `dumpsys role` names `sh.cappyt.atrio` | pass: release build, `pm clear` and one start: `dumpsys role` named `sh.cappyt.atrio` as holder (before: `com.android.launcher3`), with no dialog. |
| Setup as default home | Root Helper fails | JVM test | `HomeSetupTest`: each failure of the helper gives the message and the dialog request. The helper works on the device | pass: `HomeSetupTest.eachHelperFailureGivesItsMessageAndTheDialog` passed for each failure kind. The helper works on the device, as the row above shows. |
| Setup as default home | Owner declines | JVM test | `HomeSetupTest`: no attempt at the next start after a decline | pass: `HomeSetupTest.startDoesNothingWhenSetupIsDone` passed, and the same test class asserts `setup_done` after a dialog request. The decline itself is not simulated. |
| Fullscreen landscape | Hub in the foreground | Device | Screenshot and `dumpsys window`: no system bar, landscape | pass: `dumpsys window`: NavigationBar0 and StatusBar `isVisible=false`, on the debug and on the release build. In the debug dump the Hub window fills 0,0-1920,1080 with a `land` configuration. The screenshots show no system bar. |
| Pinned Apps dock | Pinned Apps exist | Device | Screenshot with four Pinned Apps: the four in order, then the Library plate | pass: release build, four Pinned Apps: the row shows ARMSX2, Azahar, Calendario, Dolphin in that order, then the Library plate. |
| Pinned Apps dock | No Pinned App | Device | Screenshot with no Pinned App: the Library plate and the line "Fissa un'app dalla Libreria." | pass: release build after `pm clear`: only the Library plate and the line "Fissa un'app dalla Libreria." |
| App in focus | Focus moves | Device | Screenshots before and after a move: the name, the line and the large plate change | pass: from ES-DE ("Non ancora aperto") to Punktfunk: the name changed to Punktfunk, the line stayed "Non ancora aperto", and the second plate became the large one. |
| Start an app | App starts | Device | Confirm on a Pinned App: it is the activity in front | pass: confirm on the Settings plate: `com.android.settings/.Settings` was the resumed activity. |
| Start an app | App was removed | Not checked | The system reports a removed app at once, and the Hub then hides it, so no press can reach it. Tested parts: `Apps.start` returns false for a component that is gone, and `Apps.isListed` is false for it (`AppsTest`, on the device). The choice of the message is one line in each page | not checked: the system reports a removed app at once, and the Hub then hides it, so no press can reach it. Tested parts: `AppsTest`, on the device (passed). |
| Start an app | Start is refused | Not checked | The device has no listed app whose start the system refuses. The choice of the message is one line in each page, next to the tested parts of the row above | not checked: the device has no listed app whose start the system refuses. |
| Clock | Minute changes | Device | Two screenshots across a minute change: the time changes within one second | pass: the capture that ran from 22:26:59.83 to 22:27:00.02 showed 22:26, and the next one, which began at 22:27:00.028, showed 22:27. |
| Device readings | Readings are available | Device | Instrumented test: the four readings equal the values read over adb. Screenshot of the readings row | pass: `DeviceReadingsDeviceTest` passed: fan and performance equal the settings, battery equals `dumpsys battery`, temperature 36.85 against 38.58 over adb (delta 1.73). The row shows 40, Smart, Performance, 80%. |
| Device readings | A mode changes | Device | `fan_mode` set over adb with the home screen in front: the reading changes within 3 s. The first value is set again | pass: `fan_mode` set from 4 to 5 over adb with the home screen in front: the reading changed from "Smart" to "Sport" in the first capture, 0.03 s after the put. `fan_mode` is 4 again. |
| Device readings | Another app is in front | Device | Instrumented test: no read after the stop. `dumpsys content`: no observer of Atrio with another app in front | pass: `DeviceReadingsDeviceTest.noReadHappensAfterStop` passed. `dumpsys content`: with the Hub in front it had observers on `fan_mode`, `performance_mode` and `temp_abxy_layout_mode`. With Settings in front only `focus_change` and `animator_duration_scale` were left. |
| Device readings | A reading is not available | JVM test | `DeviceValuesTest` and the review test of the readings: a value that cannot be read is hidden, and the others stay | pass: `DeviceValuesTest.failedReadHidesTheValueAtOnce` and `DeviceReadingsReviewDeviceTest.aFailedReadHidesTheTemperatureAtThatRead` passed. |
| Options for the app in focus | Move a Pinned App | Device | Move right and keep, then `am force-stop` and a start: the order is the same | pass: options, Sposta, right, confirm moved ES-DE from place 1 to place 2 (order Settings, ES-DE, RetroArch). After `am force-stop` and a start the order was the same. |
| Device button before phase 2 | Device button | Device | Y on the home screen: `com.rp.settings/com.ro.settings.activity.MainSettingsActivity` is in front | pass: Y on the home screen: `com.rp.settings/com.ro.settings.activity.MainSettingsActivity` was the resumed activity. |

### hub-settings

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Settings page | Open the settings | Device | Start on the home screen: the settings page opens with its first section in focus | pass: Start on the home screen opened the settings page with "Sfondo" in focus. |
| Backdrop choice | Switch to the system wallpaper | Device | Confirm on "Sfondo di sistema": the system wallpaper is behind the Hub after the page closes. The landscape is selected again at the end | pass: on "Sfondo di sistema", confirm, then B twice: the system wallpaper showed behind the Hub and the window had SHOW_WALLPAPER. The landscape is selected again. |
| Hidden Apps list | Unhide | Device | Confirm on a Hidden App: it is in the Library and not in the list | pass: with Azahar hidden, confirm on its row in "App nascoste": the list went empty, and Azahar was back in the Library ("19 app, 0 nascoste"). |
| App icon list | Remove an owner image | Device | Instrumented test: after the removal of an owner image the next source applies. `SettingsModelTest` covers the row | pass: `IconPackDeviceTest.afterRemovalOfTheOwnerImageTheNextSourceApplies` passed (Owner, then Silhouette). `SettingsModelTest.optionsRemovesTheImageOnlyOnARowWithAnOwnerImage` passed. |
| Feedback switches | Switch state survives | Device | Reboot run: the sounds switch is still off after `adb reboot`. | pass: same orchestrator run as the reboot row: `sounds` was `false` in the store after the reboot. The switch on the page was not captured after the boot, for the same dialog. The force-stop check also passed on the debug build: sounds off in the store and on screen after `am force-stop` and a new start. Sounds are on again. |
| Languages | System in Italian | Device | Screenshot of each page: each label is in Italian. One screenshot with the app language `en-US` | pass: the home screen, the options panel, the Library and the five settings sections show Italian labels only (vendor mode names such as Smart and Performance excepted). With the app language `en-US` the home screen, the options panel, the Library and four settings sections (all but about) show English only. The about section was not captured in English. The app language is cleared. |
| Settings stay on the device | App data is cleared | Device | Home role run: after `pm clear` the Hub starts with no Pinned App and the default settings | pass: after `pm clear` the Hub started with no Pinned App, the landscape in use, and sounds and haptics on. |
| About | Root Helper state | Device | Screenshot of the about section: the Root Helper is "Disponibile" | pass: the about section shows "Root Helper: Disponibile". |
| About | Atrio is not the home app | Device | Home role run: with `com.android.launcher3` as the holder, confirm on the home app row gives the role to Atrio | pass: with `com.android.launcher3` as holder the row showed "Un'altra app". Confirm on it made `dumpsys role` name `sh.cappyt.atrio`, and the row then showed "Atrio". |

### privacy

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| No network access | Installed package | Device | `dumpsys package sh.cappyt.atrio` on the release build: no internet permission | pass: `dumpsys package sh.cappyt.atrio` on the release build lists only `android.permission.VIBRATE` and the app own receiver permission. No INTERNET. |
| No account and no telemetry | First start | Device | Home role run: the first start asks for no sign-in and shows the home screen | pass: after `pm clear` and one start the Hub showed the home screen at once, with no sign-in. |

### root-helper

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Probe | Stock firmware | Device | Instrumented test: the probe reports that the helper is available | pass: `RootShellDeviceTest.probeReportsAvailable` passed. |
| Probe | No Root Helper | JVM test | `RootShellTest`: a missing service gives "not available" and no crash | pass: `RootShellTest.probeReportsNotAvailableWhenTheServiceIsMissing` and `RootShellReviewTest.theSystemBinderWithNoServiceManagerIsNotAvailableAndDoesNotCrash` passed. |
| One command at a time | Two requests together | JVM test | `RootShellTest`: the second command starts after the first returned | pass: `RootShellTest.theSecondOfTwoRequestsStartsAfterTheFirstReturned` passed. |
| One command at a time | A caller is cancelled | JVM test | `RootShellTest` and its review tests: after a cancelled caller the next request gets its result | pass: `RootShellTest.aCancelledCallerDoesNotBlockTheNextRequest` and `RootShellReviewTest.theClientWorksAgainAfterACancelledCaller` passed. |
| One command at a time | An earlier call is stuck | JVM test | `RootShellTest`: a new request fails at once, and the fake binder receives nothing | pass: `RootShellTest.aCallThatPassesItsLimitMakesEveryRequestBusyUntilItReturns` and `RootShellReviewTest.everyWaiterIsBusyWhenTheCallInFlightPassesItsLimitAndTheHelperGetsNothingMore` passed. |
| Time limit | Helper hangs | JVM test | `RootShellTest`: the caller gets a timeout within the limit | pass: `RootShellTest.aHangingHelperGivesATimeoutAtTheLimit` passed. The reaction of the interface to the gamepad is not part of this test. |
| Command length | Command over the limit | JVM test | `RootShellTest`: a command over the limit never reaches the fake binder | pass: `RootShellTest.aWrappedCommandOneByteOverTheLimitReachesNoBinder` passed. |
| Output | Three lines of output | Device | Instrumented test: three lines come back in order | pass: `RootShellDeviceTest.threeLinesComeBackInOrder` passed. |
| Output | Command fails | Device | Instrumented test: exit code 3 comes back | pass: `RootShellDeviceTest.exitCodeThreeComesBack` passed. |
| Output | Output with a backslash | Device | Instrumented test: `a\b` comes back the same | pass: `RootShellReviewDeviceTest.aBackslashBetweenTwoLettersComesBackUnchanged` passed. |
| Failure is visible | Default home setup fails | JVM test | `HomeSetupTest`: a failed command gives the message and the system dialog | pass: `HomeSetupTest.eachHelperFailureGivesItsMessageAndTheDialog` passed. |

## Frames and memory

Release build of `main` at commit 3d7f37d, 2026-12-17. Atrio in front on the home screen with five Pinned Apps (ES-DE, Punktfunk, ARMSX2, Azahar, Calendario) and the Library plate. The Backdrop was set through the pages of Atrio with key events, and set back to the landscape. The three extra apps were removed from the home screen after the run.

### Frame check

`dumpsys gfxinfo sh.cappyt.atrio reset`, then 20 focus moves (right x5, left x5, twice) with `input keyevent`, 0.2 s between presses (about 8 s in all), then `dumpsys gfxinfo`.

| Backdrop | Moves | Total frames | Janky frames | Share | 50th | 90th | 99th |
|---|---|---|---|---|---|---|---|
| Built-in landscape | 20 | 389 | 7 | 1.80 % | 5 ms | 8 ms | 15 ms |
| System wallpaper | 20 | 341 | 2 | 0.59 % | 7 ms | 8 ms | 14 ms |

- The limit is 5 % janky frames. It reads the line "Janky frames" of `gfxinfo`, as the design section "Checks" says. Both shares are under it: pass.
- The line "Janky frames (legacy)" is not the limit. It reads 26 of 389 (6.68 %) for the landscape and 24 of 341 (7.04 %) for the system wallpaper. It is given for information only.
- 95th percentile: 10 ms (landscape), 12 ms (system wallpaper). GPU 99th percentile, from the GPU histogram: 11 ms and 8 ms.

### Memory

`dumpsys meminfo sh.cappyt.atrio`, PSS in KB.

| State | TOTAL PSS | Java heap | Native heap | Graphics |
|---|---|---|---|---|
| Atrio in front, landscape | 91016 | 7072 | 30068 | 37728 |
| Settings in front, about 30 s after Atrio went to the background | 61274 | 5936 | 31124 | 3700 |

Atrio is the home app, so the Home key shows Atrio. The second state started Settings with `am start -a android.settings.SETTINGS` and waited 30 s with Settings in front.

### With another app in front

- Settings in front for 30 s and 10 s more: `dumpsys gfxinfo` total frames 1637 at the first read and 1637 at the second read, 10 s later. No new frame. A second run with the same method read 1286 and 1286.
- `top -b -n 1 -p <pid>` and `top -b -n 2 -d 5 -p <pid>`: `sh.cappyt.atrio` shows 0.0 % CPU in each read, S state, RES 176 MB, TIME+ 0:26.31 in each read.
