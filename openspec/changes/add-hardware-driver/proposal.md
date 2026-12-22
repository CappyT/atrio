# Proposal

## Why

Handheld Settings (`com.rp.settings`) applies the Device Functions to the hardware. It runs with system identity, and ADR 0003 decides that Atrio replaces it. This change is phase 6 of `docs/roadmap.md`: the Driver.

## What Changes

- Atrio observes the same settings keys as Handheld Settings and applies them: fan, charge, stick LEDs, haptic strength, input settings, video output and the swap file.
- The driver of Atrio works only while Handheld Settings is not installed for the user. With it installed, Atrio writes no node.
- A watchdog outside the process of Atrio starts the fan when Atrio stops.
- A script on the workstation saves the data of Handheld Settings, checks the copy, removes the app for the user, and puts it back.

Out of scope, because the RP6 does not use them or the key is at a default that does nothing:

- The equalizer, the virtual joystick, the vendor mouse mode, the process limit, the process cleaner and `keep_screen_on` with no video output.
- The start of an app on M1, the remap screens and the dead zone dialogs. The stored values still apply.
- An editor for the fan curve. The default curve applies.
- The dialog "Use USB for". Android keeps its own USB notification.

## Capabilities

### New Capabilities

- `hardware-driver`: when Atrio drives the hardware, what it applies, and what happens when it stops.

## Impact

- New code: a package `driver` with the pure rules, and a `HardwareDriver` in the base package that the Overlay service starts.
- The manifest gains `<queries>` for `com.rp.settings`.
- New tool `tools/handheld-settings`, for the workstation.
- With Handheld Settings installed, nothing changes for the owner.
