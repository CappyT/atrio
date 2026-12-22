# Verification

Date: 2026-12-23. Device: the Retroid Pocket 6 over adb, with Handheld Settings installed. Scripts and logs are in `.scratch/checks/p6/`.

| Check of the design | Result | Evidence |
|---|---|---|
| 1 The detached loop outlives the call and Atrio | Pass on fake nodes. The real `watchdog.sh` ran in the shell of the console, started the fake fan with 1 and 25000 after two checks, and removed its lock after the process of Atrio had ended | `s1-installed.log` |
| 2 The backup equals the device | Pass with zero files: the app holds no preference file since the removal of 2026-12-23. A backup with files is tested only with the fake adb | `s2-backup.log`, `tools/test/handheld-settings-test.sh` |
| 3 No node changes hands | Pass for 15 s, not the 60 s of the design. The driver logged nothing, made no watchdog folder, and the fan kept the vendor duty of 10000 | `s1-installed.log` |

From the app process, `boot_id`, the DP status and both fan nodes are readable.

## Not checked

Nothing here ran with Handheld Settings removed. These points need that, in a session with the owner:

- Every scenario of the spec on the real nodes, first the fan and its temperature.
- The fan between the kernel start and `LOCKED_BOOT_COMPLETED`, and during suspend.
- M1, M2 and Back after code 6, also with a Touch Scheme active.
- The DP status at the moment that Android reports the display as gone. An old value would leave the internal screen off.
- `swapon` on the existing file after a restart.
- `tools/handheld-settings remove` and `restore` on the console.
