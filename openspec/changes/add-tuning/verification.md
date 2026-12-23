# Verification

Date: 2026-12-23. Device: the Retroid Pocket 6 over adb, with the stand-in game and the debug build. Scripts and logs are in `.scratch/checks/p7/`.

| Check of the design | Result | Evidence |
|---|---|---|
| 1 Limits under load | Pass. With the limits 3 and 401 MHz the cores ran at 1344000, 1536000 and 1593600, in the three performance modes and after more than 20 s. The Device Page set 2.1 GHz and 550 MHz, and both held under load | `s1.out`, `s2.out` |
| 2 Profile | Pass. Both limits in the game and with the Overlay open, none in the Hub. 10 starts and 10 returns with no miss | `s2.out`, `s4.out` |
| 3 Restart | Pass. No limit in the kernel, and the old key does not count | `s3.out` |

- The first run found that the vendor clears the CPU limit at an app start. The keeper is the fix. In the sampled start, the limit came back 150 ms after the vendor cleared it. The keeper reads every 2 s, so the worst case is about 2 s.
- The code review gave 9 findings. Eight are fixed. The page still shows a CPU limit that is gone while the Overlay service is off: `design.md` and `README.md` say so.

## Not checked

- A real game: heat, noise, battery and frame rate with a limit. This is the owner session.
- The restart in a game with a limit that the owner set before the game. A JVM test covers it.
- The release build with the limits.
