# Verification

Date: 2026-12-23. Device: the Retroid Pocket 6 over adb, with Handheld Settings removed for the user and the owner present. Scripts and logs are in `.scratch/checks/p6/`.

| Point | Result | Evidence |
|---|---|---|
| Removal with `tools/handheld-settings` | Pass. The console restarted, and Atrio drove the fan and the watchdog ran. No settings key was lost | `s3-remove.log` |
| Fan modes | Pass: Off 0, Quiet 12000, Sport 25000, Custom 50% 37500 at 10200 rpm, Smart by the temperature | `s4-functions.log` |
| Screen off and on, charge | Pass with a battery state set by `dumpsys battery`. The stored mode does not change | `s4-functions.log` |
| Watchdog | Pass. With Atrio ended and the fan stopped by hand, the fan ran again after 24 s. The loop rests while Atrio works | `s5-watchdog.log` |
| Atrio killed | Pass. It came back by itself and followed the stored mode | `s6-owner.log` |
| Charge limit after a start, charge separation and the screen | Pass | `s4-functions.log` |
| Stick LEDs | Pass. The owner saw both sticks in the stored violet. The nodes do not read back | `s8-keys.log` |
| Haptic strength | Pass: 1000 at the start, 1600 for 1.0 | `s6-owner.log` |
| A, B, M1, M2, Back | Pass with the real buttons: 96, 97, 98, 101 and 4 | `s8-keys.log` |
| Swap file | Pass. A restart uses the file that exists and does not write it | `s10-why.log` |
| Device Page | Pass. The rows that open a screen of Handheld Settings do not show | `s10-sheet.png` |

The highest mean CPU temperature in the function check was 44 C. It was 56 C right after a start.

The session found three defects, all fixed:

- A restart of Atrio on the charger replaced the fan mode of the owner with Smart.
- The swap file was written at each start: the shell of the console counts with 32 bits, and the size in bytes gave 0.
- The removal deleted ten settings keys that the vendor app had written. The tool now saves them and puts them back.

One read at `sys.boot_completed` gave the fan state 0, in the same second in which `FanBootReceiver` ran. So nobody runs the fan during the start of the console.

## Not checked

- The video output with an external display: task 4.3.
- `restore` on the console: task 4.4.
- A shutdown with the charge separation on, a suspend with no cable, and a real plug and unplug of the charger.
- M1, M2 and Back with a Touch Scheme active.
- 90 C: only the tests cover the guard.
