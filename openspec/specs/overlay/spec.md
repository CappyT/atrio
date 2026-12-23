# overlay Specification

## Purpose

The Overlay brings the Device Panel, the live readings and the actions on the running app over that app, so the owner changes the device without a trip to the Hub.

## Requirements

### Requirement: Open with a long press of Home
When an app other than the Hub is in front and the screen is unlocked, a long press of the Home button SHALL open the Overlay over that app. The long press time SHALL be the long press time of the system. The app SHALL stay in front, below the Overlay.

#### Scenario: Long press over a game
- **WHEN** a game is in front and the owner holds the Home button for the long press time
- **THEN** the Overlay opens over the game with the resume row of the session panel in focus, and the game is still the app in front

#### Scenario: Long press on the Hub
- **WHEN** the home screen is in front and the owner holds the Home button for the long press time
- **THEN** the Overlay does not open, and the home screen is shown

#### Scenario: Lock screen
- **WHEN** the lock screen is shown and the owner holds the Home button for the long press time
- **THEN** the Overlay does not open

### Requirement: Layout
The Overlay SHALL draw a veil over the app, the performance bar at the top left, the session panel at the bottom left and the Device Panel at the right. While the owner edits a Touch Scheme, the scheme editor and the markers SHALL show in place of the two panels. While the owner places an element, only the markers and the legend SHALL show. The Device Panel SHALL have the content and the behaviour of the Device Panel of the home screen.

#### Scenario: Overlay opens
- **WHEN** the Overlay opens over an app
- **THEN** the performance bar, the session panel with the name of the app, and the Device Panel are shown over the veil

### Requirement: The app gets no input
While the Overlay is open, no button press and no touch SHALL reach the app below it.

#### Scenario: Confirm in the Overlay
- **WHEN** the Overlay is open over a game and the owner presses A
- **THEN** the Overlay runs the action in focus, and the game gets no key event

### Requirement: Close
Back, the Device button, the resume row and a tap outside the two panels SHALL close the Overlay and give the focus back to the app. While the profile editor shows in place of the session panel, Back SHALL return from the editor to the session panel. In the scheme editor, Back SHALL go back one page, and from the first page to the two panels. The Home button SHALL close the Overlay and show the home screen. The Overlay SHALL close when the screen turns off.

#### Scenario: Back
- **WHEN** the Overlay is open and the owner presses B
- **THEN** the Overlay closes, and the app in front gets the button presses again

#### Scenario: Home button in the Overlay
- **WHEN** the Overlay is open and the owner presses the Home button
- **THEN** the Overlay closes, and the home screen is shown

#### Scenario: Screen off
- **WHEN** the Overlay is open and the screen turns off
- **THEN** the Overlay is closed when the screen turns on again

#### Scenario: Back in the profile editor
- **WHEN** the profile editor shows in the Overlay and the owner presses B
- **THEN** the session panel shows again, and the Overlay stays open

### Requirement: Focus between the panels
In the Overlay, L1 SHALL move the focus to the session panel and R1 SHALL move it to the Device Panel. While the profile editor shows in place of the session panel, L1 SHALL move the focus to the editor. While the scheme editor shows, L1 and R1 SHALL do nothing. Only the panel with the focus SHALL show it. Up, down, left, right and confirm SHALL act in the panel with the focus.

#### Scenario: To the Device Panel
- **WHEN** the session panel has the focus and the owner presses R1
- **THEN** the performance row of the Device Panel has the focus, and the session panel shows no focus

#### Scenario: Back to the session panel
- **WHEN** the Device Panel has the focus and the owner presses L1
- **THEN** the resume row of the session panel has the focus

#### Scenario: Change a value
- **WHEN** the fan row of the Device Panel in the Overlay has the focus with the Smart mode and the owner presses right
- **THEN** the device holds the Sport fan mode, and the game stays below the Overlay

### Requirement: Way to the Device Page
In the Overlay, the options button SHALL close the Overlay and open the Device Page of the Hub, with either panel in focus. In the scheme editor the options button SHALL do nothing. Back from that Device Page SHALL bring the app back to the front, in the state it had.

#### Scenario: All settings from the Overlay
- **WHEN** the Device Panel of the Overlay has the focus and the owner presses X
- **THEN** the Overlay closes, and the Device Page of the Hub is shown

#### Scenario: All settings from the session panel
- **WHEN** the Overlay opens and the owner presses X with the resume row in focus
- **THEN** the Overlay closes, and the Device Page of the Hub is shown

#### Scenario: Back to the game
- **WHEN** the owner opened the Device Page from the Overlay over a game and presses B on the Device Page
- **THEN** the game is in front again, in the state it had before the Overlay opened

### Requirement: Legend and feedback
The Device Panel of the Overlay SHALL show its legend of the home screen. The session panel SHALL show the button that moves the focus to the other panel, and SHALL show the close button while it has the focus. A move, a change, an action and a close in the Overlay SHALL give the sound and haptic feedback of the Hub.

#### Scenario: Legend of the Device Panel
- **WHEN** the Device Panel of the Overlay has the focus
- **THEN** its legend shows the buttons for the Device Page and close, and the session panel shows the button that moves the focus to it

#### Scenario: Legend of the session panel
- **WHEN** the session panel has the focus
- **THEN** its legend shows the buttons for the Device Panel and close

### Requirement: Touch in the Overlay
Each action of the Overlay SHALL be possible with a touch: a tap on a row of the session panel, the touch actions of the Device Panel, and a tap outside the two panels to close the Overlay. While the owner places an element of a Touch Scheme, a touch SHALL place that element and SHALL NOT close the Overlay.

#### Scenario: Tap the resume row
- **WHEN** the Overlay is open and the owner taps the resume row
- **THEN** the Overlay closes, and the app gets the touches again

#### Scenario: Tap outside
- **WHEN** the Overlay is open and the owner taps the veil between the panels
- **THEN** the Overlay closes, and the app gets nothing from that tap

### Requirement: Overlay service
The Overlay SHALL need one accessibility service of Atrio. At its first start of this version, the Hub SHALL turn the service on through the Root Helper and SHALL keep each accessibility service that was on. When the service is off, a long press of Home SHALL do what the system does.

#### Scenario: Root Helper works
- **WHEN** the Hub starts for the first time after the install of this version and the Root Helper is available
- **THEN** the service of Atrio is on, and each accessibility service that was on before is still on

#### Scenario: Root Helper fails
- **WHEN** the Hub starts for the first time after the install of this version and the Root Helper is not available
- **THEN** the service stays off, and the Overlay section of the settings shows it as off

#### Scenario: Owner turned the service off
- **WHEN** the owner turned the service off in the system settings and the Hub starts again
- **THEN** the service stays off
