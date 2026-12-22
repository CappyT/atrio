## MODIFIED Requirements

### Requirement: Session panel
The session panel SHALL show the name of the app in front, the values of its App Profile under the name when it has one, and these rows, from the top: resume, screenshot, record, edit profile, touch scheme, close the app. While a recording runs, the record row SHALL stop the recording, and the performance bar of the Overlay SHALL show the time of the recording.

#### Scenario: Panel over a game
- **WHEN** the Overlay opens over Dolphin, Dolphin has no profile, and no recording runs
- **THEN** the session panel shows "Dolphin" and the rows resume, screenshot, record, edit profile, touch scheme and close the app

#### Scenario: Panel over a game with a profile
- **WHEN** the Overlay opens over Dolphin, and the profile of Dolphin holds the High Performance mode and the Sport fan mode
- **THEN** the session panel shows "Profile: Maximum, fan Sport" under "Dolphin"

#### Scenario: Panel during a recording
- **WHEN** the Overlay opens while a recording of 2 minutes runs
- **THEN** the record row offers to stop the recording, and the performance bar shows 02:00

## ADDED Requirements

### Requirement: Edit the scheme from the Overlay
Confirm on the touch scheme row SHALL show the editor of the Touch Scheme of the app in front, in place of both panels of the Overlay. Back on the first page of the editor SHALL show both panels again.

#### Scenario: Open the scheme editor
- **WHEN** the touch scheme row has the focus over a game and the owner presses A
- **THEN** the scheme editor shows, the Device Panel is hidden, and the game stays in the front

#### Scenario: Leave the scheme editor
- **WHEN** the first page of the scheme editor shows and the owner presses B
- **THEN** both panels show again, with the focus on the touch scheme row
