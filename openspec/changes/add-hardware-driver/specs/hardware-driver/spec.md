## Purpose

Atrio applies the Device Functions to the hardware in place of Handheld Settings.

## ADDED Requirements

### Requirement: One driver of the hardware
Atrio SHALL apply the settings keys to the hardware only while Handheld Settings is not installed for the user and the Overlay service runs. A disabled Handheld Settings SHALL count as installed, because its process runs.

#### Scenario: Handheld Settings is installed
- **WHEN** Handheld Settings is installed, enabled or disabled
- **THEN** Atrio writes no fan, charge, LED, haptic, video or swap value, and starts no watchdog

#### Scenario: Handheld Settings comes back
- **WHEN** Handheld Settings is installed again while the driver of Atrio works
- **THEN** the driver stops its writes and its watchdog

### Requirement: Fan modes
The driver SHALL apply `fan_mode` within 1 second of a change: Off stops the fan, Quiet, Sport and Custom give a fixed duty, and Smart follows the temperature. An unknown mode SHALL act as Smart. A duty SHALL stay between 0 and 50000.

#### Scenario: Smart
- **WHEN** the mode is Smart and the mean temperature of the CPU zones is 55 C
- **THEN** the fan has the duty 16000

#### Scenario: Temperature is not readable
- **WHEN** the mode is Smart and no zone of the source gives a temperature
- **THEN** the fan has the duty of Sport

#### Scenario: Screen off on battery
- **WHEN** the screen goes off and the device does not charge
- **THEN** the fan stops, and the stored mode applies again within 1 second after the screen is on

#### Scenario: Charge starts
- **WHEN** the device starts to charge
- **THEN** the mode becomes Smart, and the mode of before returns when the charge ends, unless the owner chose another one

### Requirement: Fan watchdog
While the driver works, a process outside Atrio SHALL watch it. When Atrio gives no sign of life for 20 seconds while the fan must run or the screen is on, the watchdog SHALL start the fan with the duty of Sport.

#### Scenario: Atrio dies in a game
- **WHEN** the process of Atrio ends and does not come back
- **THEN** the fan runs with the duty of Sport within 30 seconds

#### Scenario: Atrio comes back
- **WHEN** Atrio starts again after that
- **THEN** the fan follows the stored mode

### Requirement: Charge
The driver SHALL apply the charge limit, the power limit and the charge separation at its start and at each change of a key. It SHALL let the device charge while the screen is off, and it SHALL reset the charge separation at a shutdown.

#### Scenario: Start of the console
- **WHEN** the console starts with the charge limit on
- **THEN** the limit applies after the start, although the hardware reset it

#### Scenario: Charge separation and the screen
- **WHEN** the charge separation is on and the screen goes off and on
- **THEN** the device charges while the screen is off, and does not charge after it is on

### Requirement: Stick LEDs and haptic strength
The driver SHALL apply the LED switch, colour and brightness and the haptic strength at its start and at each change. The LEDs SHALL be off while the screen is off. A value that does not parse SHALL change nothing.

#### Scenario: LEDs and the screen
- **WHEN** the LEDs are on and the screen goes off and on
- **THEN** the LEDs go off, and come back within 1 second with the stored colour

### Requirement: Input settings
The driver SHALL give the Controller Driver the button map with M1, M2 and Back, the gamepad name, the trigger mode and the dead zones at each connect, and again at a change of a key that they use.

#### Scenario: Buttons after a start
- **WHEN** the console starts without Handheld Settings
- **THEN** M1, M2, Back and Home give the keys that their settings name

### Requirement: Video output
While an external display is connected, the driver SHALL turn the internal screen off when `close_screen_when_output_video` asks for it, and SHALL turn it on again when the display goes.

#### Scenario: Cable out
- **WHEN** the external display goes, or the driver starts with no external display
- **THEN** the internal screen is on

### Requirement: Swap file
With `virtual_memory_mode` 1, the driver SHALL activate a 4 GB swap file after the start of the console. It SHALL use the file that exists, and create it only when it is missing, has another size or is refused.

#### Scenario: The file exists
- **WHEN** the console starts and the file of 4 GB exists
- **THEN** the swap file is active and was not written again
