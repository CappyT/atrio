# Tasks

`design.md` holds every decision. The prefixes are those of `openspec/changes/archive/2026-12-23-add-app-profiles/tasks.md`. Each task ends with green JVM tests and texts in every language of `TranslationsTest`.

- [x] 1 Rules, in `M/device`, `M/driver`, `M/schemes` and `watchdog.sh`: `FanCurve`, the function list of the buttons, `MouseScheme`, the gyroscope config, the equalizer presets. Check: tests for each limit, each text that does not parse, and the exact parcel of the gyroscope, the guard with a hot GPU, and the script with a hot GPU.
- [x] 2 Driver: the curve in `HardwareDriver`, the mouse mode in `SchemeDriver`, codes 28 and 29, swap on and off with its results, the landscape window, the wake lock, the equalizer. Check: tests for each start and stop, no write while Handheld Settings is installed, the order of `schemeFor`, a vendor mouse key left at 1, and `swap.sh off` with a busy file, a file that is not active and a stop half way.
- [x] 3 Device Page and Device Panel, with `M/design/{MenuPage,Tile,CurveEditor}.kt` and `M/settings`: the sections, `Kind.Choice`, the curve page, the tile, the calibration row. Check: tests for each row, the focus and the rows with and without Handheld Settings.
- [x] 4 Independent code review and its fixes.
- [x] 5 The device checks. Writes: `verification.md`.
- [x] 6 The external display and the switches of "Panel, sticks and background". Check: JVM tests for each command, each default and each stop.
- [ ] 7 The device checks 12 to 16, with the owner. Writes: `verification.md`.
- [ ] 8 Owner session: the points under "Not checked" in `verification.md`.
