# Atrio

Atrio is the Hub of one Retroid Pocket 6: the fullscreen home app, package `sh.cappyt.atrio`. It shows the Pinned Apps in a dock, lists the other apps in the Library, and has a settings page for itself. The terms are in the [glossary](GLOSSARY.md).

Phase 1 holds the home screen, the Library, the Hidden Apps, one-colour icons, the Backdrop, gamepad navigation with sound and haptics, and a Root Helper client. The other phases are in the [roadmap](docs/roadmap.md).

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

## Controls

| Button | Home screen | Library | Settings |
|---|---|---|---|
| D-pad, left stick | Move focus | Move focus | Move focus |
| A | Start the app, or open the Library | Start the app | Open the section, change the row |
| B, Back | Close the panel or cancel move mode | Return to the home screen | Return to the menu, then close the page |
| X | Options panel | Pin the app | Remove the image on an app row |
| Y | Device button (Handheld Settings) | Hide the app | None |
| R1 | Open the Library | None | None |
| L1 | Reset to the first Pinned App | Return to the home screen | Return to the home screen |
| Start | Open the settings | Open the settings | None |

The key codes of the physical buttons are not measured yet. The table follows the intended map of the design. [input.md](docs/device/input.md) lists each button for each controller style with its status.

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
| `atrio.page` | `home`, `library` or `settings` | Opens that page |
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

- `openspec/`: the specs and the change in progress, `add-home-hub`.
- `docs/`: the roadmap, the design reference and renders, the device facts, and the ADRs.
- `GLOSSARY.md`: the terms of the project.
- `app/`: the Android module.
- `tools/`: `with-device` holds the device lock for one adb sequence.

## Privacy

Atrio requests no network permission. The Gradle task `checkNoInternetPermission` fails the build when the merged manifest of the debug or the release build requests it.
