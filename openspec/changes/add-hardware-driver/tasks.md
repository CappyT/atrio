# Tasks

`design.md` holds every decision. The prefixes and the rules for a device script are in `openspec/changes/archive/2026-12-23-add-app-profiles/tasks.md` and `CLAUDE.md`. Groups 1 to 3 need no device.

## 1. Rules

- [x] 1.1 Writes: `M/driver/Fan*.kt`, `M/device/ReadingParsers.kt`, `T/driver/**`, `T/device/**`, `T/ImportTableTest.kt`. Check: JVM tests pass for each mode, each point and segment of the curve, no readable zone, two zones of one type, the absent keys, the guard at 90 C, the clamp, and each event of `FanMachine`.
- [x] 1.2 Writes: `M/driver/{NodeRules,InputRules}.kt`, `M/schemes/SchemeParcel.kt`, `M/device/VendorValues.kt`, `T/driver/**`, `T/schemes/**`. Check: JVM tests pass for each value, a text that does not parse, the exact fallback config, and both states of the video output.
- [x] 1.3 Writes: `app/src/main/assets/driver/{swap,watchdog}.sh`, `T/driver/**`. Check: the tests run both scripts with a real shell on a folder of fake nodes: a fresh, an old and a missing heartbeat, another boot id, a console that sleeps, a duty above Sport, 90 C, the return of the vendor process, a stale lock, and a swap file that exists, is missing, has another size or is refused.

## 2. Driver

- [x] 2.1 Needs: 1.1 to 1.3. Writes: `M/HardwareDriver.kt`, `M/PackageState.kt`, `M/FanBootReceiver.kt`, `M/GameAssistant.kt`, `M/SchemeDriver.kt`, `M/ControllerClient.kt`, `M/root/LimitScript.kt`, `M/ProcessWide.kt`, `M/OverlayService.kt`, `M/store/**`, the manifest, `T/**`. Check: JVM tests pass for no write with the vendor app installed, the stop when it returns, the order of the writes, no heartbeat after a failed write, a swap job that does not hold the fan, and the reset at the shutdown.
- [x] 2.2 Writes: `tools/handheld-settings`. Check: a test with a fake `adb` passes for a complete backup, a missing file, a changed file, a second backup that keeps the first, each refused removal, and a removal that restores by itself.

## 3. Review

- [x] 3.1 Needs: 2.1, 2.2. Independent code review and its fixes.

## 4. Device

- [x] 4.1 Needs: 3.1. The checks 1 to 3 of the design, with Handheld Settings installed.
- [x] 4.2 Needs: 4.1 and the owner. The check 4 of the design with Handheld Settings removed: fan, watchdog, charge, LEDs, haptics, buttons, swap file.
- [ ] 4.3 The video output with an external display. The owner postponed it on 2026-12-23.
- [ ] 4.4 `tools/handheld-settings restore` on the console. The owner keeps Handheld Settings removed, so it has run only with the fake adb.
