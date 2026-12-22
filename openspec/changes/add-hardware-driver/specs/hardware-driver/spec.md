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
- **THEN** the driver stops its writes with the fan on, and the watchdog ends when the process of Handheld Settings runs

### Requirement: Fan modes
The driver SHALL apply `fan_mode` within 1 second of a change: Off stops the fan, Quiet, Sport and Custom give a fixed duty, and Smart follows the temperature. An unknown mode SHALL act as Smart. A duty SHALL stay between 0 and 50000.

#### Scenario: Smart
- **WHEN** the mode is Smart and the mean temperature of the CPU zones is 55 C
- **THEN** the fan has the duty 16000

#### Scenario: Temperature is not readable
- **WHEN** the mode is Smart and no zone of the source gives a temperature
- **THEN** the fan has the duty of Sport

#### Scenario: Hot with the fan off
- **WHEN** the mode is Off and the mean temperature reaches 90 C
- **THEN** the fan runs with at least the duty of Sport

#### Scenario: Screen off on battery
- **WHEN** the screen goes off and the device does not charge
- **THEN** the fan stops, and the stored mode applies again within 1 second after the screen is on

#### Scenario: Charge starts
- **WHEN** the device starts to charge
- **THEN** the fan follows the temperature until the charge ends or the owner chooses a mode, and the stored mode does not change

### Requirement: Fan watchdog
While the driver works, a process outside Atrio SHALL watch it. When Atrio did not confirm the fan for 15 seconds while the console is awake, charges or has an external display, the watchdog SHALL run the fan with at least the duty of Sport. It SHALL NOT lower the duty while the console is in use.

#### Scenario: Atrio dies in a game
- **WHEN** the process of Atrio ends and does not come back
- **THEN** the fan runs with the duty of Sport within 30 seconds

#### Scenario: Writes that fail
- **WHEN** Atrio runs, but its writes do not reach the fan
- **THEN** the watchdog acts as if Atrio had stopped

#### Scenario: Wake from sleep
- **WHEN** the console wakes after an hour and Atrio works
- **THEN** the watchdog does not act

#### Scenario: Atrio comes back
- **WHEN** Atrio starts again after that
- **THEN** the fan follows the stored mode

### Requirement: Charge
The driver SHALL apply the charge limit, the power limit and the charge separation at its start and at each change of a key. It SHALL let the device charge while the screen is off, and it SHALL reset the charge separation at a shutdown.

#### Scenario: Start of the console
- **WHEN** the console starts with the charge limit on
- **THEN** the limit applies after the start, although the hardware reset it

#### Scenario: Shutdown
- **WHEN** the charge separation is on and the console shuts down
- **THEN** the key is 0 at the next start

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
- **THEN** M1, M2 and Back give the keys that their settings name, and Home gives Home

### Requirement: Video output
While an external display is connected, the driver SHALL turn the internal screen off when `close_screen_when_output_video` asks for it, and SHALL turn it on again when the display goes.

#### Scenario: Screen recording
- **WHEN** the owner records the screen with no cable
- **THEN** the internal screen stays on

#### Scenario: Cable out
- **WHEN** the external display goes, or the driver starts with no external display
- **THEN** the internal screen is on

### Requirement: Swap file
With `virtual_memory_mode` 1, the driver SHALL activate a 4 GB swap file after the start of the console. It SHALL use the file that exists, and create it only when it is missing, has another size or is refused.

#### Scenario: The file exists
- **WHEN** the console starts and the file of 4 GB exists
- **THEN** the swap file is active and was not written again
