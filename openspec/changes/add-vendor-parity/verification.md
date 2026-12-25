# Verification

Date: 2026-12-23. Device: the Retroid Pocket 6 over adb, with Handheld Settings removed and the debug build. Scripts and logs are in `.scratch/checks/p8/`. Each script ended with the published build 0.1.0 and every key as before.

| Check of the design | Result | Evidence |
|---|---|---|
| 1 Equalizer | Pass on the effect list: one effect on session 0 while it is on, none while it is off, and a new one 29 s after a kill of the audio server | `s4-swap.log` |
| 2 Mouse mode | Pass with a virtual pad. The stick moved the pointer and A clicked at its place. The empty scheme in the Overlay, in the Hub and at a stop of the service, and the mode off when Game Assistant goes on | `s2-mouse.log` |
| 3 Dead zones | The Controller Driver holds the values that the page writes. A virtual pad does not go through a dead zone, so the effect on the game is open | `s3-switches.log`, `s4-swap.log` |
| 5 Fan curve | Pass from the buttons to the key, and a curve at 100% gave the duty 50000 | `s1-pages.log` |
| 6 Swap file | Pass. Off removed the file and freed 4 GB in about 3 s. On created it in 58 s | `s4-swap.log` |
| 6 Landscape, screen that stays on | The window of the landscape comes and goes. The wake lock is held, and a screen off ends it | `s3-switches.log` |
| 8 Calibration | Pass. The row opens the screen, and Back returns to Atrio | `s3-switches.log` |

The code review gave 6 findings, 3 of them important. All are fixed, with a test for each one that a JVM test can show.

## Not checked

- With the hands of the owner: M1, M2 and Back with another function, the dead zones, the gyroscope, the vibration strength.
- The equalizer by ear, and with a track of low latency.
- The landscape over a real portrait app, and the screen that stays on past its timeout.
- The mouse mode on the lock screen and after a restart. The JVM tests cover both.
- The charge power, and the network speed in the status bar.
- The memory of Atrio before and after this phase.
- The device checks 12 to 16: Ultra Black, the home bar, the limit of cached apps, the sticks off, and everything under TV.
- The smart fan while charging, off, with a real charge. The music at startup, with a restart.
