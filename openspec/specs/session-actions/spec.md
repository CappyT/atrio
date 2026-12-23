# session-actions Specification

## Purpose

The session actions act on the app in front from the session panel of the Overlay: resume it, capture its screen, record it, or close it.

## Requirements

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

### Requirement: Resume
Confirm on the resume row SHALL close the Overlay and give the focus back to the app.

#### Scenario: Resume a game
- **WHEN** the resume row has the focus and the owner presses A
- **THEN** the Overlay closes, and the game gets the button presses again

### Requirement: Screenshot
Confirm on the screenshot row SHALL close the Overlay and save an image of the screen to the screenshots folder of the shared pictures of the device. The image SHALL show the app with no Overlay and no performance bar.

#### Scenario: Screenshot of a game
- **WHEN** the screenshot row has the focus and the owner presses A
- **THEN** the Overlay closes, a new image is in the screenshots folder within 3 seconds, and the image shows the game with no part of the Overlay or of the performance bar

### Requirement: Start a recording
Confirm on the record row SHALL close the Overlay and start a recording of the screen and of the sound of the apps. No system dialog SHALL show. A notification SHALL show while the recording runs.

#### Scenario: Start
- **WHEN** no recording runs, the record row has the focus and the owner presses A
- **THEN** the Overlay closes with no system dialog, the recording runs, and its notification shows

### Requirement: Stop a recording
Confirm on the record row during a recording, and the stop action of its notification, SHALL stop the recording and save it as a video file with sound in the folder Atrio of the shared movies of the device. A recording SHALL also stop when the screen turns off, and when the free storage falls under 500 MB.

#### Scenario: Stop from the Overlay
- **WHEN** a recording of 30 seconds runs and the owner presses A on the record row of the Overlay
- **THEN** the recording stops, and a video of about 30 seconds with the sound of the game is in the folder Atrio of the shared movies

#### Scenario: Screen off
- **WHEN** a recording runs and the screen turns off
- **THEN** the recording stops and its file is saved

### Requirement: No Overlay in a recording
A recording SHALL hold no frame and no sound of the time while the Overlay is open. The file SHALL have no gap at that place.

#### Scenario: Stop from the Overlay
- **WHEN** a recording runs and the owner opens the Overlay 20 seconds after the start and stops the recording from it
- **THEN** the file is about 20 seconds long, and no frame shows the Overlay

#### Scenario: Overlay during a recording
- **WHEN** a recording runs, the owner opens the Overlay for 10 seconds, resumes, and stops the recording 20 seconds later from the notification
- **THEN** no frame shows the Overlay, and the file is about 10 seconds shorter than the time between start and stop

### Requirement: Recording is visible
While a recording runs, the performance bar SHALL show a record mark with the time of the recording.

#### Scenario: Bar during a recording
- **WHEN** a recording runs and the performance bar over apps is on
- **THEN** the bar shows the record mark and the time of the recording

### Requirement: Close the app
The first confirm on the close row SHALL stop the app in front, with no question, and SHALL show the home screen. When the app still runs after the stop, the Hub SHALL show a message that names the app.

#### Scenario: Close a game
- **WHEN** the close row has the focus over a game and the owner presses A
- **THEN** the game process ends, and the home screen is shown

#### Scenario: App that the system protects
- **WHEN** the owner closes an app that the firmware does not let the Hub stop
- **THEN** the home screen shows a message that names the app

### Requirement: A failed action is visible
When a screenshot or a recording fails, the Hub SHALL show a message over the app that names the action.

#### Scenario: Recording cannot start
- **WHEN** the owner starts a recording and the system refuses the screen capture
- **THEN** a message over the app says that the recording did not start, and no notification shows

### Requirement: Edit the profile from the Overlay
Confirm on the edit profile row SHALL show the profile editor of the app in front in place of the session panel. Back in the editor SHALL show the session panel again.

#### Scenario: Open the editor
- **WHEN** the edit profile row has the focus over Dolphin and the owner presses A
- **THEN** the profile editor of Dolphin shows in place of the session panel, and Dolphin stays in the front

#### Scenario: Leave the editor
- **WHEN** the profile editor shows in the Overlay and the owner presses B
- **THEN** the session panel shows again, and no profile changes

### Requirement: Edit the scheme from the Overlay
Confirm on the touch scheme row SHALL show the editor of the Touch Scheme of the app in front, in place of both panels of the Overlay. Back on the first page of the editor SHALL show both panels again.

#### Scenario: Open the scheme editor
- **WHEN** the touch scheme row has the focus over a game and the owner presses A
- **THEN** the scheme editor shows, the Device Panel is hidden, and the game stays in the front

#### Scenario: Leave the scheme editor
- **WHEN** the first page of the scheme editor shows and the owner presses B
- **THEN** both panels show again, with the focus on the touch scheme row
