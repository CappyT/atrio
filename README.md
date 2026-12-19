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

## Controls

| Button | Home screen | Library | Settings | Device Page | Device Panel |
|---|---|---|---|---|---|
| D-pad, left stick | Move focus | Move focus | Move focus | Move focus, change a value | Move focus, change a value |
| A | Start the app, or open the Library | Start the app | Open the section, change the row | Open the section, change the row | Switch a function tile, run a Command Tile |
| B, Back | Close the panel or cancel move mode | Close the options panel, or return to the home screen | Return to the menu, then close the page | Return to the menu, then close the page | Close the panel |
| X | Options panel of an app. On the Library plate: the settings of Atrio | Options panel | Remove the image on an app row | None | Open the Device Page |
| Y | Open the Device Panel | Open the Device Panel | None | None | Close the panel |
| R1 | Open the Library | None | None | None | None |
| L1 | Reset to the first Pinned App | Return to the home screen | Return to the home screen | Return to the home screen | None |
| Start | Open the settings | Open the settings | None | Open the settings | None |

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

Debug options. The debug build reads these extras of the start intent. The release build ignores them.

| Extra | Value | Effect |
|---|---|---|
| `atrio.time` | `HH:mm` | Fixes the clock |
| `atrio.page` | `home`, `library`, `settings` or `device` | Opens that page |
| `atrio.panel` | `open` | Opens the Device Panel over the home screen or the Library. It does nothing over another page |
| `atrio.set` | `key=value` | Writes a setting. Keys: `backdrop`, `icon_pack`, `sounds`, `haptics`, `setup_done`, `pinned`, `hidden` |

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n sh.cappyt.atrio/.HomeActivity -a android.intent.action.MAIN -c android.intent.category.HOME --es atrio.time 19:00 --es atrio.page library
```

The debug build logs each key event with the tag `AtrioInput`:

```sh
adb logcat -s AtrioInput
```

## Where things are

- `openspec/`: the specs and the changes in progress, `add-home-hub` and `add-device-panel`.
- `docs/`: the roadmap, the design reference and renders, the device facts, and the ADRs.
- `GLOSSARY.md`: the terms of the project.
- `app/`: the Android module.
- `tools/`: `with-device` holds the device lock for one adb sequence and pins its adb calls to the Retroid Pocket 6. It stops when adb does not see that device.

## Privacy

Atrio requests no network permission. The Gradle task `checkNoInternetPermission` fails the build when the merged manifest of the debug or the release build requests it.
