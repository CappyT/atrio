## MODIFIED Requirements

### Requirement: Session panel
The session panel SHALL show the name of the app in front, the values of its App Profile under the name when it has one, and these rows, from the top: resume, screenshot, record, edit profile, close the app. While a recording runs, the record row SHALL stop the recording, and the performance bar of the Overlay SHALL show the time of the recording.

#### Scenario: Panel over a game
- **WHEN** the Overlay opens over Dolphin, Dolphin has no profile, and no recording runs
- **THEN** the session panel shows "Dolphin" and the rows resume, screenshot, record, edit profile and close the app

#### Scenario: Panel over a game with a profile
- **WHEN** the Overlay opens over Dolphin, and the profile of Dolphin holds the High Performance mode and the Sport fan mode
- **THEN** the session panel shows "Profile: Maximum, fan Sport" under "Dolphin"

#### Scenario: Panel during a recording
- **WHEN** the Overlay opens while a recording of 2 minutes runs
- **THEN** the record row offers to stop the recording, and the performance bar shows 02:00

## ADDED Requirements

### Requirement: Edit the profile from the Overlay
Confirm on the edit profile row SHALL show the profile editor of the app in front in place of the session panel. Back in the editor SHALL show the session panel again.

#### Scenario: Open the editor
- **WHEN** the edit profile row has the focus over Dolphin and the owner presses A
- **THEN** the profile editor of Dolphin shows in place of the session panel, and Dolphin stays in the front

#### Scenario: Leave the editor
- **WHEN** the profile editor shows in the Overlay and the owner presses B
- **THEN** the session panel shows again, and no profile changes
