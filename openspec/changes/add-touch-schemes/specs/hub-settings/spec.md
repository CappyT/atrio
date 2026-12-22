## MODIFIED Requirements

### Requirement: Overlay section
The Overlay section SHALL have a switch for the performance bar over apps and a switch for the Home protection, and SHALL show whether the Overlay service is on. When the service is off, the section SHALL offer one action that turns it on through the Root Helper, and that opens the accessibility settings of the system when the Root Helper fails. While Game Assistant is installed, the section SHALL show whether it is on, and SHALL offer one action that turns it off or on through the Root Helper.

#### Scenario: Turn the bar on
- **WHEN** the owner turns on the switch of the performance bar over apps and starts a game
- **THEN** the performance bar shows over the game

#### Scenario: Switch state survives
- **WHEN** the owner turns on the performance bar over apps and restarts the device
- **THEN** the switch is still on

#### Scenario: Turn the Home protection off
- **WHEN** the owner turns off the switch of the Home protection and presses Home for a short time over a game
- **THEN** the home screen is shown at the first press

#### Scenario: Service off
- **WHEN** the Overlay service is off and the owner uses the action of the section
- **THEN** the service is on, and the section shows it as on

#### Scenario: Turn Game Assistant off
- **WHEN** Game Assistant is on and the owner uses the row "Game Assistant"
- **THEN** Game Assistant is disabled, it sends no scheme from then on, the row shows it as off, and a message says that it leaves the screen at the next restart

#### Scenario: Turn Game Assistant on again
- **WHEN** Game Assistant is off and the owner uses the row
- **THEN** Game Assistant is enabled, and Atrio sends no scheme from then on

#### Scenario: The Root Helper fails
- **WHEN** the owner uses the row and the Root Helper gives an error
- **THEN** Atrio shows a message, and the row shows the state that the system reports
