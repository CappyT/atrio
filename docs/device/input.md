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
| X | Xbox | KEYCODE_BUTTON_X (99), intended | Options | not measured |
| X | Retro | KEYCODE_BUTTON_X (99), intended | Options | not measured |
| X | None | KEYCODE_BUTTON_X (99), intended | Options | not measured |
| Y | Xbox | KEYCODE_BUTTON_Y (100), intended | Secondary action | not measured |
| Y | Retro | KEYCODE_BUTTON_Y (100), intended | Secondary action | not measured |
| Y | None | KEYCODE_BUTTON_Y (100), intended | Secondary action | not measured |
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
| D-pad up | Xbox | KEYCODE_DPAD_UP (19), intended | Move up | not measured |
| D-pad up | Retro | KEYCODE_DPAD_UP (19), intended | Move up | not measured |
| D-pad up | None | KEYCODE_DPAD_UP (19), intended | Move up | not measured |
| D-pad down | Xbox | KEYCODE_DPAD_DOWN (20), intended | Move down | not measured |
| D-pad down | Retro | KEYCODE_DPAD_DOWN (20), intended | Move down | not measured |
| D-pad down | None | KEYCODE_DPAD_DOWN (20), intended | Move down | not measured |
| D-pad left | Xbox | KEYCODE_DPAD_LEFT (21), intended | Move left | not measured |
| D-pad left | Retro | KEYCODE_DPAD_LEFT (21), intended | Move left | not measured |
| D-pad left | None | KEYCODE_DPAD_LEFT (21), intended | Move left | not measured |
| D-pad right | Xbox | KEYCODE_DPAD_RIGHT (22), intended | Move right | not measured |
| D-pad right | Retro | KEYCODE_DPAD_RIGHT (22), intended | Move right | not measured |
| D-pad right | None | KEYCODE_DPAD_RIGHT (22), intended | Move right | not measured |
