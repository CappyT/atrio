# Root Helper (`PServerBinder`)

The stock firmware has a binder service that runs a shell command as root for the caller. Atrio uses it for every privileged action. See [ADR 0001](../adr/0001-unrestricted-root-helper.md).

Sources: decompiled vendor apps of firmware `RP6_V1.0.0.406` (`RetroidLauncher` class `com.romlauncher.core.command.PServiceBridgeV2`, `RPSettings` class `W0.b`), and the open-source projects argosy-launcher, handheld_buddy, pulse, RP5-Power-On-Demand and megingiard.

## Protocol

- The service name is `PServerBinder`. The binary is `/system/bin/pservice`, started at boot.
- Get the binder with reflection: `android.os.ServiceManager.getService("PServerBinder")`.
- Call `transact(0, data, reply, 0)`. There is no interface token.
- `data` holds one string array: `writeStringArray([command, flag])`. The vendor code sends flag `"1"` when it reads the output and `"0"` when it does not.
- `reply.createByteArray()` returns stdout as bytes. A command with no output gives an empty array. There is no exit code.

## Measured values

All values come from `app/src/androidTest/kotlin/sh/cappyt/atrio/root/RootHelperMeasureTest.kt`, run on the RP6 (2026-12-17) from the app process of Atrio. The test calls the binder directly with the protocol above. The device lock command is `tools/with-device ./gw :app:connectedDebugAndroidTest`. The test logs each call with the tag `AtrioRootMeasure`. A call takes 3 to 13 ms.

| Value | Result | Command |
|---|---|---|
| Identity | `uid=0(root) gid=0(root) groups=0(root) context=u:r:pservice:s0` | `id` |
| UID only | `0` | `id -u` |
| SELinux context of the helper | `u:r:pservice:s0` | `id -Z` |
| SELinux mode | `Permissive` | `getenforce` |
| Longest command that runs completely | 255 bytes | `echo <a x n>Z`, grown and bisected: the reply equals the `a` run plus `Z` up to a 255-byte command, and not from 256 bytes |
| Lines returned | 1 | `echo l1;echo l2;echo l3` returns `l1\n`. `printf 'a\nb\nc\n'` returns `a\n` |
| Flag `"1"` | Reply holds the first stdout line | `echo flagtest` |
| Flag `"0"` | Same reply as flag `"1"`: `flagtest\n`. The command runs | `echo flagtest` |
| Command with no output | Empty byte array, no `null` text | `echo -n` |
| Read a file of Atrio | Works. Returns the content the app wrote | `cat /data/user/0/sh.cappyt.atrio/files/<file>` |
| Write a file of Atrio | Works with both flags | `echo written-by-root > /data/user/0/sh.cappyt.atrio/files/<file>` |
| Owner of a file the helper writes | `-rw------- root root u:object_r:app_data_file:s0`. The app gets `EACCES` when it reads the file | `ls -lZ <file>` |
| Delete a file the helper wrote | Works | `rm -f <file>` |

Findings that the client depends on:

- The reply holds only the first line of stdout. Join lines in the command. `echo $(printf 'a\nb\nc')` returns `a b c\n`. `echo "$(printf 'a\nb\nc')"` returns `a\n`.
- The byte 0x1E passes. `x=$(printf 'a\nb\nc'); s=$(printf '\036'); echo "${x//$'\n'/$s}"` returns `a\x1eb\x1ec\n`. The shell supports `${x//pattern/text}` and `$(...)`.
- The helper captures stdout only. `ls /nonexistent-atrio` returns an empty reply. `{ ls /nonexistent-atrio; } 2>&1` returns `ls: /nonexistent-atrio: No such file or directory\n`.
- A marker on a second line is lost, so `{ cmd; } 2>&1; echo "@@atrio:$?"` returns the first line of `cmd` and no marker. The exit code must go on the one line of the reply.
- The client sends `o=$({<newline><cmd><newline>} 2>&1); c=$?; s=$(printf '\036'); printf '%s\n' "$c|${o//$'\n'/$s}"`. It returns `1|ls: /nonexistent-atrio: ...` for a failing `ls`, `3|` for `(exit 3)` and `0|a\x1eb\x1ec` when the output joins lines with 0x1E. The wrapper adds 75 bytes to the command, so the command may be 180 bytes long (measured 2026-12-17: the wrapper with `printf '%s' 'a\b\\c'` is 95 bytes and returns `0|a\b\\c`).
- The wrapper prints with `printf`, not `echo`: the `echo` of the helper shell reads backslash escapes. `echo 'a\b' 'a\\b' 'a\nb'` returns a backspace for `\b`, `a\b` for `a\\b` and a line break for `\n`. `printf '%s\n' 'a\b' 'a\\b'` returns `a\b` and `a\\b` unchanged (measured 2026-12-17).
- The helper runs a command that holds a newline. `echo a<newline>echo b` returns `a\n`, the first line of stdout (measured 2026-12-17). The client puts the command on its own line in the wrapper: an unquoted `#` at the end of the command then comments out only that line. `o=$({<newline>echo a #b<newline>} 2>&1); c=$?; echo "$c|$o"` returns `0|a`. The same command on the wrapper line, `o=$({ echo a #b; } 2>&1); ...`, comments out the rest of the wrapper and returns an empty reply.
- A command of 256 bytes or more is cut. The cut command runs. A 301-byte `echo` of `a` and `Z` printed 251 `a` and then `1` instead of `Z`. Do not send such a command.
- A script file has no length limit. `sh <file>` ran a file with a 2005-byte `echo` line, and the reply held all 2002 bytes of the output. The reply is not capped at 256 bytes.
- A file written by the helper belongs to root, mode 0600, and the app cannot read it. Read it through the helper.

## Limits

- The helper runs only the first 255 bytes of a command (measured). It drops the rest without an error. Keep a command under 255 bytes, or write a script file and run the file.
- The reply holds the first line of stdout (measured). Join values on one line: `echo $(cat a) $(cat b)`.
- A call hangs while a command keeps a foreground child that ignores the end signal: `timeout 2 sh <file>` with a `sleep` in the file did not return in 8 s (measured 2026-12-17, see "Phase 2 measurements"). Bound each call with a timeout and end a command as the recipe below says.
- The helper runs three calls at once (see "Three clients at once"): the client sends one call at a time by its own rule, not because the helper needs it.
- Quote a value that contains `#` when you send a command without the client: the shell reads `#` as the start of a comment. The client sends the command on its own line, so a `#` ends at the end of the command.

## Reach

- `adb shell service call PServerBinder` fails with "Service PServerBinder does not exist": SELinux hides the service from the shell domain (measured 2026-12-17).
- An app in the `untrusted_app` domain can call it (measured 2026-12-17 from the app process of Atrio: `ServiceManager.getService("PServerBinder")` returns the binder).
- The identity is root (`uid=0`) in the domain `pservice` (measured with `id`).

## Phase 2 measurements

Measured on 2026-12-17 from the app process, with `app/src/androidTest/kotlin/sh/cappyt/atrio/root/RootHelperPhase2MeasureTest.kt` (tag `AtrioRootPhase2`). The test runs only with the instrumentation argument `rootPhase2`.

### Time limit of a command

- `timeout` is in the helper shell: `/system/bin/timeout`, a link to Toybox 0.8.6. Its options are `-s SIGNAL`, `-k DURATION` and the duration. `setsid` is in `/system/bin` too.
- `timeout 2 sleep 10` returns after 2.03 s with exit code 124. `timeout -s KILL 2 sleep 10` returns after 2.03 s with code 137. `timeout 2 sleep 1` returns after 1.05 s with code 0.
- `timeout 2 sh <file>`, where the file starts `sleep N`: the call did not return in 8 s. After 8 s the `timeout`, the `sh` and the `sleep` were all alive. The default end signal does not end `sh` here. The call returned only after the test killed the processes by PID.
- `timeout -s KILL 2 sh <file>` returns after 2.1 s with code 137. The `sh` ends. The `sleep` child stays alive with parent 1, and nothing ends it.
- The same holds for `timeout -k 1 2 sh <file>` (3.1 s, code 137), for a file with `sleep N &` and `wait`, and for `timeout -s KILL 2 sh <file> > out 2>&1`. The `sleep` survives in each case.
- `setsid sh <file> > out 2>&1 & q=$!; sleep 2; kill -9 -- -$q` ends the whole process group. The call returns after 2.1 s, and no process of the file stays.
- Recipe that ends a command and its children at the limit, and returns the exit code. The test ran it with `sh <recipe> <file> <seconds>`:

```
setsid sh "$1" > "$1.out" 2>&1 &
q=$!
setsid sh -c 'sleep "$1"; kill -9 -- -"$2"' x "$2" "$q" > /dev/null 2>&1 &
w=$!
wait $q
rc=$?
kill -9 -- -$w 2>/dev/null
echo rc=$rc $(head -c 100 "$1.out")
```

- With the recipe, a file that runs `echo hi; exit 3` returns `rc=3 hi` after 137 ms and leaves no process (the watchdog also ends). A file that runs `sleep` past a limit of 2 s returns `rc=137` after 2.16 s and leaves no process.

### Parallel calls

- A second call that starts 500 ms into a call with `sleep 5` returns in 18 ms. The first call returns after 5.03 s. The helper does not queue calls.

### Script file of 2000 characters

- The app wrote a file of 2000 characters to `files/`. The helper ran `sh <file>`: the exit code is 0 and the last statement wrote its marker. The reply came after 26 ms.
- The script file belongs to the app (`-rw------- u0_a216 u0_a216 u:object_r:app_data_file`). Root reads it.
- The marker file that the script wrote belongs to `root` (`-rw------- root root`). The app cannot read it (`EACCES`).
- The app can delete its script file. The app can also delete the marker of root: `File.delete()` returned `true`, because the app owns the folder. Root can delete both.

### Start of a screen that is not exported

- `am start -n com.rp.settings/com.ro.settings.activity.InputControlActivity` through the helper returns `Starting: Intent { cmp=... }` in 42 ms. After 2 s the top resumed activity is `InputControlActivity` and the screenshot shows the "Input control" screen: disable joysticks, gamepad test, joystick calibration, dead zone radius, analog trigger travel.
- `input keyevent 3` through the helper brings back `sh.cappyt.atrio/.HomeActivity` within 1.5 s.

## Limit script

The client writes the file `limit.sh` in its folder when the file is missing. `RootShell.runScript` runs a command as `cd <folder> && sh limit.sh <n>.sh <seconds>`, with no wrapper of phase 1. The folder is in the command once, and the script, its output file and its end file are relative to the folder. When the command is longer than 255 bytes in UTF-8, the client sends nothing and returns the failure "not available". The text of the script is the constant `LIMIT_SCRIPT` in `app/src/main/kotlin/sh/cappyt/atrio/root/LimitScript.kt`:

```
setsid sh "$1" > "$1.out" 2>&1 &
q=$!
setsid sh -c 'sleep "$1"; : > "$3"; kill -9 -- -"$2"' x "$2" "$q" "$1.end" > /dev/null 2>&1 &
w=$!
wait $q
c=$?
kill -9 -- -$w 2>/dev/null
[ -e "$1.end" ] && c=T
o=$(tail -c 4000 "$1.out")
s=$(printf '\036')
printf '%s\n' "$c|${o//$'\n'/$s}"
```

- The script is the recipe of "Time limit of a command" plus the end file and the reply. The watchdog creates `<n>.sh.end` before it ends the group. The script then prints `T` in place of the exit code.
- The reply is one line `<code>|<output>`, with the lines joined by the byte 0x1E. The output is the last 4000 bytes of `<n>.sh.out`.
- The cut of `tail -c` can break the first character of the output. The client drops the continuation bytes at the start of the output.
- After the call, the client deletes `<n>.sh`, `<n>.sh.out` and `<n>.sh.end`. A new client deletes each file in its folder, `limit.sh` included.

Results (2026-12-18, RP6, `app/src/androidTest/kotlin/sh/cappyt/atrio/root/RootShellScriptDeviceTest.kt` with `-e deviceWrite 1`, tag `AtrioRootScript`):

| Case | Result |
|---|---|
| Command of 2000 bytes or more that writes the marker `/data/local/tmp/atrio-1-1` with its last statement | Exit code 0, the marker exists |
| `runScript` of `sleep 300` with a limit of 5 s | Failure "timeout" after 5.19 s. `ps -A -o ARGS` shows no `sleep 300`. The next command `echo next` returns its result |
| `runScript` of a command that prints 100000 bytes | 4000 bytes of output, exit code 0 |
| `runScript` of 99999 bytes of `€` (the cut breaks a character) | 3999 bytes, each character is `€` |
| `runScript` of `echo a`, `echo b`, `exit 3` | Lines `a` and `b`, exit code 3 |
| Folder of the client after each test | Only `limit.sh` |

## Phase 3 measurements

Measured 2026-12-21 from the process `sh.cappyt.atrio:ctlprobe` of the debug build (`ReadingsProbeService`, `app/src/debug/kotlin/sh/cappyt/atrio/probe/`). Each call sends a script file with the client wrapper of phase 1 and flag `"1"`. Evidence files are in `.scratch/checks/1.3/`.

### Three clients at once

- Three threads act as three clients. Clients 2 and 3 each ran `sleep 3; echo clientN`: both calls took 3027 and 3031 ms and returned `0|client2` and `0|client3`. At the same time client 1 read the frame counter and `/proc/stat` each second: its 4 calls took 28 to 31 ms and none waited for a sleeping call (`s1-readings.log`, section D, `d-sleep`).
- Three clients read the counter and `/proc/stat` each second for 4 rounds: the 12 calls took 27 to 36 ms, and the three calls of a round started within 9 ms of each other and ended within 9 ms of each other (`s1-readings.log`, section D, `d-read`).
- So the client `readRoot` can be a client of its own: a slow call of another client does not delay it.

### Time of the calls that the Overlay needs

| Command (one call, wrapper of the client) | Time | Reply |
|---|---|---|
| `head -n 1 /proc/stat; service call SurfaceFlinger 1013` | 25 to 33 ms (5 calls) | `0|cpu ...<0x1E>Result: Parcel(<8 hex digits>    '....')` |
| `dumpsys activity activities \| grep -m1 topResumedActivity` | 23 to 28 ms (10 calls), 13 ms without the wrapper (2 calls) | `0|    topResumedActivity=ActivityRecord{...} t<id>}`, see [framework](framework.md) |
| `dumpsys window \| grep -m1 mCurrentFocus` | 29 to 33 ms (5 calls) | `0|  mCurrentFocus=Window{... u0 <component>}` |
| `am force-stop <package>; echo gone=[$(pidof <package>)]` (the stand-in game) | 59 ms | `0|gone=[]`, the process is gone when the call returns |
| `am force-stop <package>; sleep 0.3; pidof <package>` (the close command of the design) | 380 ms | `1|` (`pidof` exit code 1, empty output: the app is closed) |
| `pidof <package>` of a running app | 25 to 30 ms | `0|<pid>` |
| `pm grant` twice and `appops set` in one call | 53 ms | each `rc=0` |
| `settings put secure enabled_accessibility_services ...; settings put secure accessibility_enabled 1` | 42 to 48 ms | `0|ok` |
| `kill <pid>` and `kill -9 <pid>` of the main process of Atrio | 18 to 21 ms | `rc=0` |
| `am force-stop sh.cappyt.atrio` while the probe service is listed | 27 to 31 ms | `rc=0`, and the firmware skips the stop (see [framework](framework.md), "Restart of the process of Atrio") |

(Evidence: `s1-readings.log` sections B, D, E, F, `s3-recording.log`, `s4-restart.log`.)

- The wrapper captures the standard error of the command. `grep -m1` closes the pipe while `dumpsys` still writes, and `dumpsys` then prints `Failed to write while dumping service activity: Broken pipe`. That line comes as a second field after the byte 0x1E. It appeared in 1 of 10 calls for the activity dump and in 4 of 5 calls for the window dump (`s1-readings.log`, E). The exit code is the one of `grep`: 0 when it found a line, 1 when it found none.
- The Root Helper kills a process of an app: `kill` and `kill -9` of the main process of Atrio returned `rc=0` and ended it (`s4-restart.log`). `adb shell` cannot do that for an app of another uid.

