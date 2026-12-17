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
- A marker on a second line is lost, so `{ cmd; } 2>&1; echo "@@atrio:$?"` returns the first line of `cmd` and no marker. This command returns the exit code on the one line: `o=$({ cmd; } 2>&1); c=$?; echo "$c|$o"`. It returns `1|ls: /nonexistent-atrio: ...` for a failing `ls`, `3|` for `(exit 3)` and `0|a\x1eb\x1ec` when the output joins lines with 0x1E. The wrapper adds 35 bytes to the command, or 67 bytes with the 0x1E join, so the command may be 220 or 188 bytes long.
- A command of 256 bytes or more is cut. The cut command runs. A 301-byte `echo` of `a` and `Z` printed 251 `a` and then `1` instead of `Z`. Do not send such a command.
- A script file has no length limit. `sh <file>` ran a file with a 2005-byte `echo` line, and the reply held all 2002 bytes of the output. The reply is not capped at 256 bytes.
- A file written by the helper belongs to root, mode 0600, and the app cannot read it. Read it through the helper.

## Limits

- The helper runs only the first 255 bytes of a command (measured). It drops the rest without an error. Keep a command under 255 bytes, or write a script file and run the file.
- The reply holds the first line of stdout (measured). Join values on one line: `echo $(cat a) $(cat b)`.
- Send one call at a time. A call can hang: bound each call with a timeout. The measurement saw no hang.
- Quote a value that contains `#`: the shell reads `#` as the start of a comment.

## Reach

- `adb shell service call PServerBinder` fails with "Service PServerBinder does not exist": SELinux hides the service from the shell domain (measured 2026-12-17).
- An app in the `untrusted_app` domain can call it (measured 2026-12-17 from the app process of Atrio: `ServiceManager.getService("PServerBinder")` returns the binder).
- The identity is root (`uid=0`) in the domain `pservice` (measured with `id`).
