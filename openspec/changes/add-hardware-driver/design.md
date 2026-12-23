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
| Smart while charging | Kept, but the key `fan_mode` does not change | The vendor writes the key and restores it, which races with the App Profiles |
| CPU at 90 C or more | At least the duty of Sport in every mode, also Off | No other guard covers a wrong mode |
| `force_landscape_when_output_video`, `secondary_screen_power_switch` | Not applied | Both need a vendor window or a second panel |

### Structure

| Package | Holds | May import |
|---|---|---|
| `driver` | Pure rules: `FanRules`, `FanMachine`, `ChargeRules`, `LedRules`, `HapticRules`, `InputRules`, `VideoRules`. The scripts `watchdog.sh` and `swap.sh` are assets in `driver/`, so a test runs the same file | `device`, `schemes` |

- `HardwareDriver` in the base package collects the keys and events. The fan has a queue of its own. The other writes have a second queue and a `RootShell` of their own. The swap job runs on a third client, because one client holds one call.
- `PackageState` holds the lookup and the receiver that `GameAssistant` has today, with the package as a parameter. `GameAssistant` and the driver use it.
- While `com.rp.settings` is installed, or the state is not known, the driver holds no observer and writes nothing.
- `readCpuTemperature` in `device/ReadingParsers.kt` gains the source, the range and the rule of one value for each type. The readings bar and the fan so use one temperature.
- Each function restarts after an exception. A root write repeats every second until the Root Helper runs it or a newer value comes.
- When the vendor app comes back, the driver writes state 1 and the duty of Sport, and stops.

### Fan

- A key that is absent or does not parse takes the vendor default: `fan_mode` 1, `fan_speed` 25000, source `CPU`. Another number in `fan_mode` acts as Smart.
- Order of a write: `state`, then `duty`, then a read of both. Off is 0 and 0. `fan_speed` from 0 to 100 gives `25000 + 25000 * v / 100`. Another value is raw, from 0 to 50000.
- Smart ticks every 4000 ms. The mean takes each zone that reads and lies in -30 to 250 C, one value for each type. No value gives the duty of Sport.
- The duty is the vendor curve with its truncation to a whole percent: 55 C gives 16000. Below 25 C it is 0.
- Every mode ticks while the driver holds the fan, also Off: Smart every 4 s, the others every 10 s. A tick repairs a lost write. With 90 C or more the duty is at least 25000.
- `FanMachine` is pure. Its inputs are the mode, the speed, the screen, the charge state and a tick. Its outputs are the state, the duty and the time of the next tick.
- The screen off with no charge gives state 0 and no tick. The driver holds a wake lock of 2 s for that write. The screen on applies after 500 ms, and a screen off cancels it.
- A charge start makes Smart the effective mode. A charge that already runs when the driver starts does not count, so a restart of Atrio keeps the mode of the owner. A change of `fan_mode` or `fan_speed` ends that, and so does the charge end. The key stays as it is.
- `FanBootReceiver` is `directBootAware` and gets `LOCKED_BOOT_COMPLETED`. With the vendor app absent it writes state 1 and the duty of Sport. It uses no store. This covers the time before the service is bound.

### Watchdog

- Atrio writes the heartbeat only after the read of `state` and `duty` gave the values that it wrote. A tick that fails so leaves an old heartbeat. The file holds the uptime in seconds and the boot id.
- `watchdog.sh` is a shell loop with a check every 5 s. A heartbeat is old when it is missing, has another boot id, has a time in the future, or is older than 15 s. The longest tick is 10 s.
- The console is in use when it is awake, charges, or has a display on DP. Only a clear answer of `dumpsys power` means asleep.
- After two old checks in a row in use, the loop acts. It writes state 1 and the higher value of the current duty and 25000. Awake and with no display on DP, it also turns the panel on.
- The time asleep does not count, so a wake gives Atrio one check to confirm the fan.
- A fan that the loop started stops when the console is no longer in use and is cool.
- With 90 C or more it raises the duty to 25000, whatever the heartbeat says.
- The loop ends only when a process `com.rp.settings` runs. An uninstall of Atrio so leaves the fan at Sport.
- The script is at `<files>/watchdog/watchdog.sh`, outside the folder that `RootShell` empties. Its start is `setsid sh <file> </dev/null >/dev/null 2>&1 &`. The whole loop is in one function, so the shell needs the file only at the start.
- The lock file holds the pid, the boot id and the version of the script. Another boot id, another version or a pid with another command line does not count, and an older loop is ended. Atrio checks the lock at its start and every 60 s.

### Charge, LEDs, haptics

- As the vendor, with the order of the writes in the facts. The charge and haptic nodes go through the Root Helper, the LED and fan nodes are direct.
- The haptic strength takes the nearest of the four known values. The vendor writes a text for another value.
- A screen off cancels the pending LED apply.

### Input settings

The driver opens its own `ControllerClient`. `SchemeConnection` gains one call for each of the codes 6, 12, 14, 27, 32 and 33. At a connect it sends 12, 14, 32, 33, 6 and 27. The defaults are 0.05 for the sticks, 0.15 for the triggers and 2 for the trigger mode.

`SchemeParcel.write` gains a header with the id, the two flags, the two times and the version. Its default is what it writes today. The fallback has the id `gamepad` or `flipped_gamepad`, both flags true, both times 1, version 0 and no titles.

### Video output

- `DisplayManager` only says that something changed. `/sys/class/drm/card0-DP-1/status` decides, because the virtual display of a recording is also a display of Atrio.
- Connected: `bl_power` 1 and `en_backlight` 0 when `close_screen_when_output_video` is not 0, the two properties at 1, `lid_behavior` 0, and a screen wake lock when `no_auto_sleep_when_output_video` is not 0.
- Not connected, also at the start: the reverse. The writes go through the Root Helper.
- `dp_state/state` is 0 at the screen off, and 1 at 500 ms after the screen on. At the start the driver writes 0 to the `extcon-demo` node for the DP audio.

### Swap

`swap.sh` gets the size in bytes as a text, because the shell of the console counts with 32 bits. It runs once per start of the console, 10 s after the attach, through the Root Helper with a limit of 120 s. It ends at once when `/proc/swaps` names the file. It needs 6 GB free to create the file.

### Tool

`tools/handheld-settings backup|remove|restore`. Root comes from the action `ROOT` of the probe in the debug build, because adb has no Root Helper. The release build does not have it.

- `backup` needs the debug build. It refuses when the app is not installed. It writes a new dated folder, never over an old one. It copies each file alone, compares the list and each checksum with the device, and warns when an older backup has more `shared_prefs` files.
- `remove` refuses when the last backup is not complete or differs from the device, when the installed Atrio has no `FanBootReceiver`, or when the Overlay service is not bound. It removes the app, waits 14 s, restarts, and waits 90 s for the log line `AtrioDriver: fan applied` and for the loop. When one is missing, it runs `restore` by itself.
- `restore` first does what needs only adb: install the app, 14 s, restart, check the process. Then, with the debug build, it puts the files back. Without it, it says that they are missing.
- An older build of Atrio has no driver: `restore` comes before its install. `CLAUDE.md` and the README say so.

## Device checks

With Handheld Settings installed, so with no removal:

1. A detached loop survives the end of the Root Helper call and of the process of Atrio.
2. The backup equals the device, file by file.
3. No node changes hands: the fan duty follows the vendor for 60 s with the build installed.

With Handheld Settings removed, in a session with the owner:

4. Every scenario of the spec, first the fan, then the watchdog with the process of Atrio ended.
5. `restore` brings the app and its files back.

## Risks

- A defect in the fan loop heats the device. The guard at 90 C is in the driver and in the watchdog. The first check with the app removed logs the temperature and stops at 70 C.
- The accessibility service can be turned off by the owner or by Android. The watchdog then runs the fan at Sport.
- Between the kernel start and `LOCKED_BOOT_COMPLETED` nobody drives the fan. Its state then is not measured.

## Migration Plan

Install the build, run `backup`, run `remove`. Rollback: `restore`. The part that brings the vendor driver back needs only adb.
