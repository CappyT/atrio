## MODIFIED Requirements

### Requirement: Settings page
The Hub SHALL have a settings page with these sections: Backdrop, icons, sound and haptics, Overlay, Hidden Apps, and about. The page SHALL work with the gamepad and with touch.

#### Scenario: Open the settings
- **WHEN** the owner presses Start on the home screen
- **THEN** the settings page opens with its first section in focus

## ADDED Requirements

### Requirement: Overlay section
The Overlay section SHALL have a switch for the performance bar over apps and a switch for the Home protection, and SHALL show whether the Overlay service is on. When the service is off, the section SHALL offer one action that turns it on through the Root Helper, and that opens the accessibility settings of the system when the Root Helper fails.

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
