# Input

Key codes of the Retroid Pocket 6 buttons for each controller style, and the action of Atrio for each code. The style is the vendor setting `temp_abxy_layout_mode`: 0 Xbox, 1 Retro, 2 None. The device has 1.

No line is measured yet. The owner session measures each line: the owner presses every button for each style with the debug build in front and the Punktfunk key filter on, and `adb logcat -s AtrioInput` shows the key code of each press. After the session, each line gets the measured code and loses its "not measured" mark. The key map follows the style where the codes differ.

In the table, "intended" is a code that the design or `device-facts.md` gives. It is not a measurement. "unknown" means that no document gives a code. The key map ignores the source of the event.

| Button | Style | Android key code | Atrio action | Status |
|---|---|---|---|---|
| A | Xbox | KEYCODE_BUTTON_A (96), intended | Confirm | not measured |
| A | Retro | KEYCODE_BUTTON_A (96), intended | Confirm | not measured |
| A | None | KEYCODE_BUTTON_A (96), intended | Confirm | not measured |
| B | Xbox | KEYCODE_BUTTON_B (97), intended | Back | not measured |
| B | Retro | KEYCODE_BUTTON_B (97), intended | Back | not measured |
| B | None | KEYCODE_BUTTON_B (97), intended | Back | not measured |
| X | Xbox | KEYCODE_BUTTON_X (99), intended | Options panel (home screen, Library) | not measured |
| X | Retro | KEYCODE_BUTTON_X (99), intended | Options panel (home screen, Library) | not measured |
| X | None | KEYCODE_BUTTON_X (99), intended | Options panel (home screen, Library) | not measured |
| Y | Xbox | KEYCODE_BUTTON_Y (100), intended | Open the Device Panel (home screen, Library) | not measured |
| Y | Retro | KEYCODE_BUTTON_Y (100), intended | Open the Device Panel (home screen, Library) | not measured |
| Y | None | KEYCODE_BUTTON_Y (100), intended | Open the Device Panel (home screen, Library) | not measured |
| L1 | Xbox | KEYCODE_BUTTON_L1 (102), intended | Home screen | not measured |
| L1 | Retro | KEYCODE_BUTTON_L1 (102), intended | Home screen | not measured |
| L1 | None | KEYCODE_BUTTON_L1 (102), intended | Home screen | not measured |
| R1 | Xbox | KEYCODE_BUTTON_R1 (103), intended | Library | not measured |
| R1 | Retro | KEYCODE_BUTTON_R1 (103), intended | Library | not measured |
| R1 | None | KEYCODE_BUTTON_R1 (103), intended | Library | not measured |
| L2 | Xbox | unknown | none | not measured |
| L2 | Retro | unknown | none | not measured |
| L2 | None | unknown | none | not measured |
| R2 | Xbox | unknown | none | not measured |
| R2 | Retro | unknown | none | not measured |
| R2 | None | unknown | none | not measured |
| L3 | Xbox | unknown | none | not measured |
| L3 | Retro | unknown | none | not measured |
| L3 | None | unknown | none | not measured |
| R3 | Xbox | unknown | none | not measured |
| R3 | Retro | unknown | none | not measured |
| R3 | None | unknown | none | not measured |
| Start | Xbox | KEYCODE_BUTTON_START (108), intended | Settings | not measured |
| Start | Retro | KEYCODE_BUTTON_START (108), intended | Settings | not measured |
| Start | None | KEYCODE_BUTTON_START (108), intended | Settings | not measured |
| Select | Xbox | unknown | none | not measured |
| Select | Retro | unknown | none | not measured |
| Select | None | unknown | none | not measured |
| Home | Xbox | unknown | none (system Home) | not measured |
| Home | Retro | unknown | none (system Home) | not measured |
| Home | None | unknown | none (system Home) | not measured |
| Back | Xbox | KEYCODE_BACK (4), intended | Back | not measured |
| Back | Retro | KEYCODE_BACK (4), intended | Back | not measured |
| Back | None | KEYCODE_BACK (4), intended | Back | not measured |
| M1 | Xbox | KEYCODE_BUTTON_C (98), intended | none | not measured |
| M1 | Retro | KEYCODE_BUTTON_C (98), intended | none | not measured |
| M1 | None | KEYCODE_BUTTON_C (98), intended | none | not measured |
| M2 | Xbox | KEYCODE_BUTTON_Z (101), intended | none | not measured |
| M2 | Retro | KEYCODE_BUTTON_Z (101), intended | none | not measured |
| M2 | None | KEYCODE_BUTTON_Z (101), intended | none | not measured |
| D-pad up | Xbox | Hat axis `AXIS_HAT_Y` -1, expected | Move up | injected, not pressed |
| D-pad up | Retro | Hat axis `AXIS_HAT_Y` -1, expected | Move up | injected, not pressed |
| D-pad up | None | Hat axis `AXIS_HAT_Y` -1, expected | Move up | injected, not pressed |
| D-pad down | Xbox | Hat axis `AXIS_HAT_Y` 1, expected | Move down | injected, not pressed |
| D-pad down | Retro | Hat axis `AXIS_HAT_Y` 1, expected | Move down | injected, not pressed |
| D-pad down | None | Hat axis `AXIS_HAT_Y` 1, expected | Move down | injected, not pressed |
| D-pad left | Xbox | Hat axis `AXIS_HAT_X` -1, expected | Move left | injected, not pressed |
| D-pad left | Retro | Hat axis `AXIS_HAT_X` -1, expected | Move left | injected, not pressed |
| D-pad left | None | Hat axis `AXIS_HAT_X` -1, expected | Move left | injected, not pressed |
| D-pad right | Xbox | Hat axis `AXIS_HAT_X` 1, expected | Move right | injected, not pressed |
| D-pad right | Retro | Hat axis `AXIS_HAT_X` 1, expected | Move right | injected, not pressed |
| D-pad right | None | Hat axis `AXIS_HAT_X` 1, expected | Move right | injected, not pressed |

## Measured without the owner

Measured on 2026-12-17 over adb, with events injected into the controller node (`sendevent /dev/input/event7`) and the debug build in front.

- The controller declares the D-pad as keys (`BTN_DPAD_UP`, `BTN_DPAD_DOWN`, `BTN_DPAD_LEFT`, `BTN_DPAD_RIGHT`) and as hat axes (`ABS_HAT0X`, `ABS_HAT0Y`).
- The key layout `/system/usr/keylayout/Generic.kl` has no line for the D-pad keys (544 to 547). An injected `BTN_DPAD_RIGHT` reaches the app as `KEYCODE_UNKNOWN`. So the D-pad can reach an app only as hat axes.
- The key layout maps the Linux codes 304 to 318 to `BUTTON_A`, `BUTTON_B`, `BUTTON_C`, `BUTTON_X`, `BUTTON_Y`, `BUTTON_Z`, `BUTTON_L1`, `BUTTON_R1`, `BUTTON_L2`, `BUTTON_R2`, `BUTTON_SELECT`, `BUTTON_START`, `BUTTON_MODE`, `BUTTON_THUMBL`, `BUTTON_THUMBR`.
- An injected hat value of 1 on `ABS_HAT0X`, held for 1.2 s, gives a move right at once, a second move after 0.41 s, then one move each 0.14 s, and no move after the release.
- An injected value of 32767 on `ABS_X` (the left stick) gives the same moves.
- Which Linux code each physical button sends, for each controller style, is not measured: the owner session measures it.

