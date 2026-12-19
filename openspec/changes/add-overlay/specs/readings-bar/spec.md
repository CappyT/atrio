## Purpose

The readings bar shows live readings of the device over a running app: in the Overlay, and, when the owner wants it, over every app while the Overlay is closed.

## ADDED Requirements

### Requirement: Readings of the bar
The readings bar SHALL show, from the left: the frame rate, the CPU load, the memory in use, the temperature of the processor, the power that the battery gives or takes, and the clock. A reading that the Hub cannot read SHALL be hidden, and the other readings SHALL close the gap.

#### Scenario: All readings
- **WHEN** the readings bar shows and each value can be read
- **THEN** the bar shows six readings in that order

#### Scenario: Frame rate cannot be read
- **WHEN** the Hub cannot read the frame rate
- **THEN** the bar shows the other five readings and no empty place

### Requirement: Fresh values
Each reading of the bar except the clock SHALL be at most 2 seconds old. The clock SHALL show the minute of the system.

#### Scenario: Frame rate of a game
- **WHEN** a game draws 60 frames a second and the readings bar shows
- **THEN** the frame rate of the bar is between 55 and 62 within 2 seconds

### Requirement: Compact bar
The readings bar SHALL take less of the screen than the readings bar of the mock: it SHALL be at most 28 dp high.

#### Scenario: Height
- **WHEN** the readings bar shows its six readings
- **THEN** its height is at most 28 dp

### Requirement: Bar over apps
When the owner turns on the readings bar over apps, the bar SHALL show over each app other than the Hub while the Overlay is closed. It SHALL take no touch and no button press. It SHALL be hidden while the Hub is in front, while the lock screen shows and while the screen is off.

#### Scenario: Game with the bar on
- **WHEN** the bar over apps is on and the owner starts a game from the Hub
- **THEN** the bar shows at the top left over the game, and a tap on the bar reaches the game

#### Scenario: Back to the Hub
- **WHEN** the bar over apps shows over a game and the owner presses Home for a short time
- **THEN** the home screen is shown with no readings bar

#### Scenario: Bar off
- **WHEN** the bar over apps is off and a game is in front with the Overlay closed
- **THEN** no readings bar shows
