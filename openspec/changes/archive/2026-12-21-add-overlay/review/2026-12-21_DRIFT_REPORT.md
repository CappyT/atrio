# Drift report: add-overlay (2026-12-21)

Scope: `design.md`, `tasks.md` and `specs/**/spec.md` of `openspec/changes/add-overlay/`, against `app/src/main/kotlin/sh/cappyt/atrio/`, `app/src/main/res/`, `app/src/main/AndroidManifest.xml` and `app/src/test/kotlin/sh/cappyt/atrio/` on `main` at `0b98682`. Paths below start at `app/src/main/kotlin/sh/cappyt/atrio/` unless they say otherwise.

## design.md

- design.md:75 says that the next start of the Hub takes the vendor key over again. `HomeActivity.kt:158-167` runs only `HomeHandover.atStart` and the setup step at start, and `atStart` only writes 1 (`device/HomeHandover.kt:34-37`). The take runs only in the service, at connect and through the watch (`OverlayService.kt:174-177`). The line contradicts design.md:71, which the code follows.
- design.md:95 says the service is its own `LifecycleOwner` and `SavedStateRegistryOwner`. `OverlayService` (`OverlayService.kt:64`) implements neither. A private `ViewOwner` in `OverlayWindows.kt:250-267` holds the lifecycle and the saved state of the windows.
- design.md:116 says a take whose root write fails runs again 1 s later, at most 3 times. `OverlayService.kt:56` and `:205-210` make 3 attempts in total, so at most 2 runs again. The two match only if "at most 3 times" counts the first attempt.
- design.md:193 says the close gives the sound of `Back`. The close with the Home button (`OverlayController.kt:125-128` -> `close()` -> `OverlayService.kt:227-230` -> `OverlayHost.kt:118-127`) calls no `report`, so it plays no sound and no haptic. Only `Back`, `Secondary`, resume and the tap on the veil give `Outcome.Closed` (`overlay/OverlayModel.kt:33`, `OverlayHost.kt:153`, `:160`).
- design.md:193 says the open gives the sound of a page that opens. `OverlayHost.kt:103-104` calls `feedback.acquire()` and at once `feedback.pageOpen()`. `acquire` builds the tracks on another thread (`feedback/Feedback.kt:92-113`), `release` at each close drops them (`:118-128`), and `start` returns with no sound while the tracks are absent (`:173`). So the open sound plays only if the build wins the race. Code path verified, timing not measured on the device.
- design.md:312 and :227 limit the readings while only the bar window shows to the bar readings. `OverlayHost.kt:191-195` calls `deviceReadings.start()` whenever the bar shows, and `device/DeviceReadings.kt:77-92` then also reads the battery, the fan mode and the performance mode. No surface of the Overlay host shows these three values while the Overlay is closed.
- design.md:444 says the setup step writes only when a value differs. `setup/OverlaySetup.kt:39-47` always writes `accessibility_enabled 1` and always runs both `pm grant` commands and `appops set`, with no read of the current value. Only the list write is skipped when the entry is present.
- design.md:285 names only a missing microphone permission as the cause of a recording with no sound. `capture/AudioCapture.kt:138-164` also gives no sound, and `capture/RecordMachine.kt:75` the event `NoSound`, when the system refuses the playback capture or the `AudioRecord` does not initialize. No document covers that case.

## tasks.md

No drift detected.

## specs/device-functions/spec.md

- spec.md:14-16 (scenario "Performance bar over apps") says the Hub reads no value that only the Device Panel shows. With only the bar window on, `OverlayHost.kt:191-195` starts the readings that also observe the fan mode and the performance mode, which the Device Panel shows (`device/DeviceReadings.kt:82-90`), and the battery (`:80`).

## specs/device-panel/spec.md

No drift detected.

## specs/gamepad-navigation/spec.md

No drift detected.

## specs/home-screen/spec.md

No drift detected.

## specs/hub-settings/spec.md

No drift detected.

## specs/overlay/spec.md

- spec.md:82 says a close in the Overlay gives the sound and haptic feedback of the Hub. The close with the Home button gives none (`OverlayController.kt:125-128`, `OverlayHost.kt:118-127`). The open sound is subject to the race in `OverlayHost.kt:103-104` that the design section above names.

## specs/performance-bar/spec.md

No drift detected.

## specs/privacy/spec.md

No drift detected.

## specs/session-actions/spec.md

No drift detected.
