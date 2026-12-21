# Verification of add-overlay

Tasks 5.4 and 5.5. Run on 2026-12-21 on the Retroid Pocket 6, with the release build of commit `7273b57`
(`app/build/outputs/apk/release/app-release.apk`, sha256 `ea17a6e88e69249b4d3a71f68b829b953a9063f217b7c9de76fb3ddd7e3eae98`,
not debuggable) over the build of the owner. The stand-in game is the only app that received a key or a touch. Scripts, logs and
screenshots are in `.scratch/checks/5.4/` (scripts `v1-hub.sh` to `v9-perf.sh`, library `v-lib.sh`). Each script ran with
`tools/with-device`, a restore trap and a guard before every key and touch (focus is the stand-in game, `HomeActivity` or a
window of Atrio).

## Method

- The release build ignores `atrio.set` and has no `run-as`. The store fields went through the settings page with keys. A switch is
  read from a screenshot. The first start of the release build ran the real setup step.
- `uiautomator dump` suspends every accessibility service while it runs. Dumps ran only with the Overlay service out of the
  list. Every check with the service on reads screenshots (OCR with `tesseract`, pixels with `ffmpeg`), `dumpsys window`, the
  stand-in log and `dumpsys input`.
- The stand-in game draws a frame at each vsync. At the 120 Hz of the owner it draws 120 frames a second. The frame rate scenario
  ran with `min_refresh_rate` and `peak_refresh_rate` at 60.0. The trap sets both back to 120.00001.
- The debug build was installed only by the trap, to set `homeProtection`, `readingsOverApps` and `overlaySetupDone` back to
  their defaults with `atrio.set`. No scenario used it.

## Result

63 scenarios: **57 pass, 0 fail, 5 owner session, 1 not run**.

| Capability | Scenario | Result | Evidence |
|---|---|---|---|
| device-functions | Readings are available | pass | `.scratch/checks/5.4/v1-hub.log`, `.scratch/checks/5.4/v1-hub-panel0.png`, `.scratch/checks/5.4/v1-hub-panel[0-3].xml` |
| device-functions | Another app is in front | pass | `.scratch/checks/5.4/v4-bar.log` |
| device-functions | Performance bar over apps | pass | `.scratch/checks/5.4/v4-bar.log` |
| gamepad-navigation | Back on the home screen | pass | `.scratch/checks/5.4/v1-hub.log`, `.scratch/checks/5.4/v1-hub-home0.xml`, `.scratch/checks/5.4/v1-hub-home1.xml` |
| gamepad-navigation | Back from the Library | pass | `.scratch/checks/5.4/v1-hub.log`, `.scratch/checks/5.4/v1-hub-home-right.png`, `.scratch/checks/5.4/v1-hub-home-back.png` |
| gamepad-navigation | Device button on the Library | pass | `.scratch/checks/5.4/v1-hub.log`, `.scratch/checks/5.4/v1-hub-library-panel.png` |
| gamepad-navigation | L1 in the Overlay | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-focus-session.png` |
| home-screen | Home button from another app | pass | `.scratch/checks/5.4/v2-home.log` |
| home-screen | Protection on | pass | `.scratch/checks/5.4/v2-home.log`, `.scratch/checks/5.4/v2-home-warning.png` |
| home-screen | Second press | pass | `.scratch/checks/5.4/v2-home.log` |
| home-screen | Long press from another app (protection on) | pass | `.scratch/checks/5.4/v2-home.log`, `.scratch/checks/5.4/v2-home-long-press-protection-on.png` |
| home-screen | Home button after a start from the Library | pass | `.scratch/checks/5.4/v2-home.log`, `.scratch/checks/5.4/v2-home-library-standin.png`, `.scratch/checks/5.4/v2-home-home-after-library-start.png` |
| home-screen | Home button on a page of the Hub | pass | `.scratch/checks/5.4/v2-home.log`, `.scratch/checks/5.4/v2-home-page-home-after-library.png`, `.scratch/checks/5.4/v2-home-page-home-after-settings.png` |
| home-screen | First start with the vendor setting on | pass | `.scratch/checks/5.4/v1-hub.log`, `.scratch/checks/5.4/v1-hub-poll.txt`, `.scratch/checks/5.4/v1-hub-settings-overlay-first-start.png` |
| home-screen | Owner turns the vendor setting on again | pass | `.scratch/checks/5.4/v7-service.log`, `.scratch/checks/5.4/v7-service-protection-after-take.png` |
| home-screen | Service off (Home protection) | pass | `.scratch/checks/5.4/v7-service.log` |
| hub-settings | Open the settings | pass | `.scratch/checks/5.4/v1-hub.log`, `.scratch/checks/5.4/v1-hub-settings.png`, `.scratch/checks/5.4/v1-hub-settings.xml` |
| hub-settings | Turn the bar on | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-sw-bar-on-before.png`, `.scratch/checks/5.4/v4-bar-sw-bar-on-after.png`, `.scratch/checks/5.4/v4-bar-bar-over-game.png` |
| hub-settings | Switch state survives | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-sw-bar-survives-before.png` |
| hub-settings | Turn the Home protection off | pass | `.scratch/checks/5.4/v2-home.log`, `.scratch/checks/5.4/v2-home-sw-protection-off-after.png` |
| hub-settings | Service off (Overlay section) | pass | `.scratch/checks/5.4/v7-service.log`, `.scratch/checks/5.4/v7-service-settings-off.png`, `.scratch/checks/5.4/v7-service-settings-after-turn-on.png` |
| overlay | Long press over a game | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-open.png` |
| overlay | Long press on the Hub | pass | `.scratch/checks/5.4/v2-home.log`, `.scratch/checks/5.4/v2-home-long-press-hub.png` |
| overlay | Lock screen | owner session | - |
| overlay | Overlay opens (layout) | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-open.png` |
| overlay | Confirm in the Overlay | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-main.log` |
| overlay | Back | pass | `.scratch/checks/5.4/v3-overlay.log` |
| overlay | Home button in the Overlay | pass | `.scratch/checks/5.4/v3-overlay.log` |
| overlay | Screen off | pass | `.scratch/checks/5.4/v3-overlay.log` |
| overlay | To the Device Panel | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-focus-device.png`, `.scratch/checks/5.4/v3-overlay-focus-device-again.png` |
| overlay | Back to the session panel | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-focus-session.png` |
| overlay | Change a value | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-fan-sport.png` |
| overlay | All settings from the Overlay (game started from the Hub) | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-hub-devicepage.png`, `.scratch/checks/5.4/v3-overlay-frontend-devicepage.png` |
| overlay | Back to the game (game started from the Hub and by a Frontend) | pass | `.scratch/checks/5.4/v3-overlay.log` |
| overlay | Legend of the Device Panel | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-focus-device.png` |
| overlay | Legend of the session panel | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-open.png` |
| overlay | Tap the resume row | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-touch-resume-row.txt`, `.scratch/checks/5.4/v3-overlay-touch-game-after.txt` |
| overlay | Tap outside | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-touch-veil.txt` |
| overlay | Root Helper works | pass | `.scratch/checks/5.4/v1-hub.log` |
| overlay | Root Helper fails | not run | - |
| overlay | Owner turned the service off | pass | `.scratch/checks/5.4/v7-service.log`, `.scratch/checks/5.4/v7-service-settings-owner-off.png` |
| privacy | Owner speaks during a recording | owner session | - |
| privacy | Saved recording | pass | `.scratch/checks/5.4/v6-record.log` |
| performance-bar | All readings | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-bar-over-game.png` |
| performance-bar | Frame rate cannot be read | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-first[1-4].png` |
| performance-bar | Frame rate of a game (display at 60 Hz) | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-fps[1-6].png` |
| performance-bar | Height | pass | `.scratch/checks/5.4/v4-bar.log` |
| performance-bar | Game with the bar on | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-touch-bar.txt` |
| performance-bar | Back to the Hub | pass | `.scratch/checks/5.4/v4-bar.log`, `.scratch/checks/5.4/v4-bar-bar-hub.png` |
| performance-bar | Bar off | pass | `.scratch/checks/5.4/v4-bar.log` |
| session-actions | Panel over a game | pass | `.scratch/checks/5.4/v3-overlay.log`, `.scratch/checks/5.4/v3-overlay-open.png` |
| session-actions | Panel during a recording | pass | `.scratch/checks/5.4/v8-long.log`, `.scratch/checks/5.4/v8-long-L-overlay.png` |
| session-actions | Resume a game | pass | `.scratch/checks/5.4/v3-overlay.log` |
| session-actions | Screenshot of a game | pass | `.scratch/checks/5.4/v5-session.log`, `.scratch/checks/5.4/v5-session-image.png` |
| session-actions | Start | pass | `.scratch/checks/5.4/v6-record.log`, `.scratch/checks/5.4/v6-record-A-record-row.png` |
| session-actions | Stop from the Overlay (30 s, with sound) | pass | `.scratch/checks/5.4/v6-record.log`, `.scratch/checks/5.4/v6-record-A-first.png` |
| session-actions | Screen off (recording) | pass | `.scratch/checks/5.4/v6-record.log` |
| session-actions | No Overlay in a recording: stop from the Overlay | pass | `.scratch/checks/5.4/v6-record.log`, `.scratch/checks/5.4/v6-record-B-first.png` |
| session-actions | No Overlay in a recording: Overlay during a recording (stop from the notification) | owner session | `.scratch/checks/5.4/v6-record.log`, `.scratch/checks/5.4/v6-record-C-t9.9.png`, `.scratch/checks/5.4/v6-record-C-t10.1.png` |
| session-actions | Bar during a recording | pass | `.scratch/checks/5.4/v6-record.log`, `.scratch/checks/5.4/v6-record-A-t8.png` |
| session-actions | Close a game | pass | `.scratch/checks/5.4/v5-session.log`, `.scratch/checks/5.4/v5-session-home-after-close.png` |
| session-actions | App that the system protects | owner session | - |
| session-actions | Recording cannot start | owner session | `.scratch/checks/5.4/v5-session.log`, `.scratch/checks/5.4/v5-session-refused.png` |

Owner session: lock screen, microphone, stop from the notification, app that the system protects, refused capture. Each needs the
lock screen, the owner, a touch on the system shade, a protected app of the owner or a key on a SystemUI dialog. The guard of
`CLAUDE.md` forbids those keys and touches. Not run: the Root Helper cannot be made to fail on the device.

## Extra checks

- R3, volume keys while the Overlay is open: music volume 5 -> 7 after `VOLUME_UP` x3 -> 1 after `VOLUME_DOWN` x6
  (`cmd media_session volume --stream 3 --get`, Overlay window focused). Pass. `v3-overlay.log`, `v3-overlay-volume.png`. The trap
  sets the volume back to 5.
- Bar hidden with the screen off and back after the unlock: pass. `v4-bar.log`, `v4-bar-bar-after-unlock.png`.
- Overlay bar at 60 Hz reads 60, 61, 60 fps. At the 120 Hz of the owner the stand-in game and the bar of the Overlay read about 120
  (`v3-overlay-open.png` 121 fps, `v4-bar-fps*.png` at 60 Hz). The bar counts the frames that the screen shows.
- 2 minute recording stopped from the Overlay: 120.06 s, tone present, no frame without the stand-in label. `v8-long.log`.
- Recording of 20 s with the Overlay open for about 5 s: 20.25 s from 27.6 s between start and stop, largest video timestamp gap
  0.014 s. `v6-record.log`.
- The setup step of the first start: the list after the step is the start list plus `sh.cappyt.atrio/.OverlayService`, the vendor key
  goes from 1 to 0 0.10 s after the list holds the service (poll of about 0.1 s), `RECORD_AUDIO` and `POST_NOTIFICATIONS` are
  granted, `PROJECT_MEDIA` is `allow`. `v1-hub.log`, `v1-hub-poll.txt`.

## Observations

- The stand-in game has no application label, so the session panel shows its package name `sh.cappyt.atrio.test`. The label path of
  `FrontApp` is not seen with a real app label here. The owner session covers it.
- The bar window is 65 px high at density 369. 28 dp is 64.6 px, so the window rounds up. The limit of 28 dp holds within one pixel.
- With `appops PROJECT_MEDIA deny` the system shows its capture dialog. Only `allow` skips it. The refused-capture message is
  reachable by pressing ANNULLA, which the guard forbids.
- The stop from the notification calls `startService` on `RecordService`, which is not exported: a check cannot send it.

## Task 5.5

Frame check, design section "Checks": Overlay open over the stand-in game, Device Panel in focus, 20 moves (down, down, up, up)
with `sendevent`. `dumpsys gfxinfo sh.cappyt.atrio` after `reset`:

| Total frames | Janky frames | 50th | 90th | 99th | Limit | Result |
|---|---|---|---|---|---|---|
| 337 | 0 (0.00%) | 5 ms | 5 ms | 10 ms | 5% | pass |

Evidence: `.scratch/checks/5.4/v9-perf.log`, `v9-perf-gfx1.txt`, `v9-perf-frames-overlay.png`.

CPU time of the process of Atrio over 60 s, stand-in game in front, Overlay closed, display at the 120 Hz of the owner. Source:
`/proc/<pid>/stat` utime + stime, 100 ticks a second, pid 20463 for both runs.

| Bar window | Ticks | CPU time | Share of one core | pservice (Root Helper) |
|---|---|---|---|---|
| off | 1 | 10 ms | 0.02% | +1 tick |
| on | 113 | 1130 ms | 1.88% | +5 ticks |

The bar window costs about 1.1 s of CPU in 60 s. Evidence: `v9-perf.log`, `v9-perf-cpu-bar-on.png`. A second measure over 12 s in
`v4-bar.log` agrees (+0 ticks off, +25 on).

## End state of the device

Each script ended with: the build of the owner installed (sha256 `c1401d1f41cd5e57fb8c9f5d2c00b6a97846185355558f0ded1d7867e8ce2ad4`,
equal to the start and to `.scratch/keep/atrio-phase2-candidate.apk`), Atrio the holder of the home role, `enabled_accessibility_services`
equal to the start list with no Atrio entry, `accessibility_enabled` 1, vendor key 1, `fan_mode` 4, music volume 5, refresh rate
120.00001, `RECORD_AUDIO` and `POST_NOTIFICATIONS` revoked, `PROJECT_MEDIA` default, no `sh.cappyt.atrio.test`, no file in
`Pictures/Screenshots` or `Movies/Atrio` (both folders absent, as at the start), the store fields at their defaults, the screen off.

## Notes per scenario

- **device-functions / Readings are available** (pass): the Device Panel shows temperature, fan speed and power (''39°, 3900 giri, 0,0 W' '); after fan_mode 5 the text changed to ''38°, 8100 giri, 0,3 W' ' within about 6 s
- **device-functions / Another app is in front** (pass): bar off and Overlay closed over the stand-in game: the process of Atrio used +0 CPU ticks in 12 s (pservice +0); with the bar on it used +25 (pservice +0). Indirect evidence: no readings loop runs while nothing shows readings
- **device-functions / Performance bar over apps** (pass): bar over apps on: the process of Atrio does the readings work (+25 ticks in 12 s against +0 with the bar off) and the bar shows the six readings with no fan speed. That the fan speed is not read is covered by the JVM test of task 2.1 only: no device probe sees a single root read
- **gamepad-navigation / Back on the home screen** (pass): B on the home screen: the Hub stays in front and the dump of the screen does not change (home0.xml, home1.xml)
- **gamepad-navigation / Back from the Library** (pass): B from the Library shows the home screen with the same focused plate ('Punktfunk' 'Aperto 3 giorni fa' )
- **gamepad-navigation / Device button on the Library** (pass): Y on the Library opens the Device Panel (Tutte le impostazioni, Chiudi in the dump); the Hub is still the top activity
- **gamepad-navigation / L1 in the Overlay** (pass): L1 in the Overlay with the Device Panel in focus: session panel has the focus (resume pixel 253 246 234), the home screen is not shown (top sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame})
- **home-screen / Home button from another app** (pass): protection off, stand-in game in front, one short press: the Hub is the top activity (sh.cappyt.atrio/.HomeActivity})
- **home-screen / Protection on** (pass): first short press: AtrioMessage window shown (OCR 'Premi di nuovo Home per tornare alla home '), the stand-in game stays the top activity (shot v2-home-warning.png)
- **home-screen / Second press** (pass): second press 1.84 s after the first: the Hub is the top activity, message windows 0
- **home-screen / Long press from another app (protection on)** (pass): protection on, stand-in game in front, 1.0 s hold: focus is AtrioOverlay, top activity sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame} (shot v2-home-long-press-protection-on.png)
- **home-screen / Home button after a start from the Library** (pass): the stand-in game started from the Library plate (ring label OCR: 1690 640 StandinGame ); one short press of Home: the Hub is the top activity and the title strip reads [13:54 ], not Libreria (shot v2-home-home-after-library-start.png)
- **home-screen / Home button on a page of the Hub** (pass): second plate (Punktrunk/Punktfunk) in focus, then Home on the Library and Home on the settings page: each closes the page, the Hub shows the home screen and the plate area reads [ES-DE Aperto 3 giorni fa ] / [ES-DE Aperto 3 giorni fa ], the first Pinned App (shots page-home-after-library, page-home-after-settings)
- **home-screen / First start with the vendor setting on** (pass): vendor key was 1; vendor key 0 within the poll limit and the Home protection switch is on (screenshot v1-hub-settings-overlay-first-start.png)
- **home-screen / Owner turns the vendor setting on again** (pass): protection off (switch off), settings put system prevent_press_home_accidentally 1: the vendor key is 0 again after 0.03 s and the Home protection switch reads on (shot v7-service-protection-after-take.png)
- **home-screen / Service off (Home protection)** (pass): Home protection on, service taken out of the list: the vendor key is 1 after 0.03 s (the list write and the poll included)
- **hub-settings / Open the settings** (pass): Start opens the settings: sections Sfondo, Icone, Suoni e vibrazione, Overlay, App nascoste, Informazioni; the first section pill is lit (pixel 253 246 234; second 38 41 64)
- **hub-settings / Turn the bar on** (pass): switch of 'Barra performance' turned on in the page (shots v4-bar-sw-bar-on-*.png), stand-in game started: AtrioBar window shown over it, focus stays on the game (shot v4-bar-bar-over-game.png)
- **hub-settings / Switch state survives** (pass): bar switch on; service off, am force-stop (process gone), service on, Hub started: the switch reads on in a screenshot of the page (shots v4-bar-sw-bar-survives-before.png). No device reboot: adb reboot is forbidden here
- **hub-settings / Turn the Home protection off** (pass): switch turned off in the page (screenshots v2-home-sw-protection-off-*.png); one short press over the stand-in game shows the Hub
- **hub-settings / Service off (Overlay section)** (pass): service off: the row read [| Spento ]; A on the row wrote the list with the service and kept the other three; the row reads [| Attivo ] (shots v7-service-settings-off.png, v7-service-settings-after-turn-on.png)
- **overlay / Long press over a game** (pass): 1.0 s hold with the stand-in game in front: focus is AtrioOverlay, topResumedActivity is still the stand-in game, the resume row pill is lit (pixel 253 246 234) (shot v3-overlay-open.png)
- **overlay / Long press on the Hub** (pass): 1.0 s hold on the home screen: no AtrioOverlay window, focus sh.cappyt.atrio/sh.cappyt.atrio.HomeActivity
- **overlay / Lock screen** (owner session): Needs the lock screen. A key at the lock screen has the focus on the keyguard, which the device guard (stand-in, Hub or Atrio window only) forbids. The rule that FrontApp reads the lock screen from KeyguardManager at the Home down is covered by the JVM tests of task 2.2 and 2.3.
- **overlay / Overlay opens (layout)** (pass): bar at the top left (OCR [12ifps (118% GW32GB § 42° 7O5W 13:35 ]), session panel at the bottom left (OCR [sh.capput.atrio.test (o) Screenshot ® Registra Xx Chiudi app ]), Device Panel at the right (OCR [Device 42° 3900 giri, 0,5 W Prestazioni < Performance > ]) over the veil (shot v3-overlay-open.png)
- **overlay / Confirm in the Overlay** (pass): A on the resume row ran the action (the Overlay closed) and the stand-in game logged 0 key events
- **overlay / Back** (pass): B closed the Overlay (focus StandInGame); the game logged nothing for B and logged the next A
- **overlay / Home button in the Overlay** (pass): short Home with the Overlay open: no AtrioOverlay window, the Hub is the top activity
- **overlay / Screen off** (pass): Overlay open, KEYCODE_SLEEP: no AtrioOverlay window with the screen off nor after the wake; focus after the wake StandInGame
- **overlay / To the Device Panel** (pass): R1 from the session panel: the performance row is lit (value pill pixel 44 42 82 -> 253 246 234) and the resume row shows no focus (pixel 19 18 40); shots focus-session, focus-device-again
- **overlay / Back to the session panel** (pass): L1 with the Device Panel in focus: the resume row is lit again (pixel 253 246 234); the Overlay window keeps the focus and the stand-in game is the top activity, not the Hub
- **overlay / Change a value** (pass): fan row in focus with Smart (fan_mode 4), right: settings get system fan_mode is 5 (Sport, row OCR [Ventola < Sport > ]); the stand-in game is still the top activity
- **overlay / All settings from the Overlay (game started from the Hub)** (pass): X with the Device Panel in focus closed the Overlay and showed the Hub page (top sh.cappyt.atrio/.HomeActivity}, page title OCR [Prestazioni ], shot v3-overlay-hub-devicepage.png) Also OV-device-page-frontend: X with the Device Panel in focus closed the Overlay and showed the Hub page (top sh.cappyt.atrio/.HomeActivity}, page title OCR [Prestazioni ], shot v3-overlay-frontend-devicepage.png)
- **overlay / Back to the game (game started from the Hub and by a Frontend)** (pass): B on the Device Page: the stand-in game is in front again, pidof 31157 unchanged, task t1401 unchanged, one activity record (hub start) Also OV-back-to-game-frontend: B on the Device Page: the stand-in game is in front again, pidof 31398 unchanged, task t1402 unchanged, one activity record (frontend start)
- **overlay / Legend of the Device Panel** (pass): Device Panel in focus: its legend OCR [&3 Tutte le impostazioni © Chiudi ] (X All settings, B Close); the session panel legend OCR [Sessione ] shows the button for the session panel
- **overlay / Legend of the session panel** (pass): session panel in focus: its legend OCR [RI | Device © Chiudi ] (R1 Device, B Chiudi)
- **overlay / Tap the resume row** (pass): touch on the resume row: only AtrioOverlay got it (name='d16ddc8 AtrioOverlay' ); the Overlay closed; a touch on the game then went to the stand-in game (name='3f21df2 sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame' )
- **overlay / Tap outside** (pass): touch on the veil at 860,300: only AtrioOverlay got it (name='5b547c9 AtrioOverlay' ), the Overlay closed, the stand-in game got no part of it
- **overlay / Root Helper works** (pass): the list is the start list plus sh.cappyt.atrio/.OverlayService, each service of the start list kept
- **overlay / Root Helper fails** (not run): The Root Helper cannot be made to fail on this device without changing the firmware service. The failure paths of the setup step are covered by the JVM tests of task 2.5 only.
- **overlay / Owner turned the service off** (pass): service taken out of the list (setup was done), process ended with am force-stop, Hub started again: the list is still the start list after 6 s and the row reads [Spento ]
- **privacy / Owner speaks during a recording** (owner session): Needs the owner to speak near the device during a recording. The recorder uses only the playback capture of the apps (design, Recording): no microphone source. The recording had no voice input in any run here.
- **privacy / Saved recording** (pass): the file is in Movies/Atrio of the shared storage (media row relative_path above); Atrio does not request android.permission.INTERNET and its process has no inet group (3003): Groups:1015 1078 1079 9997 20216 50216 
- **performance-bar / All readings** (pass): bar over the game, OCR [GOfps 18% @W33GB § 40° 7+03W 13:38 ]: frame rate, CPU load, memory, temperature, power and the clock, in that order (shot v4-bar-bar-over-game.png)
- **performance-bar / Frame rate cannot be read** (pass): Indirect. A failing frame read cannot be forced on the device. The first read of the Overlay bar has no frame rate and no CPU load by design, so the bar shows the others with no gap. Screenshots taken while the Home key was still held, OCR of the bar: | 1: [@33GB § 43° 7 O5W 13:39 ] | 2: [@33GB & 43° 417W 13:39 ] | 3: [@33GB & 43° 417W 13:39 ] | 4: [59fps 118% W33GB § 46° 726W 13:39 ]. The failing-call path is covered by the JVM tests of task 2.1 only.
- **performance-bar / Frame rate of a game (display at 60 Hz)** (pass): display at 60 Hz, stand-in draws every frame: bar frame rate samples (OCR of 6 screenshots, 1 s apart): 60 60 61 60 61 60, all within 55 to 62
- **performance-bar / Height** (pass): AtrioBar window frame frame=[32,32][929,97] is 65 px high at density 369: 28 dp is 64.6 px, which a window rounds up to 65 px (28.2 dp by division). Six readings shown
- **performance-bar / Game with the bar on** (pass): bar over apps on, stand-in game started from am start: bar window at the top left, no focus on it, game keeps the focus Also RB-bar-no-touch: touch held at the centre of the bar (480,64): the dispatcher gave it to name='2581e30 sh.cappyt.atrio.test/sh.cappyt.atrio.standin.StandInGame' only
- **performance-bar / Back to the Hub** (pass): bar on over the game, short Home: the Hub is in front and there is no AtrioBar window (shot v4-bar-bar-hub.png)
- **performance-bar / Bar off** (pass): performance bar over apps off (switch default), stand-in game in front, Overlay closed: no AtrioBar window Also RB-bar-off-again: switch turned off in the page, stand-in game in front: no AtrioBar window
- **session-actions / Panel over a game** (pass): session panel shows the title [eh cannut atrio tect ] and the rows Riprendi, Screenshot, Registra, Chiudi app. The stand-in has no application label, so the title is its package name
- **session-actions / Panel during a recording** (pass): Overlay opened 120.3 s after the start of a recording: the record row reads 'Ferma registrazione' (OCR [sh.cappuyt.atrio.test (o) Screenshot ® Ferma registrazione X Chiudi app ]) and the bar of the Overlay reads 02:00 (OCR [© 02:00 120fps 1' 27% @W33GB § 46° 409\ ]; the recorded time counts frames, and the display updates each second, so 01:59 to 02:01 is the 2 minute mark) (shot v8-long-L-overlay.png)
- **session-actions / Resume a game** (pass): A on the resume row closed the Overlay (focus StandInGame); the next A reached the stand-in game (2 log lines)
- **session-actions / Screenshot of a game** (pass): screenshot row with the bar window on: new PNG Screenshot_20261221-133952_sh.cappyt.atrio.test.png in Pictures/Screenshots 0.6 s after A (limit 3 s); the image has no bluish veil pixel, an even strip where the bar sits, and the OCR of the bar area reads []; the control screenshot before shows the bar [121fps (14% G@32GB &§ 422 400W 13:39 ]. The script removes the file
- **session-actions / Start** (pass): A on the record row: the Overlay closed, focus values after A are the Overlay then the stand-in game (0 system dialog samples in 4 s), pending file in Movies/Atrio, foreground notification: pkg=sh.cappyt.atrio user=UserHandle{0} id=1001 tag=null importance=2 key=0|sh.cappyt.atrio|1001|null|10216: Notification(channel=recording shortcut=null contentView=null vibrate=null sound=null defaults=0x0 flags=0x62 color=0x00000000 actions=1 vis=PRIVATE))| flags=0x62| actions={| [0] "F...
- **session-actions / Stop from the Overlay (30 s, with sound)** (pass): recording of 30 s stopped with A on the record row: published file Atrio_20261221_134051.mp4 in Movies/Atrio, 30.058667 s, video + audio tracks, 1 kHz tone is the strongest band (tone.py rc 0), no frame without the stand-in label (frames.py rc 0)
- **session-actions / Screen off (recording)** (pass): screen turned off 6 s after the start: the recording stopped and the file Atrio_20261221_134254.mp4 was published, 7.329900 s, RecordService gone, no pending file
- **session-actions / No Overlay in a recording: stop from the Overlay** (pass): Overlay opened 20 s after the start and the recording stopped from it: file 20.099944 s, no frame without the stand-in label (no Overlay frame)
- **session-actions / No Overlay in a recording: Overlay during a recording (stop from the notification)** (owner session): The literal route stops the recording from the notification: that needs a touch on the system shade, outside the key guard. Same pause mechanism with the stop from the Overlay passed: recording, Overlay open for about 5 s in the middle, resumed, stopped from the Overlay: start to stop 27.6 s, file 20.252200 s (about the paused 5 s shorter), no frame without the stand-in label, largest gap 0...
- **session-actions / Bar during a recording** (pass): recording running with the bar window on: the bar reads [e 00:08 121fps 024% G32GB ¢ 44 409V ] at 8 s: record mark first, then the time (shot v6-record-A-t8.png)
- **session-actions / Close a game** (pass): close row, one A: pidof sh.cappyt.atrio.test was 5315 and prints nothing now, the Hub is the top activity, no message window (shot v5-session-home-after-close.png)
- **session-actions / App that the system protects** (owner session): Needs an app that the firmware does not let the Hub stop (an app with an enabled accessibility service). The stand-in game is stopped by the row. A real protected app is an app of the owner: no key or stop goes to it in a check.
- **session-actions / Recording cannot start** (owner session): the system does not refuse here: with appops PROJECT_MEDIA at deny the stand-in game shows the system dialog 'Vuoi avviare la registrazione' (shot v5-session-refused.png, focus trace v5-session-focus-trace.txt). Refusing needs ANNULLA or Back on that SystemUI dialog, a key outside the guard (stand-in, Hub or Atrio window). No message window shows while the dialog is up (0), no notification (0), no file. The path is covered by the JVM test of task 2....

## Owner session (task 5.6)

The owner played on the device on 2026-12-21 with the release build, in two rounds. Evidence: `.scratch/checks/5.6/`.

Round 1, build `ea17a6e8`, over a streamed game (Steam Big Picture):

- The long press of Home opened the Overlay. The fan mode, the volume keys, B, the recording without the voice of the owner, the Home protection, the return from the Device Page and the lock screen worked as the checklist says.
- A recording of 68 s holds video and the sound of the app (mean level -36 dB), and no frame of the Overlay (`Atrio_20261221_140514.mp4`, frames at 10 s, 30 s and 60 s).
- The owner asked for three changes. X needed R1 first, so `Options` now opens the Device Page from both panels. The switch of the bar is now also a tile "Barra" of the Device Panel. The bar is named "Barra performance" in every text. Task 5.7 made the changes.

Round 2, build `46cc6b76` with task 5.7:

- X from the session panel opened the Device Page, and B brought the game back.
- The tile "Barra" switched the performance bar, and the settings switch "Barra performance" followed it.
- The screenshot row saved a screenshot.
- The owner accepted the build: "funziona tutto perfettamente".

The owner session also covers the scenarios that the checks of task 5.4 left to it: the lock screen, no microphone sound, and a real game under the Overlay. The scenarios "App that the system protects" and "Recording cannot start" rest on their JVM tests.
