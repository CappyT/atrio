# Tasks

`design.md` holds every decision. The prefixes and the rules for a device script are in `openspec/changes/add-app-profiles/tasks.md` and `CLAUDE.md`. Groups 1 to 3 need no device.

## 1. Rules

- [ ] 1.1 Writes: `M/driver/Fan*.kt`, `T/driver/**`, `T/ImportTableTest.kt`. Check: JVM tests pass for each mode, each point and segment of the curve, no readable zone, the clamp, and each event of `FanMachine`.
- [ ] 1.2 Writes: `M/driver/{Charge,Led,Haptic,Input}Rules.kt`, `T/driver/**`. Check: JVM tests pass for each value, a text that does not parse, and the exact fallback config.
- [ ] 1.3 Writes: `M/driver/{Swap,Watchdog}Script.kt`, `T/driver/**`. Check: the tests run both scripts with a real shell on a folder of fake nodes: a dead heartbeat, an idle one, a returned one, a file that is gone, and a swap file that exists, is missing or has another size.

## 2. Driver

- [ ] 2.1 Needs: 1.1 to 1.3. Writes: `M/HardwareDriver.kt`, `M/VendorDriver.kt`, `M/ControllerClient.kt`, `M/ProcessWide.kt`, `M/OverlayService.kt`, `M/store/**`, the manifest, `T/**`. Check: JVM tests pass for no write with the vendor app installed, the stop when it returns, and the order of the writes.
- [ ] 2.2 Writes: `tools/handheld-settings`. Check: a test with a fake `adb` passes for a complete backup, a missing file, a changed file, and a refused removal.

## 3. Review

- [ ] 3.1 Needs: 2.1, 2.2. Independent code review and its fixes.

## 4. Device

- [ ] 4.1 Needs: 3.1. The checks 1 to 3 of the design, with Handheld Settings installed.
- [ ] 4.2 Needs: 4.1 and the owner. The checks 4 and 5.
