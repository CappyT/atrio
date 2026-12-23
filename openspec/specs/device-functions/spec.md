# device-functions Specification

## Purpose

A Device Function is a hardware behaviour that the owner sets. This capability defines which ones the Hub sets in this phase, how a change reaches the device, and how the Hub stays true to what the device holds.

## Requirements

### Requirement: Functions of this phase
The Hub SHALL set these Device Functions: the performance mode, the fan mode with the speed of its custom mode, the temperature source of the fan, the stick LEDs with their colour and brightness, the charge limit, the charge separation, the refresh rate, the controller style and the trigger mode.

#### Scenario: Fan mode
- **WHEN** the owner selects the Sport fan mode in the Hub
- **THEN** the device holds the Sport fan mode, and the vendor Quick Settings tile shows it

#### Scenario: Charge limit
- **WHEN** the owner turns the charge limit off in the Hub
- **THEN** the device holds no charge limit, and the vendor Handheld Settings screen shows it

### Requirement: Brightness and volume
The Hub SHALL set the brightness of the screen and the media volume. Each SHALL follow a change that the owner makes outside the Hub.

#### Scenario: Volume key
- **WHEN** the Device Panel is open and the owner presses the volume up key of the device
- **THEN** the volume slider of the panel shows the new volume

#### Scenario: Brightness
- **WHEN** the owner moves the brightness slider to its lowest place
- **THEN** the screen is at its lowest brightness, and the screen stays on

### Requirement: The value on the screen is the value of the device
After each change, the Hub SHALL read the value from the device and show that value. While a surface with Device Functions is in front, the Hub SHALL show within 3 seconds a value that another writer changed.

#### Scenario: Change from the Quick Settings
- **WHEN** the Device Panel is open and the fan mode changes in the vendor Quick Settings
- **THEN** the panel shows the new fan mode within 3 seconds

### Requirement: A failed change is visible
When a change does not reach the device, the Hub SHALL show the value that the device holds and a message that names the Device Function. It SHALL NOT show the value that the owner asked for.

#### Scenario: Root Helper is not available
- **WHEN** the owner changes the performance mode and the Root Helper does not answer
- **THEN** the row shows the mode that the device still holds, and a message says that the performance mode did not change

### Requirement: Performance mode with the fan that follows
The firmware can change the fan mode when the performance mode changes. After a change of the performance mode, the Hub SHALL show the fan mode that the device holds. The Hub SHALL apply the performance mode also when its vendor tile is not in the Quick Settings panel.

#### Scenario: Fan follows
- **WHEN** the fan mode is Quiet and the owner selects the High Performance mode
- **THEN** the fan row shows the fan mode that the firmware set

### Requirement: Only the owner changes a function
The Hub SHALL change a Device Function, the brightness or the volume only on an action of the owner, or for an App Profile that the owner made. A profile SHALL never change the brightness or the volume.

#### Scenario: Hub starts
- **WHEN** the Hub starts
- **THEN** each Device Function has the value that it had before the start

### Requirement: Live readings
The surfaces with Device Functions SHALL show the temperature of the processor, the speed of the fan and the power that the battery gives or takes. A reading that the Hub cannot read SHALL be hidden. The readings SHALL stop when no such surface, no Overlay and no performance bar over apps is shown.

#### Scenario: Readings are available
- **WHEN** the Device Panel is open
- **THEN** the three readings show values that are at most 5 seconds old

#### Scenario: Another app is in front
- **WHEN** another app covers the Hub, the Overlay is closed and the performance bar over apps is off
- **THEN** the Hub reads no value

#### Scenario: Performance bar over apps
- **WHEN** another app covers the Hub and the performance bar over apps shows
- **THEN** the Hub reads the values of the bar, and no value that only the Device Panel shows
