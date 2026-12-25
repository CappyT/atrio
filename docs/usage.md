# How to use Atrio

## Home screen

Your pinned apps are in a row. Pick one with the D-pad or the left stick and press A.

| Button | What it does |
|---|---|
| A | Start the app |
| X | Options of the app: move it, unpin it, give it its own settings |
| Y | Quick settings: performance, fan, brightness, volume, lights |
| R1 | Library, with all the other apps |
| L1 | Back to the first app |
| Start | Settings of Atrio |

In the library, X on an app lets you pin it to the home screen or hide it. The touch screen works everywhere too.

The letters are the ones printed on the console. If you switch the controller to the Xbox layout, they follow the position of an Xbox pad.

## During a game

**Hold Home** to open the settings over the game. B closes them.

On the left you find screenshot, recording, the settings of this game, the touch controls and a button to close the game. On the right are the console settings: R1 and L1 move between the two sides, and X opens the page with everything.

- Screenshots go to `Pictures/Screenshots`, recordings to `Movies/Atrio`. Recordings have the game's sound and never use the microphone.
- Some games pause while the settings are open.
- **A short press of Home** goes to the home screen. If you press it by mistake too often, turn on "Home protection" in the settings of Atrio: you then have to press it twice.
- To keep FPS, temperature and power always visible, turn on "Performance bar" in the same place.

## Settings for one game

Open the game, hold Home and choose "Edit profile". Set what you want for that game: performance, CPU and GPU limits, fan, refresh rate, controller layout, triggers. Leave the rest on "Do not change".

They apply every time you open the game, and your normal settings come back when you leave. If you change something by hand while you play, it lasts until you leave the game.

In RetroArch the settings are the same for every system, because Android sees it as one app.

## Buttons for touch-only games

1. In the settings of Atrio, under Overlay, turn off "Game Assistant". It is the stock app that does the same job, and the two can't work together. Its floating icon goes away at the next restart.
2. Open the game, hold Home and choose "Touch scheme".
3. Add a tap, a swipe or a virtual stick, choose its button, then "Place on screen" and move it with the D-pad, the stick or a finger.
4. Save. The buttons work as touches as soon as you are back in the game.

If the stock app already has a layout for that game, you find it in the list. The game has to be in landscape.

## CPU and GPU limits

On the settings page, under Performance, you can lower the maximum speed of the CPU and the GPU. The console gets cooler and quieter, and the battery lasts longer. If a game slows down, raise the limit again.

A limit never goes above the factory speed, and it goes away when you restart the console.

## Fan curve, buttons and sticks

These are on the settings page. They show up only after you remove Handheld Settings, because the two apps can't share the job.

- **Fan > Fan curve:** how fast the fan runs at each temperature in Smart mode. Left and right choose a point, up and down change it, Y restores the default. The fan always speeds up when the chip gets very hot, whatever you choose.
- **Controller:** what M1, M2 and Back do.
- **Sticks:** dead zones, calibration, and the gyroscope. With the gyroscope on, hold the button you chose and turn the console to move a stick.
- **Performance > Swap file:** 4 GB of extra, slower memory for heavy games. It needs 6 GB free and takes about a minute to turn on.

- **Sticks > Turn off the sticks:** for a stick that moves by itself. They work again after a restart.
- **Performance > Apps kept in the background:** a low number leaves more memory to a game, but the other apps start from zero more often.
- **Fan > Smart fan while charging:** turn it off to keep your own fan mode while the console charges.
- **Screen > Ultra black:** fewer blotches when the brightness is very low.
- **Screen > Hide the home bar:** removes the line at the bottom of the screen. The gestures still work.

## TV or monitor

On the settings page, under TV. These also show up only without Handheld Settings. When you connect a display, the console screen goes off, the sound goes to the TV and everything stays in landscape. You can turn off each of these.

After you change the resolution, unplug the cable and plug it in again. If the TV shows nothing, go back to "Automatic".

## Mouse mode

For apps that need a pointer. Turn it on from the "Mouse" button in the quick settings. It needs Game Assistant and Handheld Settings out of the way.

The left stick moves the pointer and the right one scrolls. A clicks, B goes back, X shows the recent apps, Y goes home, L1 and R1 zoom, L2 and R2 change the volume. To turn it off, hold Home and press "Mouse" again. It also goes off when you restart the console.

## Equalizer

On the settings page, under Sound: six presets and a curve of your own, for the sound of every app. If you already use another equalizer app, that one wins.

## Your own commands

On the settings page, under Commands, you can write a shell command and get a button for it in the quick settings. It runs as root and Atrio doesn't check it, so only use commands you understand. It is stopped after 30 seconds.

## Replace the stock apps

You don't have to do this. Atrio works next to the stock apps.

**Game Assistant.** In the settings of Atrio, under Overlay, turn off "Game Assistant". Its floating icon goes away at the next restart.

**Handheld Settings.** This app controls the fan, the charging and the lights. When it isn't there, Atrio does that job. You need a computer with `adb`.

1. In the settings of Atrio, under Overlay, check that "Overlay service" is on. Atrio can't control the fan without it.
2. Write down what you changed in Handheld Settings, such as the fan curve or the button mapping. Removing the app deletes its settings.
3. Remove it, wait 15 seconds, and restart the console:

```sh
adb shell pm uninstall -k --user 0 com.rp.settings
sleep 15
adb reboot
```

If you used "Virtual RAM Swap", turn it on again after the restart. Atrio starts it 10 seconds later, and at every start from then on:

```sh
adb shell settings put system virtual_memory_mode 1
```

4. Open the settings page of Atrio, go to Fan and choose "Sport". You should hear the fan speed up. If you don't, go back as below.

If Atrio ever stops working, a small safety process turns the fan on by itself.

### Go back

This works even if Atrio doesn't start:

```sh
adb shell cmd package install-existing --user 0 com.rp.settings
sleep 15
adb reboot
```

Game Assistant comes back from the same switch in the settings of Atrio, or with `adb shell pm enable com.rp.gameassistant`. Restart the console to see its icon again.
