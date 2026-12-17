# Verification: add-home-hub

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
| Icon source order | App with a monochrome layer | Device | Instrumented test: `io.unom.punktfunk` resolves from its monochrome layer | |
| Icon source order | App without a monochrome layer, pack has it | Device | Instrumented test with the Lawnicons pack selected: `org.ppsspp.ppsspp` resolves from the pack | |
| Icon source order | No source but the colour icon | Device | Instrumented test: `org.es_de.frontend` resolves as a silhouette | |
| Icon pack choice | Pack is uninstalled | Device | Lawnicons run: select the pack, remove `app.lawnchair.lawnicons`, and the icons section shows "Nessuno" and the other sources | |
| Owner-picked icon | Pick an image | Device | Instrumented test: an owner image gives its mask and its file. adb: confirm on an app row opens the picker. The pick of a file by hand is for the owner | |
| Icon colour | Focus changes | Device | Screenshot: the glyph of the plate in focus is dark, and the others are light | |

### app-library

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Three visibility levels | App is installed | Device | Lawnicons run: install the pack again with the Library open, and it shows in the grid with no restart | |
| Three visibility levels | App is removed | Device | Lawnicons run: pin Lawnicons, remove the package, and it leaves the home screen, the Library and the store | |
| Library page | Open the Library | Device | Screenshot of the Library: name order, no Pinned App, no Hidden App | |
| Library page | More apps than fit | Device | Screenshots with 21 apps: the app in focus stays in view down to the last row | |
| Start an app from the Library | Start | Device | Confirm on `com.android.settings` in the Library: it is the activity in front | |
| Pin and hide | Pin | Device | X on a Library app: it is the last Pinned App on the home screen | |
| Pin and hide | Hide | Device | Y on a Library app: it leaves the grid, and the hidden count grows by one | |
| Levels survive a restart | Reboot | Device | Reboot run: the Pinned Apps, their order and the Hidden Apps are the same after `adb reboot` | |
| Levels survive an app that is not available | App returns | Device | Lawnicons run: pin Lawnicons, run `pm disable-user` on it, and it leaves the home screen while the store keeps it. After `pm enable` it is a Pinned App at the same place. `AppListsReviewTest` covers the store | |
| Levels survive an app update | Renamed start activity | JVM test | `HubStateTest` and `AppListsTest`: a renamed launch activity keeps its level and its place | |
| The Hub does not list itself | Atrio in the app list | Device | Instrumented test and screenshot: no list has `sh.cappyt.atrio` | |

### backdrop

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| System wallpaper as Backdrop | Live wallpaper is set | Not checked | No live wallpaper app is on the device | |
| Built-in landscape | Built-in Backdrop is selected | Device | Screenshot: the landscape fills the screen. `dumpsys window`: the window has no show-wallpaper flag | |
| Built-in landscape | Live wallpaper under the landscape | Not checked | No live wallpaper app is on the device. The flag check of the row above is the part that can run | |
| Time of day | Night | JVM test | `LandscapePaletteTest`: 23:00 gives the night palette. Debug screenshot at 23:00 | |
| Time of day | Between two times of day | JVM test | `LandscapePaletteTest`: at 21:00 each colour is between dusk and night | |
| Slow motion | A game is in the foreground | Device | `dumpsys gfxinfo`: no new frame while another app is in front for 5 s | |
| Readable interface | Bright wallpaper | JVM test | `VeilTest`: Paper text over the veil on white reaches 4.5 to 1 in both bands. The wallpaper of the owner is not changed | |
| Readable interface | Built-in landscape at each time of day | JVM test | `LandscapePaletteTest`: each palette at each text row, for each minute of the day | |
| Accent from the Backdrop | Wallpaper changes | Not checked | It needs a change of the wallpaper of the owner. The listener is read in the code review | |
| Accent from the Backdrop | Wallpaper gives no colour | JVM test | `BackdropColorsTest`: no system colours give the default accent | |

### gamepad-navigation

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| One element in focus | Screen opens | Device | Screenshot of each page at its open: one element has the focus ring | |
| Move the focus | Press right | Device | Right on the home screen: the second plate has the focus | |
| Move the focus | End of the row | Device | Right on the last plate: the log says the focus did not move, and the screenshot is the same | |
| Button map | Back on the home screen | Device | B on the home screen: the Hub stays in front | |
| Button map | Back from the Library | Device | B on the Library: the home screen shows with the focus where it was | |
| Button legend | Legend on the Library | Device | Screenshot of the Library: the legend has open, pin, hide, home and back | |
| Button legend | Controller style changes | Owner session | Task 5.4: the owner presses each button for each controller style. `KeyMapTest` covers the map of each style | |
| Touch | Tap a plate | Device | `input tap` on a Pinned App that is not in focus: the app starts | |
| Touch | Tap a legend entry | Device | `input tap` on the Library entry of the legend: the Library opens | |
| Touch | Long press a plate | Device | `input swipe` of 800 ms on a Pinned App: the options open | |
| Sound feedback | Sounds off | Device | Debug build with `sounds=false`: a move gives no sound line in `logcat -s AtrioFeedback` | |
| Haptic feedback | Haptics off | Device | Debug build with `haptics=false`: a move gives no haptic line in `logcat -s AtrioFeedback` | |

### home-screen

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Default home | Home button from another app | Device | Home role run: with `com.android.settings` in front, the Home key shows the home screen of Atrio | |
| Default home | Home button after a start from the Library | Device | Home role run: start an app from the Library, press Home, and the home screen shows | |
| Default home | Home button on a page of the Hub | Device | Home role run: Home on the Library and on the settings shows the home screen with the first Pinned App in focus | |
| Setup as default home | Root Helper works | Device | Home role run: after `pm clear` and one start, `dumpsys role` names `sh.cappyt.atrio` | |
| Setup as default home | Root Helper fails | JVM test | `HomeSetupTest`: each failure of the helper gives the message and the dialog request. The helper works on the device | |
| Setup as default home | Owner declines | JVM test | `HomeSetupTest`: no attempt at the next start after a decline | |
| Fullscreen landscape | Hub in the foreground | Device | Screenshot and `dumpsys window`: no system bar, landscape | |
| Pinned Apps dock | Pinned Apps exist | Device | Screenshot with four Pinned Apps: the four in order, then the Library plate | |
| Pinned Apps dock | No Pinned App | Device | Screenshot with no Pinned App: the Library plate and the line "Fissa un'app dalla Libreria." | |
| App in focus | Focus moves | Device | Screenshots before and after a move: the name, the line and the large plate change | |
| Start an app | App starts | Device | Confirm on a Pinned App: it is the activity in front | |
| Start an app | App was removed | Not checked | The system reports a removed app at once, and the Hub then hides it, so no press can reach it. Tested parts: `Apps.start` returns false for a component that is gone, and `Apps.isListed` is false for it (`AppsTest`, on the device). The choice of the message is one line in each page | |
| Start an app | Start is refused | Not checked | The device has no listed app whose start the system refuses. The choice of the message is one line in each page, next to the tested parts of the row above | |
| Clock | Minute changes | Device | Two screenshots across a minute change: the time changes within one second | |
| Device readings | Readings are available | Device | Instrumented test: the four readings equal the values read over adb. Screenshot of the readings row | |
| Device readings | A mode changes | Device | `fan_mode` set over adb with the home screen in front: the reading changes within 3 s. The first value is set again | |
| Device readings | Another app is in front | Device | Instrumented test: no read after the stop. `dumpsys content`: no observer of Atrio with another app in front | |
| Device readings | A reading is not available | JVM test | `DeviceValuesTest` and the review test of the readings: a value that cannot be read is hidden, and the others stay | |
| Options for the app in focus | Move a Pinned App | Device | Move right and keep, then `am force-stop` and a start: the order is the same | |
| Device button before phase 2 | Device button | Device | Y on the home screen: `com.rp.settings/com.ro.settings.activity.MainSettingsActivity` is in front | |

### hub-settings

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Settings page | Open the settings | Device | Start on the home screen: the settings page opens with its first section in focus | |
| Backdrop choice | Switch to the system wallpaper | Device | Confirm on "Sfondo di sistema": the system wallpaper is behind the Hub after the page closes. The landscape is selected again at the end | |
| Hidden Apps list | Unhide | Device | Confirm on a Hidden App: it is in the Library and not in the list | |
| App icon list | Remove an owner image | Device | Instrumented test: after the removal of an owner image the next source applies. `SettingsModelTest` covers the row | |
| Feedback switches | Switch state survives | Device | Reboot run: the sounds switch is still off after `adb reboot`. It is set on again at the end | |
| Languages | System in Italian | Device | Screenshot of each page: each label is in Italian. One screenshot with the app language `en-US` | |
| Settings stay on the device | App data is cleared | Device | Home role run: after `pm clear` the Hub starts with no Pinned App and the default settings | |
| About | Root Helper state | Device | Screenshot of the about section: the Root Helper is "Disponibile" | |
| About | Atrio is not the home app | Device | Home role run: with `com.android.launcher3` as the holder, confirm on the home app row gives the role to Atrio | |

### privacy

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| No network access | Installed package | Device | `dumpsys package sh.cappyt.atrio` on the release build: no internet permission | |
| No account and no telemetry | First start | Device | Home role run: the first start asks for no sign-in and shows the home screen | |

### root-helper

| Requirement | Scenario | Evidence | Check | Result |
|---|---|---|---|---|
| Probe | Stock firmware | Device | Instrumented test: the probe reports that the helper is available | |
| Probe | No Root Helper | JVM test | `RootShellTest`: a missing service gives "not available" and no crash | |
| One command at a time | Two requests together | JVM test | `RootShellTest`: the second command starts after the first returned | |
| One command at a time | A caller is cancelled | JVM test | `RootShellTest` and its review tests: after a cancelled caller the next request gets its result | |
| One command at a time | An earlier call is stuck | JVM test | `RootShellTest`: a new request fails at once, and the fake binder receives nothing | |
| Time limit | Helper hangs | JVM test | `RootShellTest`: the caller gets a timeout within the limit | |
| Command length | Command over the limit | JVM test | `RootShellTest`: a command over the limit never reaches the fake binder | |
| Output | Three lines of output | Device | Instrumented test: three lines come back in order | |
| Output | Command fails | Device | Instrumented test: exit code 3 comes back | |
| Output | Output with a backslash | Device | Instrumented test: `a\b` comes back the same | |
| Failure is visible | Default home setup fails | JVM test | `HomeSetupTest`: a failed command gives the message and the system dialog | |

## Frames and memory

Task 11.3 fills this section.
