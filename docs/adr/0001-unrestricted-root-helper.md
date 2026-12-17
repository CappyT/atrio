# Use the vendor root helper without a command allowlist

The Hub sets Device Functions and tunes the system through the firmware's Root Helper (the `PServerBinder` binder service), and it may send any shell command. Android refuses a write to the vendor's `Settings.System` keys from a normal app, and the owner wants CPU and GPU tuning and their own scripts, which a closed command list cannot cover.

## Considered Options

- **Closed allowlist of commands.** Safer, because a bug cannot run an arbitrary command as root. Rejected: it blocks tuning and owner scripts.
- **Intents only, no root.** The Hub could only open the vendor screens. Rejected: no direct control, and no Vendor App screen could be replaced.

## Consequences

- The Hub works only on the stock firmware. LineageOS has no Root Helper.
- Every command runs as root. The Hub sends commands one at a time, bounds each call with a timeout, and keeps each command under about 250 bytes, because other projects measured that the helper drops the rest.
