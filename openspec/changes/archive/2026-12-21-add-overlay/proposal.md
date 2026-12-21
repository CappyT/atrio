# Proposal

## Why

While a game runs, the owner can change a Device Function only through the Quick Settings tiles or by a trip to the Hub, and the only live readings come from the floating icon of Game Assistant, which takes touch only. This change is phase 3 of `docs/roadmap.md`: the Device Panel of phase 2 comes over the running app with a long press of Home, with live readings and actions on the running app. It also covers the readout and the capture of Game Assistant, which phase 5 disables.

## What Changes

- The Overlay: a long press of the Home button over a running app opens a layer with a performance bar, a session panel and the Device Panel of phase 2. The gamepad and touch drive it. The game stays below it.
- While the service of Atrio is on, Atrio keeps the value of the vendor setting `prevent_press_home_accidentally` as its own Home protection, and holds the vendor setting at 0. When the service goes off, Atrio gives the value back to the vendor setting.
- A short press of Home over a running app still shows the home screen. Atrio takes over the vendor setting that asks for a second press within 2 s, and applies that rule itself, so the setting does not block the long press.
- The session panel names the app in front and holds four actions: resume, screenshot, screen recording, close the app.
- Screen recording: video and the sound of the app, to a file in the shared Movies folder of the device. The owner starts and stops it from the session panel. The file holds no frame of the Overlay.
- Close the app: the first confirm on its row stops the app in front, with no question, and shows the home screen.
- The performance bar: frame rate, CPU load, memory in use, temperature, power and clock, in a bar that is more compact than the bar of the mock. It shows in the Overlay. A switch in the settings and a tile of the Device Panel keep it over every app while the Overlay is closed.
- L1 and R1 move the focus between the session panel and the Device Panel.
- The options action of the Device Panel in the Overlay opens the Device Page of the Hub. Back from that page brings the app back to the front.
- An accessibility service of Atrio takes the Home key over a running app, sees which app is in front, and draws the Overlay and the performance bar. The Hub turns the service on through the Root Helper at its first start of this version, and the settings show its state.
- Atrio records sound only from the apps, never from the microphone. The permission for the sound of an app is the microphone permission of Android.

Out of scope:

- The touch scheme action of the mock: phase 5.
- The profile line and the profile action of the mock: phase 4, App Profiles.
- Tuning in the Overlay: phase 7.
- The removal of Game Assistant: phase 5. Game Assistant stays enabled in this phase.
- A choice of the corner of the performance bar, and readings of the GPU.

Device measurements decide ten points of the design before the wiring starts, among them the route of the Home key, the kind of window of the Overlay, and the source of the frame rate and of the CPU load. `design.md` names each one and its fallback.

## Capabilities

### New Capabilities

- `overlay`: how the Overlay opens over a running app and closes, its layout, its focus between the two panels, its legend, touch, and the way to the Device Page and back.
- `session-actions`: the actions on the app in front: resume, screenshot, screen recording, close.
- `performance-bar`: the live readings of the bar, how often they change, the bar in the Overlay and the bar over apps.

### Modified Capabilities

- `home-screen`: a short press of Home over a running app follows the Home protection of Atrio, and a long press opens the Overlay.
- `device-functions`: the live readings also run while the Overlay or the performance bar over apps is shown.
- `hub-settings`: a new Overlay section with the switch of the performance bar over apps, the switch of the Home protection, and the state of the accessibility service.
- `gamepad-navigation`: the button map of the pages does not hold in the Overlay, which has its own map.
- `privacy`: Atrio records no sound from the microphone.

## Impact

- New code in the app: the accessibility service in the base package, the packages `overlay` and `capture` (with the foreground service of the recording), two parameters of the Device Panel, and new readings in `device`.
- The manifest gains an accessibility service, a foreground service of type media projection, and the permissions for the recording: microphone, notifications, foreground service. The Root Helper grants the microphone and notification permissions and the media projection operation, so no system dialog shows.
- On the device: Atrio adds its service to the enabled accessibility services and keeps the services that were there. It changes the vendor setting `prevent_press_home_accidentally`. The performance bar call the Root Helper once a second, on a third client, while the bar shows. ADR 0001 gets the third client.
- The version catalog gets no new entry: the recording uses the media classes of the platform.
