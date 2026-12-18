# Spec Delta

## Purpose

The Device button opens the Device Panel from the home screen and from the Library. The button map and the legend of the Library follow.

## MODIFIED Requirements

### Requirement: Button map
The Hub SHALL use these buttons: A confirms, B goes back, X opens the options or the first action of the screen, Y opens the Device Panel from the home screen and from the Library, R1 opens the Library from the home screen, L1 returns to the home screen, Start opens the settings of Atrio.

#### Scenario: Back on the home screen
- **WHEN** the home screen is shown and the owner presses B
- **THEN** nothing changes and the Hub stays in front

#### Scenario: Back from the Library
- **WHEN** the Library is open and the owner presses B
- **THEN** the home screen is shown, and the focus is where it was before the Library opened

#### Scenario: Device button on the Library
- **WHEN** the Library is open and the owner presses Y
- **THEN** the Device Panel opens, and no app changes its level

### Requirement: Button legend
Each screen SHALL show a legend that names the action of each button that works on that screen. The legend SHALL change with the screen. Each entry SHALL show the letter of the key code that its action uses. The Hub SHALL follow the key codes in each controller style: it SHALL NOT map the buttons back to their printed letters. The entry of a shoulder button SHALL have the shape of a shoulder button.

#### Scenario: Legend on the Library
- **WHEN** the Library is open
- **THEN** the legend shows the buttons for open, options, Device and back to home

#### Scenario: Controller style changes
- **WHEN** the owner changes the controller style of the device so that two buttons swap their codes
- **THEN** the button that sends the code of A confirms, the button that sends the code of B goes back, and the legend shows the same letters as before

## ADDED Requirements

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
