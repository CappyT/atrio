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
Each screen SHALL show a legend that names the action of each button that works on that screen. The legend SHALL change with the screen. Each entry SHALL show the letter that is printed on the physical button.

#### Scenario: Legend on the Library
- **WHEN** the Library is open
- **THEN** the legend shows the buttons for open, options, Device and back to home

#### Scenario: Controller style changes
- **WHEN** the owner changes the controller style of the device so that two buttons swap their codes
- **THEN** the same physical buttons still confirm and go back, and the legend shows their printed letters
