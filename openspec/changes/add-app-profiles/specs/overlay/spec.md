## MODIFIED Requirements

### Requirement: Close
Back, the Device button, the resume row and a tap outside the two panels SHALL close the Overlay and give the focus back to the app. While the profile editor shows in place of the session panel, Back SHALL return from the editor to the session panel. The Home button SHALL close the Overlay and show the home screen. The Overlay SHALL close when the screen turns off.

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
In the Overlay, L1 SHALL move the focus to the session panel and R1 SHALL move it to the Device Panel. While the profile editor shows in place of the session panel, L1 SHALL move the focus to the editor. Only the panel with the focus SHALL show it. Up, down, left, right and confirm SHALL act in the panel with the focus.

#### Scenario: To the Device Panel
- **WHEN** the session panel has the focus and the owner presses R1
- **THEN** the performance row of the Device Panel has the focus, and the session panel shows no focus

#### Scenario: Back to the session panel
- **WHEN** the Device Panel has the focus and the owner presses L1
- **THEN** the resume row of the session panel has the focus

#### Scenario: Change a value
- **WHEN** the fan row of the Device Panel in the Overlay has the focus with the Smart mode and the owner presses right
- **THEN** the device holds the Sport fan mode, and the game stays below the Overlay
