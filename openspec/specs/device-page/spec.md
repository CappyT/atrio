# device-page Specification

## Purpose

The Device Page holds every Device Function of this phase, by section, with more room than the Device Panel. It also holds the Command Tiles.

## Requirements

### Requirement: Page with sections
The Device Page SHALL be a page with a side menu and these sections: performance, fan, lights, battery, controller, screen, commands, app profiles. It SHALL work with the gamepad and with touch, as the settings page of Atrio does.

#### Scenario: Open the page
- **WHEN** the owner opens the Device Page from the Device Panel
- **THEN** the page opens with its first section in focus

#### Scenario: Back from the page
- **WHEN** the menu of the Device Page is in focus and the owner presses back
- **THEN** the page closes, and the page under it is shown

### Requirement: Performance section
The performance section SHALL let the owner select the performance mode: Standard, Performance or High Performance.

#### Scenario: Select a mode
- **WHEN** the owner selects High Performance
- **THEN** the device holds the High Performance mode

### Requirement: Fan section
The fan section SHALL show the speed of the fan and the temperature. It SHALL let the owner select the fan mode, set the speed of the custom mode, and select the temperature source of the fan. It SHALL offer a row that opens the vendor screen for the curve of the Smart mode.

#### Scenario: Custom speed
- **WHEN** the fan mode is Custom and the owner moves the speed slider
- **THEN** the fan runs at the new speed

#### Scenario: Speed with another mode
- **WHEN** the fan mode is not Custom
- **THEN** the speed slider shows its value and takes no change

### Requirement: Lights section
The lights section SHALL let the owner turn the stick LEDs on and off, select their colour from a set of colours, and set their brightness. It SHALL also let the owner set a colour of their own, with a hue and a saturation. Both sticks SHALL get the same values.

#### Scenario: Select a colour
- **WHEN** the stick LEDs are on and the owner selects another colour
- **THEN** both sticks show the new colour

#### Scenario: Colour of the owner
- **WHEN** the stick LEDs are on and the owner changes the hue
- **THEN** both sticks show a colour with the new hue, and the device holds that colour

#### Scenario: Saturation to zero and back
- **WHEN** the device holds a colour with a hue of 240 degrees, and the owner moves the saturation to 0 and then up again
- **THEN** the device holds a colour with a hue of 240 degrees

#### Scenario: Colour that is not in the set
- **WHEN** the device holds a colour that is not in the set of colours
- **THEN** the hue and the saturation of the lights section show that colour, and no colour of the set is selected

### Requirement: Battery section
The battery section SHALL show the level of the battery and the power that it gives or takes. It SHALL let the owner turn on and off the charge limit and the charge separation, and SHALL say in one line what each does.

#### Scenario: Charge separation
- **WHEN** the device is on the charger and the owner turns the charge separation on
- **THEN** the battery takes no charge, and the device runs from the charger

### Requirement: Controller section
The controller section SHALL let the owner select the controller style and the trigger mode. It SHALL offer rows that open the vendor screens for the key mapping, the controller test and the other controller settings.

#### Scenario: Controller style
- **WHEN** the owner selects another controller style
- **THEN** the device holds that style, and the Hub follows the key codes of that style: the button that sends the code of A confirms

### Requirement: Screen section
The screen section SHALL let the owner select the refresh rate, 60 or 120 Hz, and set the brightness.

#### Scenario: Refresh rate
- **WHEN** the owner selects 60 Hz
- **THEN** the screen runs at 60 Hz

### Requirement: Commands section
The commands section SHALL list the Command Tiles of the owner, and SHALL let the owner add, edit and remove one.

#### Scenario: No Command Tile
- **WHEN** the owner has no Command Tile
- **THEN** the section says how to add one

### Requirement: App profiles section
The app profiles section SHALL list each App Profile with the name of its app and its values, in the order of the names. Confirm on a profile SHALL open its editor. A profile of an app that is not installed SHALL stay in the list with its package name.

#### Scenario: List
- **WHEN** Dolphin and RetroArch have a profile and the owner opens the app profiles section
- **THEN** the section shows Dolphin and RetroArch with their values

#### Scenario: No profile
- **WHEN** no app has a profile
- **THEN** the section says how to make one: from the options of an app, or from the Overlay
