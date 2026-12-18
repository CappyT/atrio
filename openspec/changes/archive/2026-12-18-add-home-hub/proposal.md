# Proposal

## Why

The owner's Retroid Pocket 6 has no home screen made for a gamepad: the stock launcher is disabled, and the Android launcher shows every app as a phone would. Atrio starts as the Hub that replaces it, and it is the base that the later phases build the device control on.

## What Changes

- A new Android app, `sh.cappyt.atrio`, that the system uses as the default home.
- A home screen with the Pinned Apps, the clock, and readings of temperature, fan mode, performance mode and battery.
- A Library page with every app that is neither a Pinned App nor a Hidden App, and the actions to pin and hide.
- One-colour app icons, from the app, from an installed icon pack, from a generated silhouette, or from an image the owner picks.
- A Backdrop: the system wallpaper, or a built-in low-poly landscape that follows the time of day. The accent colour comes from the Backdrop.
- Gamepad navigation with a visible focus, a button legend, original sounds and haptics.
- A settings page for Atrio itself.
- A client for the Root Helper, used here to make Atrio the default home and to read temperatures.

Out of scope:

- The Device Panel and the Device Page: phase 2. Until then the Device button opens the vendor Handheld Settings.
- The Overlay over a running app: phase 3.
- App Profiles: phase 4. Touch Schemes: phase 5. The hardware driver: phase 6. Tuning: phase 7.
- Pixel-art Backdrops and more low-poly scenes: not planned yet.
- No Vendor App is disabled in this phase.

## Capabilities

### New Capabilities

- `home-screen`: the first screen of the Hub: Pinned Apps, the app in focus, clock, device readings, and how the Hub behaves as the default home.
- `app-library`: the three visibility levels of an app (Pinned App, Library, Hidden App), the Library page, and the actions that move an app between levels.
- `app-icons`: where the one-colour icon of an app comes from.
- `backdrop`: what the Hub shows behind its interface, and how the interface stays readable and takes its accent colour from it.
- `gamepad-navigation`: focus, the button map, the legend, and the sound and haptic feedback.
- `hub-settings`: the settings of Atrio itself and where the Hub keeps them.
- `root-helper`: how Atrio runs a privileged command, and what it does when the Root Helper is missing or fails.
- `privacy`: what Atrio never does with the network and with the owner's data.

### Modified Capabilities

None. This is the first change.

## Impact

- New code: one Android app module in Kotlin with Jetpack Compose, minimum SDK 33.
- New build tooling: a Gradle wrapper and a build script that limits memory and cores and keeps temporary files out of `/tmp`.
- On the device: Atrio becomes the default home. Quickstep stays enabled, because it provides the Recents screen and is the home that the system falls back to.
- Atrio calls the Root Helper of the stock firmware. See ADR 0001.
- Optional on the device: an icon pack app, such as Lawnicons, and a live wallpaper app.
