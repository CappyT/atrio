# Keep the vendor controller driver and talk to its binder

Atrio replaces Handheld Settings and Game Assistant, but it leaves `com.rp.mapping` running and sends it Touch Schemes and input settings through its exported binder (`com.ro.mapping.sdk.IServerApi`). That app is the Controller Driver: its native library owns the serial link to the controller microcontroller, the virtual gamepad that games see, and the engine that turns buttons into touches. A rewrite needs the serial protocol and the controller firmware update, and a mistake there can leave the controls unusable.

## Considered Options

- **Rewrite the Controller Driver in Atrio.** Deferred, not rejected: the owner wants it later, after the rest works.

## Consequences

- Game Assistant and Handheld Settings exit when the Controller Driver binder dies. Atrio must not kill or restart `com.rp.mapping`.
- The Controller Driver does not keep the active Touch Scheme or the input settings. Atrio must send them again after each boot.
