# Development

## Requirements

Device:

- Retroid Pocket 6 on stock firmware, Android 13 (SDK 33). The facts are in [device-facts.md](device/device-facts.md).
- USB debugging on, and the workstation authorised in adb.

Workstation:


- JDK 21 at `/usr/lib/jvm/java-21-temurin-jdk`. `./gw` sets `JAVA_HOME` to this path when it is not set. The `java` on the path is not used.
- Android SDK at `~/Android/Sdk` (`ANDROID_HOME`) with platform 36 and build tools 36.0.0.
- `adb` from the platform tools.
- To update an Atrio from the releases: the release key, see "Signing and releases".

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

## Signing and releases

Both build types use one key, so a debug build installs over a release and keeps its data. Gradle looks for the release key in this order:

1. `ATRIO_KEYSTORE` and `ATRIO_KEYSTORE_PASSWORD`, as on GitHub Actions.
2. `~/.android/atrio-release.jks`, with the password in `~/.android/atrio-release.properties`.
3. The debug key of Android. Such a build does not install over a release.

GitHub holds the key in the secrets `ATRIO_KEYSTORE_BASE64` and `ATRIO_KEYSTORE_PASSWORD`. A secret cannot be read back, so the two files need a backup of their own. Without the key, no update installs over Atrio.

To publish a release:

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`, and commit.
2. Push a tag with the same version: `git tag v0.2.0 && git push origin v0.2.0`.

A version with a suffix, such as `0.2.0-beta.1`, becomes a pre-release: the link to the latest release in the README stays on the stable one. A beta tag can be on a branch.

The workflow `release.yml` runs the tests, builds, checks the fingerprint of the key and publishes the APK with its checksum. `ci.yml` runs the tests at each push to `main` and at each pull request, with no secret.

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

Before you install a build of phase 6 or lower over a build with clock limits, set both limits to "None" on the Device Page, or restart the console after the install. An older build does not know the limits, and the GPU limit stays until a restart.

Before you install a build of phase 4 or lower over a build with Touch Schemes, turn Game Assistant on in the Overlay section of the settings, or run the command below. The build of phase 4 removes the schemes at its first write.

```sh
adb shell pm enable com.rp.gameassistant
```

## Overlay service and setup

The Overlay needs the accessibility service `sh.cappyt.atrio/.OverlayService`. It takes the Home button from the key filter and draws the Overlay, the performance bar and the messages.

At each start, after the home role step, the Hub runs these steps through the Root Helper until they all succeed once:

1. It adds `sh.cappyt.atrio/.OverlayService` to `enabled_accessibility_services`, and keeps every other service. It sets `accessibility_enabled` to 1.
2. It grants `RECORD_AUDIO` and `POST_NOTIFICATIONS`, and runs `appops set sh.cappyt.atrio PROJECT_MEDIA allow`, so a recording starts with no system dialog.

The row "Overlay service" of the settings shows whether the service is on. Its action "Turn on" writes the list again.

While the service is on, `am force-stop sh.cappyt.atrio` and `am kill` do not end the process of Atrio. To restart it, write the list without the service, run `am force-stop sh.cappyt.atrio`, write the list with the service again, and start the Hub.

## Store

The store is `shared_prefs/hub.xml` of the app.

| Field | Default | Meaning |
|---|---|---|
| `profiles` | empty | One key `profile:<package>` for each profile, with the codec text, for example `performance=2;fan_mode=5` |
| `profileState` | none | The key `profile_state`: the active package and the values of before |
| `schemes` | empty | One key `scheme:<package>` for each scheme, with the JSON of the vendor format ([touch-schemes.md](device/touch-schemes.md)) |
| `readingsOverApps` | false | The performance bar shows over apps |
| `homeProtection` | none | The Home protection of Atrio. None until the service read the vendor setting |
| `overlaySetupDone` | false | The setup steps above succeeded |

## Hardware driver

Atrio can replace Handheld Settings (`com.rp.settings`) as the driver of the fan, the charge, the stick LEDs, the haptics, the input settings, the video output and the swap file. It does so only while that app is not installed for the user. With the app installed, also disabled, Atrio writes nothing to the hardware.

The video output with an external display is not tested. The steps need the debug build of Atrio.

```sh
tools/with-device tools/handheld-settings backup    # copies the data of the app and checks each file
tools/with-device tools/handheld-settings remove    # removes the app, restarts, and restores it when Atrio does not drive the fan
tools/with-device tools/handheld-settings restore   # brings the app back, then its data
```

- `pm uninstall -k` deletes the data of this app and each settings key that it wrote. `backup` and `remove` save both.
- Without Handheld Settings, its screens are gone: the Smart curve, the key mapping, the other controller settings and the USB dialog. The Device Page hides their rows.
- Run `restore` before you install a build from before 2026-12-23: it cannot drive the fan, and nobody would run it.
- By hand, with no build of Atrio: `adb shell cmd package install-existing --user 0 com.rp.settings`, then a restart after 14 s.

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

The test APK holds the stand-in game `sh.cappyt.atrio.standin.StandInGame`. A device check of the Overlay uses it in place of a game of the owner. It draws a moving square, logs each key, touch, motion and focus event with the tag `AtrioStandIn`, plays a 1 kHz tone with the string extra `tone=on`, and shows the string extra `label`. With the string extra `scene=on` it draws a landscape for screenshots. Remove the test APK at the end of a check: it puts an entry in the Library.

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

The tool that removes Handheld Settings has its own test, with a fake adb:

```sh
bash tools/test/handheld-settings-test.sh
```
