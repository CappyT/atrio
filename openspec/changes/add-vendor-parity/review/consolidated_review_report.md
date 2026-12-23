# Spec review of add-vendor-parity

Date: 2026-12-23. Two fresh reviewers read the change: design, and codebase details with readiness. The main session accepted all 24 findings and rewrote `design.md`. The table "Defaults that the owner can change" lists the choices that the owner can veto.

| Priority | Finding | Fix |
|---|---|---|
| Blocker | The mouse mode could stay on with no control left | Boot id, end with Game Assistant and with Handheld Settings, a tile that always turns it off |
| Blocker | The menu of the page does not scroll | `MenuPage` scrolls, sections with no row do not show |
| Blocker | Four keys with no format | Table of rows and keys, one key for each value |
| Blocker | "Row of the driver" was not defined, and `missing` counts a disabled app | The state `vendorInstalled` of the driver |
| Major | A vendor mouse key left at 1 stops every scheme | Counted only while the vendor app is installed, and written to 0 |
| Major | The mouse scheme could stay after `pm enable` of Game Assistant | A fixed id, and a release that sends the empty scheme |
| Major | A low curve and a hot GPU had no guard | 70% at 105 C, the guard and the watchdog read the GPU |
| Major | The wake lock had two owners and could stay | A lock of its own, released in memory first |
| Major | A swap removal that stops half way left 4 GB | `swap.sh off` at each start with the key at 0 |
| Major | A failed swap had no way to the owner | Results, messages, the key goes back |
| Major | The equalizer took the sound from other apps and outlived the service | Priority -1, release at the stop, bands written again |
| Major | Gyroscope: call, field order, and values that turn the direction around | "Gyroscope" |
| Major | Units, defaults, values of the mouse scheme, tile states, App Profiles, packages, missing checks | Tables, "Tile", "Packages", device checks 8 to 11 |
| Nit | First app in front, two states of the gyroscope, the factory test in mouse mode | Fixed in place |
