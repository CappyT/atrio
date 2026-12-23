## MODIFIED Requirements

### Requirement: Fan section
The fan section SHALL show the speed of the fan and the temperature. It SHALL let the owner select the fan mode, set the speed of the custom mode, and select the temperature source of the fan. While Handheld Settings is installed, it SHALL offer a row that opens the vendor screen for the curve of the Smart mode.

#### Scenario: Custom speed
- **WHEN** the fan mode is Custom and the owner moves the speed slider
- **THEN** the fan runs at the new speed

#### Scenario: Speed with another mode
- **WHEN** the fan mode is not Custom
- **THEN** the speed slider shows its value and takes no change

### Requirement: Controller section
The controller section SHALL let the owner select the controller style and the trigger mode. It SHALL offer rows that open the vendor screens for the key mapping, the controller test and the other controller settings. A row SHALL show only while the vendor app of its screen is installed and on.

#### Scenario: Controller style
- **WHEN** the owner selects another controller style
- **THEN** the device holds that style, and the Hub follows the key codes of that style: the button that sends the code of A confirms

#### Scenario: Handheld Settings is not installed
- **WHEN** Handheld Settings is not installed and the owner opens the controller section
- **THEN** the rows for the key mapping and the other controller settings do not show
