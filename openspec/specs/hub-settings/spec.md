# hub-settings Specification

## Purpose

The settings of Atrio let the owner change how the Hub looks and behaves. They are separate from the Device Functions.

## Requirements

### Requirement: Settings page
The Hub SHALL have a settings page with these sections: Backdrop, icons, sound and haptics, Overlay, Hidden Apps, and about. The page SHALL work with the gamepad and with touch.

#### Scenario: Open the settings
- **WHEN** the owner presses Start on the home screen
- **THEN** the settings page opens with its first section in focus

### Requirement: Backdrop choice
The settings SHALL let the owner choose the Backdrop: the system wallpaper or the built-in landscape. The choice SHALL apply at once.

#### Scenario: Switch to the system wallpaper
- **WHEN** the owner selects the system wallpaper
- **THEN** the system wallpaper is behind the Hub when the settings page closes

### Requirement: Hidden Apps list
The settings SHALL list the Hidden Apps and let the owner return each one to the Library.

#### Scenario: Unhide
- **WHEN** the owner unhides an app
- **THEN** the app is in the Library and no longer in the Hidden Apps list

### Requirement: App icon list
The icons section SHALL list every app with the source of its icon. It SHALL let the owner pick an image for an app and remove that image.

#### Scenario: Remove an owner image
- **WHEN** the owner removes the image of an app in the list
- **THEN** the app shows the icon of its next source

### Requirement: Feedback switches
The settings SHALL have one switch for the interface sounds and one switch for the haptics.

#### Scenario: Switch state survives
- **WHEN** the owner turns the sounds off and restarts the device
- **THEN** the sounds are still off

### Requirement: Languages
The Hub SHALL show its text in English or Italian, and SHALL follow the system language. For any other system language it SHALL use English.

#### Scenario: System in Italian
- **WHEN** the system language is Italian
- **THEN** every label of the Hub is in Italian

### Requirement: Settings stay on the device
The Hub SHALL keep its settings in its private storage on the device.

#### Scenario: App data is cleared
- **WHEN** the owner clears the data of Atrio
- **THEN** the Hub starts as on a first start, with no Pinned App and the default settings

### Requirement: About
The about section SHALL show the version of Atrio, whether the Root Helper is available, and whether Atrio is the home app. When it is not, the section SHALL offer to make it the home app.

#### Scenario: Root Helper state
- **WHEN** the Root Helper answers the probe
- **THEN** the about section says that the Root Helper is available

#### Scenario: Atrio is not the home app
- **WHEN** another app holds the home role and the owner uses the row of the about section
- **THEN** the Hub runs the home app setup again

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
