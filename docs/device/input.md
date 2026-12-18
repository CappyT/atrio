# Input

Key codes of the Retroid Pocket 6 buttons for each controller style, and the action of Atrio for each code. The style is the vendor setting `temp_abxy_layout_mode`: 0 Xbox, 1 Retro, 2 None. The device has 1.

The owner pressed the buttons on 2026-12-18 in the Retro and the Xbox style, with the debug build in front, and `adb logcat -s AtrioInput` showed the key code of each press. The style None removes the built-in controller, so no button sends a code in it.

- In the Xbox style, each face button sends the code of its place on an Xbox controller. Each other button sends the same code in both styles.
- Atrio follows the key codes in each style: the button that sends `BUTTON_A` confirms, and the legend shows "A". It does not map the buttons back to their printed letters.
- The key map ignores the source of the event.

| Printed button | Code in the Retro style | Code in the Xbox style | Atrio action of the code |
|---|---|---|---|
| A | `BUTTON_A` (96) | `BUTTON_B` (97) | `BUTTON_A`: Confirm |
| B | `BUTTON_B` (97) | `BUTTON_A` (96) | `BUTTON_B`: Back |
| X | `BUTTON_X` (99) | `BUTTON_Y` (100) | `BUTTON_X`: Options panel, or the Device Page from the Device Panel |
| Y | `BUTTON_Y` (100) | `BUTTON_X` (99) | `BUTTON_Y`: Device Panel (home screen, Library) |
| L1 | `BUTTON_L1` (102) | `BUTTON_L1` (102) | Home screen |
| R1 | `BUTTON_R1` (103) | `BUTTON_R1` (103) | Library |
| L2 | `BUTTON_L2` (104) | `BUTTON_L2` (104) | None |
| R2 | `BUTTON_R2` (105) | `BUTTON_R2` (105) | None |
| L3, click of the left stick | `BUTTON_THUMBL` (106) | Not pressed | None: Atrio takes the code |
| R3, click of the right stick | Not pressed | `BUTTON_THUMBR` (107) | None: Atrio takes the code |
| Start | `BUTTON_START` (108) | `BUTTON_START` (108) | Settings |
| Select | `BUTTON_SELECT` (109), then `MENU` (82) from the platform | The same | None |
| M1 | `BUTTON_C` (98) | `BUTTON_C` (98) | None |
| M2 | `BUTTON_Z` (101) | `BUTTON_Z` (101) | None |
| Volume up, volume down | `VOLUME_UP` (24), `VOLUME_DOWN` (25), from a keyboard source | The same | None: the system changes the volume |
| D-pad | No key code: a motion event moves the focus | The same | Move |
| Left stick | No key code: a motion event moves the focus | The same | Move |
| Right stick | No key code | The same | None: Atrio reads no axis of the right stick |

Notes on the measurement:

- When an app does not handle `BUTTON_THUMBL` or `BUTTON_THUMBR`, the platform sends `DPAD_CENTER`, which confirms. Atrio takes both codes, so a click of a stick does nothing.
- The log shows the action of a move and not its source. So the session does not tell the D-pad from a stick, or the left stick from the right stick. The section below has the injected values for the hat axes and for `ABS_X`.
- The Home button and the Back button of the device were not pressed in the session. The system handles Home. `KEYCODE_BACK` (4) goes back in Atrio.
- L3 was not pressed in the Xbox style, and R3 was not pressed in the Retro style. The key layout gives both codes for each style (see below).

## Measured without the owner

Measured on 2026-12-17 over adb, with events injected into the controller node (`sendevent /dev/input/event7`) and the debug build in front.

- The controller declares the D-pad as keys (`BTN_DPAD_UP`, `BTN_DPAD_DOWN`, `BTN_DPAD_LEFT`, `BTN_DPAD_RIGHT`) and as hat axes (`ABS_HAT0X`, `ABS_HAT0Y`).
- The key layout `/system/usr/keylayout/Generic.kl` has no line for the D-pad keys (544 to 547). An injected `BTN_DPAD_RIGHT` reaches the app as `KEYCODE_UNKNOWN`. So the D-pad can reach an app only as hat axes.
- The key layout maps the Linux codes 304 to 318 to `BUTTON_A`, `BUTTON_B`, `BUTTON_C`, `BUTTON_X`, `BUTTON_Y`, `BUTTON_Z`, `BUTTON_L1`, `BUTTON_R1`, `BUTTON_L2`, `BUTTON_R2`, `BUTTON_SELECT`, `BUTTON_START`, `BUTTON_MODE`, `BUTTON_THUMBL`, `BUTTON_THUMBR`.
- An injected hat value of 1 on `ABS_HAT0X`, held for 1.2 s, gives a move right at once, a second move after 0.41 s, then one move each 0.14 s, and no move after the release.
- An injected value of 32767 on `ABS_X` (the left stick) gives the same moves.

