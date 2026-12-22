# Touch Schemes

How the [Controller Driver](controller-driver.md) takes a Touch Scheme, and how [Game Assistant](game-assistant.md) writes one. Every fact here is decompiled from firmware `RP6_V1.0.0.406`, unless a line says "measured". Paths are under `.scratch/re/jadx/`.

## The call

- Code 4 sets the scheme: the interface token, an int 1, the scheme, and a reply with only the exception header (`RsMapping/sources/n0/a.java`). A null scheme makes the driver copy a null object, so a client never sends one.
- Code 5 returns the current scheme as sent, with no fallback element: the exception header, an int 1, and the scheme.
- Code 7 lifts every held input. It is a one-way call with only the token.
- The driver copies the scheme and adds each element of its fallback config whose input name the scheme does not hold (`RsMapping/sources/com/ro/mapping/core/AppMapping.java:211-218`, `RsMapping/sources/q0/d.java`). The fallback holds the two sticks, the D-pad, L1 to L3, R1 to R3, SELECT, START and HOME (`StandardGamepadConfig.java:16-30`). Handheld Settings adds M1, M2 and BACK with code 6 (`RPSettings/sources/L1/b.java:26-29`). No fallback names A, B, X or Y: an empty scheme gives the plain gamepad today, so the native engine must pass them through. A button that a scheme does not hold also stays a button: B reached the game as key 97 while A was a tap (measured 2026-12-22, `s5-touches.log`).
- The driver keeps the last scheme until the next call. It does not follow the app in front, and it does not watch the client: a scheme stays when the client dies.

## Parcel layout

The order of the fields, from `writeToParcel` in `RsMapping/sources/com/ro/mapping/base/config/`. A flag is one `writeByte`, a list is a `writeTypedList`, and a map is a `writeMap`.

| Object | Fields |
|---|---|
| Scheme | string `id`, map `titles`, map `descriptions`, flag `builtIn`, flag `readOnly`, int `type`, float `alpha`, int `toolbarLocation`, long `createdTime`, long `lastModifiedTime`, int `version`, string `packageName`, lists of sticks, keys, macros, mice |
| Element (the start of each stick and key) | string `name`, int `type`, int `touchCenter`, int `touchRadius`, int `sensitivity`, flag `hideFromUi` |
| Key | element, int `targetCode`, int `speed`, int `width`, int `duration`, int `combType`, flags `exclusiveJoystick`, `reverseJoystick`, `reverseJoystick1`, `followTouchIndicatorPosition`, float `minEffectiveRadiusPercentage`, string `macroName`, string `macroCancellationKey` |
| Stick | element, int `speed`, int `duration`, int `mouseMode`, flags `reverseJoystick`, `reverseJoystick1`, int `swipeData`, float `minEffectiveRadiusPercentage`, flag `followTouchIndicatorPosition` |

- `swipeData` is `swipeUpOut * 1000000 + swipeUpScale * 1000 + swipeUpPercentage`.
- `downloadCount` of the JSON is not in the parcel.

## Units

- `touchCenter` is `x * 10000 + y`. `x` is a share of the long side and `y` a share of the short side, each from 0 to 9999 (`GameAssistant/sources/com/ro/mapping/base/utils/Converter.java`).
- `touchRadius` is a share of the short side, on the same scale.
- `sensitivity` is `(sx * 100) * 10000 + sy * 100`. The value 1000100 is 100% on both axes.

## Types that the vendor editor writes

| Element | Type | Values |
|---|---|---|
| Tap: holds the touch while the button is down | 4001 | Radius 0 |
| Turbo tap | 4002 | `duration` in ms, 16 to 500, default 100 |
| Tap at press, tap at release | 4003, 4004 | `duration` in ms, 20 to 1000, default 100 |
| Swipe up, down, left, right | 4011, 4012, 4013, 4014 | `width` from 20 to 300, default 50 |
| Virtual stick | 5001 as a stick | Radius default 1500, about 460 to 4600. `minEffectiveRadiusPercentage` default 0 |
| Camera | 5006 as a stick, 5006 to 5008 as a key | Radius default 1500, sensitivity |
| Skill with a direction | 5004 as a stick, 5001 to 5003 as a key | Radius 500 to 5000 |
| Gamepad button | 2001 to 2004 as a key | `targetCode` |
| Gamepad stick, D-pad | 2001 to 2003 as a stick | |
| Cancel skill, view map | 5004, 5005 as a key | `speed` for the map |

The names of the inputs are `A`, `B`, `X`, `Y`, `L1`, `L2`, `L3`, `R1`, `R2`, `R3`, `UP`, `DOWN`, `LEFT`, `RIGHT`, `SELECT`, `START`, `M1`, `M2`, `HOME`, `BACK`, `LEFT_JOYSTICK` and `RIGHT_JOYSTICK` (`RsMapping/sources/com/ro/mapping/base/protocol/InputId.java`). The vendor editor can also join two inputs in one name, such as `A+B`.

`width` is the length of the swipe in pixels: 20, 100 and 300 gave 20, 100 and 300 pixels (measured 2026-12-22, `s5-touches.log`, `s7-rest.log`).

## Built-in schemes

- 84 JSON files in `assets/configs/` of the Game Assistant APK, 320 kB, one scheme each. A file can start with a byte order mark.
- Each names its package in `packageName`. Four packages have more than one file.
- They use the key types 4001, 4003, 4004, 5003, 5004, 5005 and 5006 and the stick types 5001 and 5006. None has a macro or a mouse entry.
- An app reads them through `PackageManager.getResourcesForApplication`, with no root.

## Scheme of the app in front in Game Assistant

- At a change of the app in front, Game Assistant picks the scheme of the package, else its default scheme, else the empty scheme with the id `empty`. It reads the current scheme with code 5 and sends its own only when the ids differ (`GameAssistant/sources/com/ro/gameassistant/service/AppConfigService.java`, method `f`).
- Game Assistant sends nothing while `global_gamepad_to_mouse_mode` is 1, and the empty scheme while `key_adapter_enable` is 0 (same method).
- So Game Assistant replaces the scheme of any other client at the next change of the app in front. Two owners of the scheme cannot work together.
- While one of its editor views shows, Game Assistant sends the empty scheme, so the buttons work in the editor.
- The owner stored no scheme: `config_list` holds only the scheme `empty` (measured 2026-12-21, `.scratch/checks/p4-1.1/backup/configs.db`).

## Mouse mode of Handheld Settings

Handheld Settings sends code 4 too. When `global_gamepad_to_mouse_mode` goes to 1 it sends a scheme that turns the gamepad into a mouse, and again at each unlock. When the key goes to 0 it sends the empty scheme (`RPSettings/sources/com/ro/settings/trigger/B.java:179-199`, `MouseModeScreenTrigger.java:32-46`).

## Measured on the device

Measured on 2026-12-22 with the stand-in game and the scripts of `.scratch/checks/p5/`.

- Code 4 from the app process works, and code 5 gives the same elements back.
- Game Assistant is persistent. Its process and its windows stay after `pm disable-user`, `am force-stop` does not end it, and Android starts it again after a `kill`. While it is disabled it sent no scheme at a change of the app in front, at the close of the Overlay or at the unlock. After a restart its process runs with no window, and the schemes of Atrio apply (measured 2026-12-23, `s12-restart.log`).
- Android writes the disabled state to the disk some seconds late. An `adb reboot` 1 s after `pm disable-user` lost it, and the app was on again after the start. With 14 s between them it stayed (measured 2026-12-23, `s12-restart.log`).
- `pm enable` with no restart since the disable leaves its three services as they were. After a restart with the app disabled, its floating icon needs `pm enable` and one more restart.
- The Controller Driver takes over any gamepad that appears in `/dev/input`: it hides the device and makes a copy of it that passes through the scheme. So the shell command `uinput` can make a virtual pad whose presses go through the mapping. `.scratch/checks/p5/pad.sh` does it.
- `injectEvents` (code 8) and a write into `/dev/input/event7` do not go through the scheme.
- With a stick held, the change to the empty scheme lifts the touch.
- When a USB cable is plugged, Handheld Settings shows the dialog "Use USB for". It holds the focus over the app in front until someone closes it.
