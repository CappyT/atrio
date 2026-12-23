# Verification

Date: 2026-12-22 and 2026-12-23. Device: the Retroid Pocket 6 over adb, with the stand-in game. The scripts and logs are in `.scratch/checks/p5/`. A press marked "pad" comes from a virtual gamepad that goes through the Controller Driver. Each script ended with the start state: the phase 4 candidate, Game Assistant on, every setting as before.

## Device checks of the design

| Check | Result | Evidence |
|---|---|---|
| 1 Parcel | Pass. Code 5 gives back each element that code 4 sent | `s3-mapping-scheme.txt` |
| 2 Tap, swipe, stick, free button | Pass with the pad. A gave a touch at 7995, 2997 for the place 8000, 3000. B stayed key 97 | `s5-touches.log` |
| 3 Overlay, Hub, Home | Pass. The empty scheme in both, the scheme again after the close | `s4-diagnose.log`, `s3-mapping.log` |
| 4 Game Assistant off and on | Pass, with one limit: its windows stay until the next restart. The two writes of Handheld Settings at the screen off were not measured again | `s3-mapping.log`, `s6-editor.log` |
| 5 Built-in schemes with Game Assistant off | Pass, 53 ms for the first read | `s8-builtin.log` |
| 6 Swipe length | `width` is in pixels: 20, 100 and 300 | `s5-touches.log`, `s7-rest.log` |
| 7 Time to the scheme | The scheme changed 0.02 to 0.2 s before the game had the focus | `s5-touches-logcat.txt`, `s7-rest-logcat.txt` |
| 8 Held inputs | Pass. The touch of a held stick ended at the open of the Overlay. B held for 450 ms at the close gave no touch, but B came from the node, which does not pass the mapping | `s5-touches.log`, `s7-rest.log` |
| 9 Mouse mode | Pass. The vendor scheme `gamepadtomouse` stayed while the key was 1, and the scheme of the game came back within 1.2 s | `s7-rest.log` |
| 10 Lock screen | Pass. The empty scheme from the screen off to the unlock | `s5-touches.log` |

The release build ran the taps, the swipes and the editor with no crash (`s7-rest.log`).

## Restart of the console

The owner allowed restarts over adb on 2026-12-22.

- With Game Assistant off, the console started with Atrio as home, no window of Game Assistant, and the scheme of the game applied (`s12-restart.log`).
- The first restart found a defect of phase 3: the cleanup of the recordings ran before the shared storage was there, the Hub crashed, and Android dropped Atrio as home app (`s11-boot-logcat.txt`). `whenVolumeReady` in `capture/Recorder.kt` fixes it. Later restarts of the debug and the release build had no crash.

## Not checked

- The editor row of a built-in scheme: no installed app has one. The reader and the model are tested.
- The message for an app in portrait.
- A wake soon after a screen timeout with no lock screen.
- A restart of the Controller Driver: ADR 0002 forbids it. The JVM tests cover it.

## Owner session

On 2026-12-23 the owner tested this phase on the console and accepted it. The owner gave no result for each step.
