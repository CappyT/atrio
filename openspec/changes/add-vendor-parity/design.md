# Design

The vendor behaviour is in `docs/device/vendor-parity.md` and `docs/device/vendor-driver-behaviour.md`. A row "of the driver" shows only while `com.rp.settings` is not installed, through `controls(section, missing)`.

## Decisions

### Defaults that the owner can change

| Point | Default | Why |
|---|---|---|
| A falling fan curve | Not possible. The vendor allows it | A hotter chip must not get less air |
| Buttons of the mouse mode | Fixed. The vendor lets the owner choose each one | One set covers all eight functions |
| Mouse mode in the Hub | Off there | The Hub is made for the buttons |
| Start of the mouse mode | A tile in the Device Panel and a row on the page. No button combination | Holding Home is already the way in and out |
| Offsets and minimum of the gyroscope | Not shown, kept at their stored values | The vendor offset is wrong for one axis |

### Page

- New sections `Sticks` (dead zones, calibration, gyroscope), `Mouse` and `Sound`. The buttons M1, M2 and Back go in `Controller`. The menu scrolls, as the settings page does.
- New `Kind.Choice`: one line with the value between two arrows (`ValueRow`). It steps as a `Segment`. It is for a list that is too long for segments.
- The fan curve is a page of its own inside the section, as the editor of the App Profiles is.

### Fan curve

- `FanCurve` is a list of five shares in `driver`. Its text is `20,20,45,70,100` in the key `atrio_fan_curve`. A text with another count, a value outside 20 to 100, or a falling step gives the default.
- `FanRules.smart` takes the curve. Below 25 C the fan is off, above 105 C it has the share of 105 C. `FanMachine` keeps the guard at 90 C.
- Left and right choose the point, up and down change it by 5. A raise lifts the later points that are lower, and a fall lowers the earlier points that are higher. Each change applies at once. Y restores the default.

### Buttons and dead zones

- The keys are the ones of the vendor, and `InputRules` applies them already. The list of functions is the vendor list with its codes.
- Back asks for a confirm before its function goes to anything other than Back.

### Mouse mode

- The key is `atrio_mouse`, and not the vendor key: Game Assistant stops its own schemes while the vendor key is 1, and a vendor key that stays at 1 would leave Atrio with no owner of the scheme.
- `schemeFor` gives the mouse scheme for an app in front when the mode is on. It comes before the scheme of the app, and after the empty scheme of the Overlay, the lock screen and the Hub. So one queue owns all schemes.
- `MouseScheme` makes the elements: the pointer 3001 and the swipe 3003 on the two sticks, A click (3015), B back, X recent apps, Y home, L1 and R1 zoom out and in (4020, 4019), L2 and R2 volume down and up. `SchemeElement` holds each of these values already.
- The owner sets the speed of the pointer and of the scroll, 20 to 100%, and the stick of the pointer.

### Gyroscope

- `ControllerConnection` gains the codes 28 and 29. The layout is one byte, a string and seven ints. Atrio reads the config, changes the fields that it shows, and sends it back. The Controller Driver stores it, so Atrio keeps only the asked values in `atrio_gyro` and sends them at each connect.

### Switches

- Vibration strength, swap, charge power and network speed use the vendor keys.
- Swap off: `swapoff`, then the removal of the file, in `swap.sh`. A `swapoff` that fails keeps the file and the switch on.
- The forced landscape is a window of the Overlay service of 0 x 0 pixels with `screenOrientation` landscape, while `force_landscape` is 1.
- The screen that stays on is a wake lock, held while `atrio_keep_awake` names this start of the console. A screen off clears the key.

### Equalizer

- `Equalizer(0, 0)` in the process of the service, only while the equalizer is on. The bands and their range come from the effect. Off releases it.
- The presets are the vendor values, by frequency and not by index: a band takes the preset value of the nearest frequency.
- The key `atrio_equalizer` holds the state, the preset and the own curve.
- When `hasControl()` is false, another app holds the output. The page says so.

## Device checks

1. The equalizer with a track of low latency, with headphones and with Bluetooth. When it does not reach a track of low latency, the page says that some games do not use it.
2. The pointer, the click and each button of the mouse mode in the stand-in game, and the end of the mode in the Overlay, in the Hub and at a stop of the service.
3. M1, M2 and Back with 3, 4, 110 and 187. The dead zones with a virtual pad.
4. The gyroscope: the owner turns the console.
5. The fan with a changed curve, with a stop at 70 C.
6. Swap off and on. Forced landscape over a portrait app. The screen that stays on past its timeout.
7. The memory of Atrio before and after this phase.

## Risks

- The Back button without its function can lock an owner out of an app. The confirm covers the choice, and the Overlay closes an app without Back.
- The mouse scheme takes all buttons. The Overlay is the way out, because Home is never part of the scheme.
