# Controller Driver (`com.rp.mapping`)

This Vendor App owns the built-in controller. Atrio leaves it running and talks to its binder. See [ADR 0002](../adr/0002-keep-vendor-controller-driver.md).

Source: decompiled `RsMapping.apk`, version `3.0(20260615_164638)`, firmware `RP6_V1.0.0.406`. The transport and the protocol are in the native library `librsinput.so`: those facts come from its strings and disassembly, not from Java code.

## Role

- It reads the physical controller from `/dev/input` and from the microcontroller over a serial link, `/dev/rscom` at 115200 baud.
- It creates the virtual gamepad, mouse and touchscreen that apps see, through `/dev/uinput`, `/dev/rsinput` and `/dev/rstouch`.
- It applies stick calibration, dead zones, sensitivity, the trigger mode, the ABXY layout and the M1/M2 keys.
- Its native engine turns a Touch Scheme into touches.
- It updates the microcontroller firmware from `/vendor/firmware/mcuapp_firmware.bin`.
- The app is `persistent` and has system identity. It has no boot receiver: the system starts it. Its code contains no URL.

## Binder `com.ro.mapping.sdk.IServerApi`

Bind the service with the action `com.ro.mapping.action.MAPPING_SERVICE` in the package `com.rp.mapping`. The service is exported and asks for no permission. Not yet measured: whether a call from Atrio passes SELinux.

| Code | Call |
|---|---|
| 1 | API version (returns 10) |
| 2, 3 | Register and unregister an input listener for a list of key ids |
| 4 | Set the active gamepad config (the Touch Scheme) |
| 5 | Get the current config |
| 6 | Set the fallback config (one way) |
| 7 | Clear all inputs |
| 8 | Inject events |
| 9, 10 | Set and get stick sensitivity |
| 11 | Set the combination code |
| 12, 13 | Set and get the stick dead zone |
| 14, 15 | Set and get the analog trigger dead zone |
| 16, 17 | Set and get the calibration |
| 27 | Set the gamepad name: sets `persist.sys.gamepad.type` to 1 for "X-Box", 2 for "None", else 0 |
| 28, 29 | Get and set the sensor (gyro) config |
| 30 | Set the M1/M2 custom keys |
| 32, 33 | Analog trigger on or off, digital trigger on or off |
| 36, 37, 38 | Held devices, blacklist, add or remove from the blacklist |
| 39, 40 | Fan speed and fan enable |
| 43, 44 | RP6 left stick location |

The config object is `GamepadConfig`: `id`, `titles`, `descriptions`, `builtIn`, `readOnly`, `type`, `alpha`, `toolbarLocation`, `createdTime`, `lastModifiedTime`, `downloadCount`, `version`, `packageName`, and the lists `joystickConfigs`, `keyConfigs`, `macroConfigs`, `mouseConfigs`. The Parcel layout is in `com/ro/mapping/base/config/GamepadConfig.java` lines 89 to 106 of the decompiled source.

## Constraints

- Handheld Settings and Game Assistant exit when this binder dies. Do not stop or restart the app.
- The app keeps no active scheme: it starts with a pass-through config. A client must send the scheme and the input settings again after each boot.
- The app saves only calibration, sensitivity and dead zones, in its preferences and in `/mnt/vendor/retrostation/`.
- A change of config sends the broadcast `com.retrostation.action.CURRENT_CONFIG_CHANGED`, protected by the permission `com.retrostation.permission.RECEIVE_GAME_CONFIG_CHANGE`.
