## MODIFIED Requirements

### Requirement: Pin and hide
The Library page SHALL let the owner pin the app in focus, hide the app in focus, and edit its App Profile from an options panel. The options button SHALL open the panel for the app in focus, with these rows: pin to the home screen, hide, app profile, app info. Back SHALL close the panel with no change.

#### Scenario: Pin
- **WHEN** the owner opens the options of a Library app and selects the pin row
- **THEN** the app leaves the grid and is the last Pinned App on the home screen

#### Scenario: Hide
- **WHEN** the owner opens the options of a Library app and selects the hide row
- **THEN** the app leaves the grid and the count of hidden apps grows by one

#### Scenario: App profile
- **WHEN** the owner opens the options of a Library app and selects the app profile row
- **THEN** the profile editor of that app opens

#### Scenario: Close the options
- **WHEN** the options panel is open and the owner presses back
- **THEN** the panel closes, the same app is in focus, and no app changes its level
