# Design

## Context

Phase 6 of `docs/roadmap.md`. The vendor behaviour is in `docs/device/vendor-driver-behaviour.md`, the nodes and the measures in `docs/device/handheld-settings.md`, the decision in ADR 0003.

`pm disable-user` does not stop Handheld Settings. `pm uninstall -k --user 0` stops it and deletes its preferences, also with `-k` (measured 2026-12-23).

## Decisions

### Defaults that the owner can change

| Point | Default | Why |
|---|---|---|
| Who removes Handheld Settings | The owner, with `tools/handheld-settings remove` from the workstation. No row in Atrio | It needs a restart, deletes data, and the way back must work with Atrio broken |
| No readable temperature | Duty of Sport | The vendor gives duty 0 |
| Fan curve | The vendor default | No custom curve is known |
| Swap file | Used again at each start | The vendor writes 4 GB at each start, which wears the flash |
| Smart while charging | Kept, as the vendor default | Parity |

### Structure

| Package | Holds | May import |
|---|---|---|
| `driver` | Pure rules: `FanRules`, `FanMachine`, `ChargeRules`, `LedRules`, `HapticRules`, `InputRules`, `SwapScript`, `WatchdogScript` | `device`, `schemes` |

The base package gains `HardwareDriver`, which collects the keys and events and runs the writes on one queue, and `VendorDriver`, a `StateFlow` that is true while `com.rp.settings` is installed. `VendorDriver` reads at its creation, at the attach and at each package broadcast. While it is true, or not known, `HardwareDriver` holds no observer and writes nothing.

### Fan

- Order of a write: `state`, then `duty`. Off is 0 and 0.
- Smart ticks every 4000 ms. The source is `cpu`, or `gpu` when `fan_thermal_management_area` is not `CPU`. The mean takes each zone that reads and lies in -30 to 250 C. Zones with the same type each count once.
- The duty is the vendor curve with its truncation to a whole percent: 55 C gives 16000. Below 25 C it is 0.
- `FanMachine` is pure. Its inputs are the mode, the speed, the screen, the charge state and a tick. Its outputs are the writes, the next tick and the mode to store. One queue gives the writes an order, which the vendor does not have.
- A pending screen-on apply (500 ms) is cancelled by a screen off.
- The mode of before a charge is kept in the store of Atrio, so it survives a restart of the process.
- A failed write is tried again at the next tick. A fixed mode also ticks, every 10 s, for the heartbeat and to repair a lost write.

### Watchdog

- `WatchdogScript` is a shell loop that the Root Helper starts detached (`setsid`). It has no part in the process of Atrio.
- Atrio writes the heartbeat file `<files>/fan-heartbeat` at each tick: the uptime in seconds and `run` or `idle`.
- Every 10 s the loop reads it. With `run` older than 20 s, or `idle` older than 20 s with the panel lit for two checks, it writes state 1 and duty 25000.
- `/proc/uptime` counts the suspended time. After a wake the loop so waits for one more check before it acts.
- The loop ends when the file is gone. Atrio deletes it when Handheld Settings is back. A lock with the process id allows one loop only.

### Charge, LEDs, haptics

- As the vendor, with the order of the writes in the facts. The charge and haptic nodes go through the Root Helper, the LED and fan nodes are direct.
- The haptic strength takes the nearest of the four known values. The vendor writes a text for another value.
- A screen off cancels the pending LED apply.

### Input settings

The driver opens its own `ControllerClient`, whose connection gains the calls 6, 12, 14, 27, 32 and 33. At a connect it sends 12, 14, 32, 33, 6 and 27. The defaults are 0.05 for the sticks, 0.15 for the triggers and 2 for the trigger mode. The fallback config is the vendor list, written with `SchemeParcel`.

### Video output

`DisplayManager` reports the external displays, so no native monitor is needed. At a change and at the start the driver writes the nodes and keys of the table in the facts. `dp_state/state` is 0 at the screen off and 1 at 500 ms after the screen on.

### Swap

`SwapScript` runs once per start of the console, 10 s after the attach, through the Root Helper with a limit of 120 s. It ends at once when `/proc/swaps` names the file. It needs 6 GB free to create the file.

### Tool

`tools/handheld-settings backup|remove|restore`:

- `backup` copies `/data/user_de/0/com.rp.settings` and `/data/data/com.rp.settings` in two archives, then compares the list of the files and the checksum of each one with the device.
- `remove` stops when the backup is missing, differs from the device, or holds no `shared_prefs` file that the device has. Then it removes the app and restarts the console after 14 s.
- `restore` installs the app again, puts the files back with their owner and mode, and restarts.

## Device checks

With Handheld Settings installed, so with no removal:

1. A detached loop survives the end of the Root Helper call and of the process of Atrio.
2. The backup equals the device, file by file.
3. No node changes hands: the fan duty follows the vendor for 60 s with the build installed.

With Handheld Settings removed, in a session with the owner:

4. Every scenario of the spec, first the fan, then the watchdog with the process of Atrio ended.
5. `restore` brings the app and its files back.

## Risks

- A defect in the fan loop heats the device. The watchdog covers a dead process, not a wrong duty. The tests cover the curve, and the first check with the app removed logs the temperature and stops at 70 C.
- The accessibility service can be turned off by the owner or by Android. The watchdog then runs the fan at Sport.
- The device starts with no driver until the service is bound, some seconds after the unlock screen.

## Migration Plan

Install the build, run `backup`, run `remove`. Rollback: `restore`, which needs only adb and the Root Helper.
