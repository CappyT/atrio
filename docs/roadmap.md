# Roadmap

Atrio ships in eight phases. Each phase leaves an app that the owner can install and use. A Vendor App is disabled only when Atrio covers everything it did.

Each phase is one OpenSpec change and one GitHub milestone. The terms are in the [glossary](../GLOSSARY.md).

| Phase | Scope | Leaves the device |
|---|---|---|
| 1. Home | Hub as the default home: Pinned Apps, Library, Hidden Apps, icons, Backdrop, gamepad focus, sound and haptics, Root Helper client | |
| 2. Device | Device Panel and Device Page. Atrio writes the vendor settings keys and Handheld Settings still applies them. Command Tiles | |
| 3. Overlay | Device Panel over a running app with a long press of Home, live readings, session actions | |
| 4. App Profiles | Device Function values per app, applied when the app comes to the foreground and removed when it leaves | |
| 5. Touch Schemes | Import of the owner's and the built-in schemes, a scheme per app, an editor for tap, virtual stick and swipe | Game Assistant |
| 6. Driver | Atrio applies the Device Functions to the hardware: fan loop and watchdog, charge, LEDs, haptics, input settings, video output, boot swap | Handheld Settings |
| 7. Tuning | CPU frequency and GPU power limits, in the Device Page, the Overlay and the App Profiles | |
| 8. Parity | What Handheld Settings has and Atrio does not: editor for the fan curve, button remapping, stick calibration, equalizer, mouse mode | |

## Order constraints

- Game Assistant uses a binder service of Handheld Settings. Game Assistant leaves first.
- The Device Panel does not change in phase 6: Atrio's driver observes the same settings keys as the vendor driver.
- Tuning needs the Overlay to be useful.
- Parity comes after the Driver: Atrio must own the hardware before it replaces the remaining screens.

## Later, not planned

- A rewrite of the Controller Driver.
- More built-in Backdrops, including pixel-art scenes.
- Support for other devices.
- A memory cleaner. Closing the cached apps before a game shows no gain: `docs/device/memory.md`.
