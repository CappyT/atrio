# Atrio drives the hardware and replaces Handheld Settings and Game Assistant

Atrio applies the Device Functions to the hardware itself (fan PWM and its temperature loop, charge limit, stick LEDs, haptics, input settings, video output, boot swap) and, when it covers everything they did, `com.rp.settings` and `com.rp.gameassistant` are disabled. The owner wants less vendor code that runs with system identity, which no per-app firewall can isolate, and a better interface than the vendor apps give.

## Considered Options

- **Keep `com.rp.settings` as the driver and only write its settings keys.** Less work and no fan loop to write. Rejected: the vendor process stays, and Atrio inherits its behaviour.

## Consequences

- Atrio observes the same `Settings.System` keys as the vendor driver, so the Device Panel and the system Quick Settings tiles work the same before and after the switch.
- Each Vendor App is disabled only when Atrio has parity for it. Game Assistant goes first, because it uses a binder service of `com.rp.settings`.
- A fault in Atrio's fan loop leaves the fan at its last duty. The fan loop needs a watchdog that does not depend on the app process.
- `com.rp.settings` re-applies charge limit, LEDs, haptic strength, dead zones and the 4 GB swap file at each boot. Atrio must do the same at boot.
- `pm disable-user` stops Game Assistant, but not `com.rp.settings`: that app is persistent and works from its process. Atrio removes `com.rp.settings` for user 0 with `pm uninstall -k --user 0`. That deletes the preferences of the app, also with `-k`: copy `/data/user_de/0/com.rp.settings` first and check the copy. It also deletes each `Settings.System` key that the app wrote. `tools/handheld-settings` does both. `cmd package install-existing --user 0 com.rp.settings` and a restart bring it back, also with Atrio broken.
