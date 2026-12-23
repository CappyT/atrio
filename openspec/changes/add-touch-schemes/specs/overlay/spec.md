## MODIFIED Requirements

### Requirement: Layout
The Overlay SHALL draw a veil over the app, the performance bar at the top left, the session panel at the bottom left and the Device Panel at the right. While the owner edits a Touch Scheme, the scheme editor and the markers SHALL show in place of the two panels. While the owner places an element, only the markers and the legend SHALL show. The Device Panel SHALL have the content and the behaviour of the Device Panel of the home screen.

#### Scenario: Overlay opens
- **WHEN** the Overlay opens over an app
- **THEN** the performance bar, the session panel with the name of the app, and the Device Panel are shown over the veil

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

### Requirement: Touch in the Overlay
Each action of the Overlay SHALL be possible with a touch: a tap on a row of the session panel, the touch actions of the Device Panel, and a tap outside the two panels to close the Overlay. While the owner places an element of a Touch Scheme, a touch SHALL place that element and SHALL NOT close the Overlay.

#### Scenario: Tap the resume row
- **WHEN** the Overlay is open and the owner taps the resume row
- **THEN** the Overlay closes, and the app gets the touches again

#### Scenario: Tap outside
- **WHEN** the Overlay is open and the owner taps the veil between the panels
- **THEN** the Overlay closes, and the app gets nothing from that tap
