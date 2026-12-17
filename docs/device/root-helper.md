# Root Helper (`PServerBinder`)

The stock firmware has a binder service that runs a shell command as root for the caller. Atrio uses it for every privileged action. See [ADR 0001](../adr/0001-unrestricted-root-helper.md).

Sources: decompiled vendor apps of firmware `RP6_V1.0.0.406` (`RetroidLauncher` class `com.romlauncher.core.command.PServiceBridgeV2`, `RPSettings` class `W0.b`), and the open-source projects argosy-launcher, handheld_buddy, pulse, RP5-Power-On-Demand and megingiard.

## Protocol

- The service name is `PServerBinder`. The binary is `/system/bin/pservice`, started at boot.
- Get the binder with reflection: `android.os.ServiceManager.getService("PServerBinder")`.
- Call `transact(0, data, reply, 0)`. There is no interface token.
- `data` holds one string array: `writeStringArray([command, flag])`. The vendor code sends flag `"1"` when it reads the output and `"0"` when it does not.
- `reply.createByteArray()` returns stdout as bytes. The text `null` means no output. There is no exit code.

## Limits

These limits come from the other projects. Atrio must measure them on the RP6 before it relies on a different value.

- The helper runs only about the first 256 bytes of a command. It drops the rest without an error. Keep a command under 200 bytes, or write a script file and run the file.
- Some builds return only the first line of stdout. Join values on one line: `echo $(cat a) $(cat b)`.
- Send one call at a time. A call can hang: bound each call with a timeout.
- Quote a value that contains `#`, or the shell reads a comment.

## Reach

- `adb shell service call PServerBinder` fails with "Service PServerBinder does not exist": SELinux hides the service from the shell domain (measured 2026-12-17).
- An app in the `untrusted_app` domain can call it. The Argosy launcher did this on this device (observed 2026-12-12).
- The identity is root (`uid=0`), as megingiard verifies with `id`. Not yet measured from Atrio.
