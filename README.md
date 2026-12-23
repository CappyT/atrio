# Atrio

Atrio is the Hub of one Retroid Pocket 6: the fullscreen home app, package `sh.cappyt.atrio`. It shows the Pinned Apps in a dock, lists the other apps in the Library, has a settings page for itself, and has the Device Panel and the Device Page for the Device Functions. The terms are in the [glossary](GLOSSARY.md).

Phase 1 holds the home screen, the Library, the Hidden Apps, one-colour icons, the Backdrop, gamepad navigation with sound and haptics, and a Root Helper client. Phase 2 adds the Device Panel, the Device Page and the Command Tiles. The other phases are in the [roadmap](docs/roadmap.md).

![Home screen](docs/design/screens/1-home.png)

## Requirements

Device:

- Retroid Pocket 6 on stock firmware, Android 13 (SDK 33). The facts are in [device-facts.md](docs/device/device-facts.md).
- USB debugging on, and the workstation authorised in adb.

Workstation:

- JDK 21 at `/usr/lib/jvm/java-21-temurin-jdk`. `./gw` sets `JAVA_HOME` to this path when it is not set. The `java` on the path is not used.
- Android SDK at `~/Android/Sdk` (`ANDROID_HOME`) with platform 36 and build tools 36.0.0.
- `adb` from the platform tools.
- The debug key `~/.android/debug.keystore`. Both build types use it.

## Build

`./gw` is the only way to run Gradle. It keeps temporary files in `.scratch/` and runs one build at a time.

```sh
./gw :app:assembleRelease
./gw :app:assembleDebug
```

- `release` is minified and not debuggable. Use it on the device: Compose is slow in a debuggable build.
- `debug` is for tests and checks. It has the debug options of the start intent.

The APK files:

- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/apk/debug/app-debug.apk`

## Install and start

```sh
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -n sh.cappyt.atrio/.HomeActivity -a android.intent.action.MAIN -c android.intent.category.HOME
```

At the first start with a new store, Atrio takes the home role:

1. It runs `cmd role add-role-holder android.app.role.HOME sh.cappyt.atrio` through the Root Helper.
2. When that fails, it shows a message that names the failure, then the role dialog of the system. Confirm the dialog with one tap.

Atrio does this once. It does not ask again after a start, also when you decline the dialog. The About section of the settings shows the holder and has a row that runs the steps again.

Read the holder of the home role:

```sh
adb shell dumpsys role | grep -A1 "name=android.app.role.HOME"
```

## Roll back

Give the home role to Quickstep, the stock launcher:

```sh
adb shell cmd role add-role-holder android.app.role.HOME com.android.launcher3
```

Android 13 has no `cmd role` command that reads a holder. Read it with the `dumpsys role` command above: the line `holders=` names the app.

Remove Atrio. An uninstall alone can show a chooser, because ES-DE is also a home app: run the rollback command first.

```sh
adb uninstall sh.cappyt.atrio
```

Quickstep stays enabled in every phase.

Before you install a build of phase 2 or 1 over a build with the Overlay, take the Overlay service out of the list and give the Home protection back to the vendor. The first command writes the list without `sh.cappyt.atrio/.OverlayService`: read the list first and keep every other service. Run the second command only when the Home protection of Atrio was on.

```sh
adb shell settings get secure enabled_accessibility_services
adb shell settings put secure enabled_accessibility_services '<the list without sh.cappyt.atrio/.OverlayService>'
adb shell settings put system prevent_press_home_accidentally 1
```

Before you install a build of phase 3 over a build with App Profiles, go home, so no profile is active and the device holds the values of before. The build of phase 3 removes every store key that it does not know at its first write, so the profiles are lost.

Before you install a build of phase 6 or lower over a build with clock limits, set both limits to "Nessuno" on the Device Page, or restart the console after the install. An older build does not know the limits, and the GPU limit stays until a restart.

Before you install a build of phase 4 or lower over a build with Touch Schemes, turn Game Assistant on in the Overlay section of the settings, or run the command below. The build of phase 4 removes the schemes at its first write.

```sh
adb shell pm enable com.rp.gameassistant
```

## Give the home role back to Atrio

```sh
adb shell cmd role add-role-holder android.app.role.HOME sh.cappyt.atrio
```

## Device Panel

The Device Panel is a layer over the home screen or the Library. Y opens it. Back, Y or a tap outside it closes it, and X closes it and opens the Device Page.

It has the performance mode, the fan mode, the brightness slider, the volume slider, and a grid of tiles. The tiles are the stick LEDs, the refresh rate, the charge limit and the Command Tiles. A change applies at once. The panel reads the device only while it is open.

## Device Page

The Device Page holds each Device Function: Performance, Fan, Lights, Battery, Controller, Screen and Commands. Open it with X in the Device Panel. Some rows open a vendor screen, such as the Smart fan curve and the controller test.

## Command Tiles

A Command Tile runs a shell command that the owner writes in the Commands section of the Device Page. The tile has a name, a glyph and a command.

- The command runs as root through the Root Helper. Atrio does not check it.
- A run ends after 30 s at most. The device ends the command and its child processes.
- One command runs at a time. A tile that runs shows a ring.
- A run starts only when the owner confirms the tile. The row of the tile shows the last result, and the editor shows the last output (4000 characters at most).
- A command can have several lines, and has no length limit.

## Overlay

The Overlay is a layer over the app in front. A long press of the Home button opens it. It does not open over the Hub or the lock screen.

- The performance bar sits at the top left. The session panel sits at the bottom left, and the Device Panel at the right.
- The session panel has six rows: Resume, Screenshot, Record, Edit profile, Touch scheme and Close app.
- Screenshot saves a PNG to `Pictures/Screenshots`, with no part of the Overlay in it.
- Record saves an MP4 with the sound of the apps to `Movies/Atrio`. The file has no frame of the Overlay. Record again, or the action of the notification, stops it. A screen off or less than 500 MB free also stops it.
- Close app stops the app at the first confirm and shows the home screen.
- X in the Device Panel opens the Device Page. B on that page brings the app back to the front.

The app below the Overlay loses the focus and gets no key. A game that pauses on a focus loss pauses.

## Performance bar

The performance bar shows the frame rate, the CPU load, the memory in use, the temperature, the power and the clock. During a recording it starts with a red mark and the time of the recording. The switch "Performance bar" in the Overlay section of the settings keeps the bar over each app while the Overlay is closed. The bar takes no touch and no key.

## Home button and Home protection

- A short press of Home over an app shows the home screen.
- With the Home protection on, the first short press shows "Press Home again to go home", and a second press within 2 s goes home.
- The switch "Home protection" in the Overlay section of the settings turns it on and off.
- The vendor setting `prevent_press_home_accidentally` swallows the first press before Android, so the long press would never arrive. While the Overlay service is on, Atrio keeps the value of that setting as its own Home protection, and holds the setting at 0. When the service goes off, Atrio gives the value back.

## Overlay service and setup

The Overlay needs the accessibility service `sh.cappyt.atrio/.OverlayService`. It takes the Home button from the key filter and draws the Overlay, the performance bar and the messages.

At each start, after the home role step, the Hub runs these steps through the Root Helper until they all succeed once:

1. It adds `sh.cappyt.atrio/.OverlayService` to `enabled_accessibility_services`, and keeps every other service. It sets `accessibility_enabled` to 1.
2. It grants `RECORD_AUDIO` and `POST_NOTIFICATIONS`, and runs `appops set sh.cappyt.atrio PROJECT_MEDIA allow`, so a recording starts with no system dialog.

The row "Overlay service" of the settings shows whether the service is on. Its action "Turn on" writes the list again.

Store fields of this phase:

| Field | Default | Meaning |
|---|---|---|
| `readingsOverApps` | false | The performance bar shows over apps |
| `homeProtection` | none | The Home protection of Atrio. None until the service read the vendor setting |
| `overlaySetupDone` | false | The setup steps above succeeded |

While the service is on, `am force-stop sh.cappyt.atrio` and `am kill` do not end the process of Atrio. To restart it, write the list without the service, run `am force-stop sh.cappyt.atrio`, write the list with the service again, and start the Hub.

## App Profiles

An App Profile holds values for one app: the performance mode, the fan mode with the speed of the custom mode, the refresh rate, the controller style and the trigger mode. Each value can be "Non cambiare". Brightness and volume are never in a profile.

- When an app with a profile comes in front, Atrio remembers the values that the device holds, then writes the values of the profile that differ. It writes the controller style first, and waits 300 ms after a performance write before the fan.
- When the app leaves for the Hub or for an app with no profile, the values of before return. From one app with a profile to another, the second profile applies over the values of before.
- A change that the owner makes during a profile lasts until the app leaves. Only the editor changes a profile.
- The Device Page opened from the Overlay keeps the profile until the app is in front again.
- Profiles need the Overlay service. When the service goes off, the values of before return.
- A profile belongs to the Android package: RetroArch has one profile for every core.

The editor shows each value with "Non cambiare". The speed row shows only with the custom fan mode. Three ways open it:

- "Modifica profilo" in the session panel of the Overlay, for the app in front. The session panel names the profile under the app.
- "Profilo app" in the options of an app on the home screen or in the Library.
- The section "Profili app" of the Device Page, which lists every profile.

A new profile starts at the values that the device holds. Set a row to "Non cambiare" to leave that value alone.

Store fields of this phase:

| Field | Default | Meaning |
|---|---|---|
| `profiles` | empty | One key `profile:<package>` for each profile, with the codec text, for example `performance=2;fan_mode=5` |
| `profileState` | none | The key `profile_state`: the active package and the values of before |

## Hardware driver

Atrio can replace Handheld Settings (`com.rp.settings`) as the driver of the fan, the charge, the stick LEDs, the haptics, the input settings, the video output and the swap file. It does so only while that app is not installed for the user. With the app installed, also disabled, Atrio writes nothing to the hardware.

The change is not verified on the console yet: see `openspec/changes/add-hardware-driver/verification.md`. The steps need the debug build of Atrio.

```sh
tools/with-device tools/handheld-settings backup    # copies the data of the app and checks each file
tools/with-device tools/handheld-settings remove    # removes the app, restarts, and restores it when Atrio does not drive the fan
tools/with-device tools/handheld-settings restore   # brings the app back, then its data
```

- `pm uninstall -k` deletes the data of this app. Always run `backup` first.
- Run `restore` before you install a build of phase 5 or lower: it has no driver, and nobody would run the fan.
- By hand, with no build of Atrio: `adb shell cmd package install-existing --user 0 com.rp.settings`, then a restart after 14 s.

## Clock limits

The Device Page, section "Prestazioni", and each App Profile can lower the highest CPU and GPU clocks. The CPU limits are 2.5, 2.1 and 1.6 GHz, named after the fastest core. The GPU limits are 550, 475, 401 and 295 MHz. No limit goes above the factory clocks, and a restart ends it.

The vendor clears the CPU limit when an app starts. The Overlay service writes it again within some seconds, so with the service off a CPU limit does not last.

## Touch Schemes

A Touch Scheme turns the buttons and sticks into touches, for an app with no gamepad support. Each app has at most one scheme. Its elements are a tap, a swipe in four directions and a virtual stick. A button that the scheme does not hold stays a button.

Atrio sends a scheme only while the vendor app Game Assistant is off, because Game Assistant replaces the scheme of any other app. The row "Game Assistant" in the Overlay section of the settings turns it off and on. Its floating icon and its drawer go at the next restart of the console, and they come back one restart after you turn it on.

- "Schema touch" in the session panel opens the editor over the game. The markers show each element at its place.
- "Posiziona" hides the panels. The D-pad, the stick or a finger moves the marker, A keeps the place and B restores the old one.
- The editor lists the schemes that Game Assistant ships for the app. It reads them from the installed APK, also while Game Assistant is off.
- Work with no save stays in the editor of that app until Atrio restarts.
- The scheme applies when the app is in front and the Overlay is closed. In the Hub, in the Overlay and on the lock screen the buttons are buttons.
- The app must be in landscape.

Store field of this phase: `schemes`, one key `scheme:<package>` for each scheme, with the JSON of the vendor format. The facts of the format are in [touch-schemes.md](docs/device/touch-schemes.md).

## Controls

| Button | Home screen | Library | Settings | Device Page | Device Panel | Overlay |
|---|---|---|---|---|---|---|
| D-pad, left stick | Move focus | Move focus | Move focus | Move focus, change a value | Move focus, change a value | Move focus in the panel in focus, change a value of the Device Panel |
| A | Start the app, or open the Library | Start the app | Open the section, change the row | Open the section, change the row | Switch a function tile, run a Command Tile | Run the session row, or the action of the Device Panel |
| B, Back | Close the panel or cancel move mode | Close the options panel, or return to the home screen | Return to the menu, then close the page | Return to the menu, then close the page | Close the panel | Close the Overlay |
| X | Options panel of an app. On the Library plate: the settings of Atrio | Options panel | Remove the image on an app row | None | Open the Device Page | With the Device Panel in focus: open the Device Page |
| Y | Open the Device Panel | Open the Device Panel | None | None | Close the panel | Close the Overlay |
| R1 | Open the Library | None | None | None | None | Focus to the Device Panel |
| L1 | Reset to the first Pinned App | Return to the home screen | Return to the home screen | Return to the home screen | None | Focus to the session panel |
| Start | Open the settings | Open the settings | None | Open the settings | None | None |
| Home | Nothing more | Return to the home screen | Return to the home screen | Return to the home screen | None | Close the Overlay and show the home screen |

On the Library, the options panel of an app lists "Pin to Home", "Hide" and "App info". A long press on a plate opens it too.

The letters of the table are the letters of the key codes. In the Retro style they are the letters printed on the device. In the Xbox style the face buttons act by their place, as on an Xbox controller. A click of a stick does nothing. [input.md](docs/device/input.md) lists the measured code of each button for each controller style.

## End of a device script

A device script ends in the same state on each exit path:

- The build of the owner is installed. `CLAUDE.md` names its file under `.scratch/keep/` of the main checkout.
- Atrio is the holder of the home role: `adb shell cmd package resolve-activity -c android.intent.category.HOME -a android.intent.action.MAIN` names `sh.cappyt.atrio`.
- Each device setting has the value that it had before the script.
- The screen is off: `adb shell input keyevent KEYCODE_SLEEP`.

A release build of a branch never stays on the device. Never run `pm clear sh.cappyt.atrio` or `adb uninstall sh.cappyt.atrio` as a step of a script: the store of the owner holds the Pinned Apps.

## Tests

JVM tests:

```sh
./gw :app:testDebugUnitTest
```

Instrumented tests, on the device, with the debug build. `connectedDebugAndroidTest` removes the app and its store from the device at its end, so the home role goes back to another app. `./gw` takes the device lock for it.

```sh
./gw :app:connectedDebugAndroidTest
```

The test APK holds the stand-in game `sh.cappyt.atrio.standin.StandInGame`. A device check of the Overlay uses it in place of a game of the owner. It draws a moving square, logs each key, touch, motion and focus event with the tag `AtrioStandIn`, plays a 1 kHz tone with the string extra `tone=on`, and shows the string extra `label`. Remove the test APK at the end of a check: it puts an entry in the Library.

```sh
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am start -n sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame --es label 'check'
adb uninstall sh.cappyt.atrio.test
```

Debug options. The debug build reads these extras of the start intent. The release build ignores them.

| Extra | Value | Effect |
|---|---|---|
| `atrio.time` | `HH:mm` | Fixes the clock |
| `atrio.page` | `home`, `library`, `settings` or `device` | Opens that page |
| `atrio.panel` | `open` | Opens the Device Panel over the home screen or the Library. It does nothing over another page |
| `atrio.set` | `key=value` | Writes a setting. Keys: `backdrop`, `icon_pack`, `sounds`, `haptics`, `setup_done`, `pinned`, `hidden`, `readings_over_apps`, `home_protection` (`true`, `false` or `null`), `overlay_setup_done`, `profile:<package>` (codec text or `null`), `profile_state` (`null` only), `scheme:<package>` (JSON or `null`) |

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n sh.cappyt.atrio/.HomeActivity -a android.intent.action.MAIN -c android.intent.category.HOME --es atrio.time 19:00 --es atrio.page library
```

The debug build logs each key event with the tag `AtrioInput`:

```sh
adb logcat -s AtrioInput
```

## Where things are

- `openspec/`: the specs, the changes in progress `add-app-profiles` and `add-touch-schemes`, and the archived changes of phases 1, 2 and 3.
- `docs/`: the roadmap, the design reference and renders, the device facts, and the ADRs.
- `GLOSSARY.md`: the terms of the project.
- `app/`: the Android module.
- `tools/`: `with-device` holds the device lock for one adb sequence and pins its adb calls to the Retroid Pocket 6. It stops when adb does not see that device.

## Privacy

Atrio requests no network permission. The Gradle task `checkNoInternetPermission` fails the build when the merged manifest of the debug or the release build requests it.

A recording holds the sound of the apps and never the microphone. The `RECORD_AUDIO` permission is the permission that Android asks for the capture of app sound. Screenshots and recordings stay in the shared storage of the device.
