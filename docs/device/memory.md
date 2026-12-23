# Memory

Measured on 2026-12-23 on a Retroid Pocket 6 with 8 GB (7.0 GB usable), Android 13, the build of phase 8. Handheld Settings is removed.

The load is the stand-in game of the test APK: `am start -n sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame --ei memory <MB>`. It holds bitmaps of random pixels in steps of 64 MB. Random data does not compress, so zram gives no gain: a real game of the same size has more room.

## At rest

- About 5.0 to 5.3 GB is available.
- The cached apps hold about 320 MB. Android closes them itself when a game needs the space.
- Swap is 8 GB: 4 GB of zram, then the 4 GB file `/data/swap.img`.

## A game that loads, with and without `am kill-all` before it

Each round starts with a full file cache and three system apps open. The fill takes 21 s. "Stall" is the growth of `full` in `/proc/pressure/memory`.

| Load | Cleanup | Stall | Slowest frame during the fill | Frames after the fill |
|---|---|---|---|---|
| 5056 MB | no | 1528 ms, 811 ms | 41 ms, 33 ms | 8 ms, one of 16 ms |
| 5056 MB | yes | 1317 ms, 969 ms | 24 ms, 41 ms | 8 ms |
| 6016 MB | no | 1729 ms | 41 ms | Android stops the game at 5376 MB |
| 6016 MB | yes | 1458 ms | 33 ms | Android stops the game at 5376 MB |

- The cleanup raises the available memory by 28 to 44 MB. The difference between two equal rounds is larger than the difference between the two methods.
- With 3520 MB no app closes, with or without the cleanup.
- An earlier pair of 5056 MB rounds showed 1655 ms without the cleanup and 188 ms with it. The second round started with an empty file cache, so that pair does not count.
- `lmkd` logged `thrashing: 37% thrashing_limit: 30%` in the 6016 MB round with the cleanup.

## Atrio

| State | PSS |
|---|---|
| In front | 112 to 115 MB |
| Behind another app | 69 MB |
| Behind, 20 s later, after the collections of the runtime | 60 MB |

Android releases the graphics memory of the Hub when another app is in front. `am send-trim-memory` refuses Atrio, because the Overlay service keeps it a foreground process.
