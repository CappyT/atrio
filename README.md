# Atrio

A home screen for the Retroid Pocket 6, made to be used with the gamepad.

Your games are in front, everything else is one button away. Hold Home during a game and you get the console settings on top of it: performance, fan, brightness, screenshots, recording.

![Atrio on a Retroid Pocket 6](docs/screenshots/console.png)

## What it does

**Settings over your game.** Hold Home and change performance mode, fan or brightness without leaving the game. You also get an FPS, temperature and power bar.

![Settings over a game](docs/screenshots/overlay.png)

**Different settings for each game.** Full power for a PS2 emulator, silent fan for a GBA one. The settings change when the game starts and go back when you leave it.

![Settings of one game](docs/screenshots/app-profile.png)

**Buttons for touch-only games.** Place buttons, swipes and a virtual stick over the game, and play it with the real controls.

![Buttons mapped on a game](docs/screenshots/touch-scheme.png)

**Less heat and noise.** Put a limit on the CPU and GPU speed when a game doesn't need all of it.

![CPU and GPU limits](docs/screenshots/clock-limits.png)

There is also a page for the fan, stick lights, charge limit, controller layout and refresh rate, and you can add buttons that run your own shell commands.

Available in English, Italian, German, French, Spanish, Portuguese, Czech, Slovak, Polish and Danish.

## Will it work on my device?

Only on a **Retroid Pocket 6** with the stock Android 13 firmware. It controls the hardware of that console directly, so don't install it on anything else.

You don't need to root the console or unlock the bootloader. It's a personal project, tested on one console (firmware 1.0.0.406), and it comes with no warranty.

Atrio has no internet permission: nothing leaves the console.

## Install

There is no ready-made APK yet, so you have to build it. You need JDK 21, the Android SDK (platform 36) and `adb`, with USB debugging turned on.

```sh
git clone https://github.com/CappyT/atrio.git
cd atrio
./gw :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n sh.cappyt.atrio/.HomeActivity
```

On the first start Atrio becomes the home screen and turns on its accessibility service, which it needs to react to the Home button.

[How to use it](docs/usage.md) explains the buttons and each feature.

## Uninstall

Give the home screen back to the stock launcher, then remove Atrio:

```sh
adb shell cmd role add-role-holder android.app.role.HOME com.android.launcher3
adb uninstall sh.cappyt.atrio
```

If you removed the Handheld Settings app to let Atrio control the fan, bring it back **before** you uninstall, then restart the console. Without either of them, nothing controls the fan.

```sh
adb shell cmd package install-existing --user 0 com.rp.settings
```

## License

Atrio is free software under the [GPL-3.0](LICENSE). The font, Bricolage Grotesque, has the [SIL Open Font License](docs/design/fonts/OFL.txt).

Want to work on the code? Start from the [development notes](docs/development.md).
