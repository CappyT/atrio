# gamepad-navigation Specification

## Purpose

The owner drives the Hub with the built-in gamepad. This capability defines the focus, the buttons, the legend, and the sound and haptic feedback that go with them.

## Requirements

### Requirement: One element in focus
On every screen of the Hub that has an element to act on, exactly one element SHALL have the focus. The focus SHALL be visible: an accent ring on a plate and on a row, and a light highlight on a menu entry and on a panel row.

#### Scenario: Screen opens
- **WHEN** a screen of the Hub opens
- **THEN** one element has the focus ring before the owner presses a button

### Requirement: Move the focus
The D-pad and the left stick SHALL move the focus to the next element in the pressed direction. A held direction SHALL repeat. At the end of a row the focus SHALL stay on the last element.

#### Scenario: Press right
- **WHEN** the first Pinned App is in focus and the owner presses right
- **THEN** the second plate has the focus

#### Scenario: End of the row
- **WHEN** the last plate is in focus and the owner presses right
- **THEN** the focus does not move

### Requirement: Button map
The pages of the Hub SHALL use these buttons: A confirms, B goes back, X opens the options or the first action of the screen, Y opens the Device Panel from the home screen and from the Library, R1 opens the Library from the home screen, L1 returns to the home screen, Start opens the settings of Atrio. The Overlay SHALL use its own map, which the overlay capability defines.

#### Scenario: Back on the home screen
- **WHEN** the home screen is shown and the owner presses B
- **THEN** nothing changes and the Hub stays in front

#### Scenario: Back from the Library
- **WHEN** the Library is open and the owner presses B
- **THEN** the home screen is shown, and the focus is where it was before the Library opened

#### Scenario: Device button on the Library
- **WHEN** the Library is open and the owner presses Y
- **THEN** the Device Panel opens, and no app changes its level

#### Scenario: L1 in the Overlay
- **WHEN** the Overlay is open over a game with the Device Panel in focus and the owner presses L1
- **THEN** the session panel has the focus, and the home screen is not shown

### Requirement: Button legend
Each screen SHALL show a legend that names the action of each button that works on that screen. The legend SHALL change with the screen. Each entry SHALL show the letter of the key code that its action uses. The Hub SHALL follow the key codes in each controller style: it SHALL NOT map the buttons back to their printed letters. The entry of a shoulder button SHALL have the shape of a shoulder button.

#### Scenario: Legend on the Library
- **WHEN** the Library is open
- **THEN** the legend shows the buttons for open, options, Device and back to home

#### Scenario: Controller style changes
- **WHEN** the owner changes the controller style of the device so that two buttons swap their codes
- **THEN** the button that sends the code of A confirms, the button that sends the code of B goes back, and the legend shows the same letters as before

### Requirement: Touch
Every action that a button does SHALL also be possible with a touch. A tap on an element SHALL activate it. The settings shortcut is the exception on the Library page: with touch, the settings open from the home screen.

#### Scenario: Tap a plate
- **WHEN** the owner taps a Pinned App that is not in focus
- **THEN** the app starts

#### Scenario: Tap a legend entry
- **WHEN** the owner taps the Library entry of the legend on the home screen
- **THEN** the Library opens

#### Scenario: Long press a plate
- **WHEN** the owner presses a Pinned App for a long time
- **THEN** the options of that app open

### Requirement: Sound feedback
The Hub SHALL play a short sound when the focus moves, on confirm, on back and when a page opens. The sounds SHALL be original and SHALL follow the media volume. One setting SHALL turn them off.

#### Scenario: Sounds off
- **WHEN** the owner turns the interface sounds off and moves the focus
- **THEN** no sound plays

### Requirement: Haptic feedback
The Hub SHALL give a short vibration when the focus moves and on confirm. One setting SHALL turn it off.

#### Scenario: Haptics off
- **WHEN** the owner turns the haptics off and moves the focus
- **THEN** the device does not vibrate

### Requirement: Each press acts
Each press of a direction and each push of the stick SHALL move the focus by one element and give its feedback, whatever the time since the press before. A move SHALL NOT wait for the end of an animation or of a sound.

#### Scenario: Fast presses
- **WHEN** the owner presses right five times in 250 ms on a row with six elements, with the first element in focus
- **THEN** the sixth element is in focus, and the Hub gave five move sounds

#### Scenario: Fast stick pushes
- **WHEN** the owner pushes the stick to the right and lets it go three times in 300 ms
- **THEN** the focus is three elements to the right

### Requirement: Click of a stick
A click of the left stick or of the right stick SHALL do nothing in the Hub.

#### Scenario: Click with an app in focus
- **WHEN** an app is in focus on the home screen and the owner clicks the left stick
- **THEN** no app starts, and the same app is in focus
