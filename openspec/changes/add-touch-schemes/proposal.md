# Proposal

## Why

Some Android games have no gamepad support. The Controller Driver can turn buttons and sticks into touches, but only Game Assistant tells it how, with an editor that needs the touch screen. This change is phase 5 of `docs/roadmap.md`: Touch Schemes. Atrio keeps one Touch Scheme per app, sends it to the Controller Driver, and edits it with the gamepad over the running game. With it, Game Assistant has no work left and the owner can turn it off.

## What Changes

- A Touch Scheme belongs to one Android package. It holds elements: a tap, a swipe in four directions, or a virtual stick, each with its button or stick and its place on the screen.
- Atrio sends the Touch Scheme when its app is in the front, and an empty scheme when the app leaves or the Overlay is open.
- The session panel of the Overlay gains the row "Touch scheme". It opens the editor over the game: the markers of the elements show at their places, and the owner moves one with the D-pad, the stick or a finger.
- The editor offers the built-in schemes of Game Assistant for the app in front. Atrio reads them from the installed APK: no vendor file enters the repository.
- The settings gain a row "Game Assistant" that turns the app off and on. Atrio sends schemes only while Game Assistant is off, because Game Assistant replaces the scheme of any other client.

Out of scope:

- An import of the owner's own schemes from Game Assistant: the owner stored none (measured).
- An editor for the camera, the skills and the timed taps of a built-in scheme. Atrio keeps these elements, sends them, and can move or remove them.
- Macros, gyro aim and the mouse mode.
- Several schemes for one app.
- An edit from the Library: the places need the picture of the game.

## Capabilities

### New Capabilities

- `touch-schemes`: the content of a scheme, when it applies, the editor and the built-in schemes.

### Modified Capabilities

- `session-actions`: the session panel gains the row "Touch scheme".
- `hub-settings`: the Overlay section gains the row "Game Assistant".

## Impact

- New code in the app: a package `schemes`, a client of the Controller Driver binder, a driver that follows the app in front.
- The Overlay service drives the schemes. Without the service, no scheme applies.
- The store gains the schemes. A rollback to phase 4 loses them.
- The manifest gains `<queries>` for `com.rp.mapping` and `com.rp.gameassistant`. No permission is new.
- The version catalog gains `org.json` for the JVM tests only, for the same reason as `kxml2`: the Android stub of the class throws in a JVM test.
