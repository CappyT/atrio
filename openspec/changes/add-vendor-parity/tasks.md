# Tasks

`design.md` holds every decision. The prefixes are those of `openspec/changes/archive/2026-12-23-add-app-profiles/tasks.md`. Each task ends with green JVM tests and texts in every language of `TranslationsTest`.

- [ ] 1 Rules: `FanCurve`, the function list of the buttons, `MouseScheme`, the gyroscope config, the equalizer presets. Check: tests for each limit, each text that does not parse, and the exact parcel of the gyroscope.
- [ ] 2 Driver: the curve in `HardwareDriver`, the mouse mode in `SchemeDriver`, codes 28 and 29, swap off, the landscape window, the wake lock, the equalizer. Check: tests for each start and stop, and for no write while Handheld Settings is installed.
- [ ] 3 Device Page and Device Panel: the sections, `Kind.Choice`, the curve page, the tile, the calibration row. Check: tests for each row, the focus and the rows with and without Handheld Settings.
- [ ] 4 Independent code review and its fixes.
- [ ] 5 The device checks. Writes: `verification.md`.
- [ ] 6 Owner session: the curve, the mouse mode, the gyroscope and the equalizer in real use.
