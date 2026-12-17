# Spec Delta

## Purpose

The Device button is the same on every page, so the Library page no longer uses it to hide an app. Pin and hide move to an options panel, as on the home screen.

## MODIFIED Requirements

### Requirement: Pin and hide
The Library page SHALL let the owner pin the app in focus and hide the app in focus from an options panel. The options button SHALL open the panel for the app in focus, with these rows: pin to the home screen, hide, app info. Back SHALL close the panel with no change.

#### Scenario: Pin
- **WHEN** the owner opens the options of a Library app and selects the pin row
- **THEN** the app leaves the grid and is the last Pinned App on the home screen

#### Scenario: Hide
- **WHEN** the owner opens the options of a Library app and selects the hide row
- **THEN** the app leaves the grid and the count of hidden apps grows by one

#### Scenario: Close the options
- **WHEN** the options panel is open and the owner presses back
- **THEN** the panel closes, the same app is in focus, and no app changes its level
