## Purpose

Atrio offers what Handheld Settings offers on a Retroid Pocket 6, so its removal costs nothing.

## ADDED Requirements

### Requirement: Rows of the driver
A row that only the driver of Atrio can apply SHALL show only while Handheld Settings is not installed for the user.

#### Scenario: Handheld Settings is installed
- **WHEN** Handheld Settings is installed and the owner opens the Device Page
- **THEN** the rows for the fan curve, the buttons, the dead zones, the gyroscope and the mouse mode of Atrio do not show

### Requirement: Fan curve
The owner SHALL be able to set the fan share at 25, 45, 65, 85 and 105 C, from 20 to 100% in steps of 5. A point SHALL NOT be lower than the point before it. The owner SHALL be able to restore the default curve. The curve SHALL apply to the Smart mode at once, and SHALL NOT weaken the guard at 90 C.

#### Scenario: Raise a point
- **WHEN** the owner raises the point at 65 C from 45 to 75%
- **THEN** the point at 85 C goes to 75% too, and the Smart mode follows the new curve

#### Scenario: Stored text that is not valid
- **WHEN** the stored curve has a wrong count, a value out of range or a falling step
- **THEN** the default curve applies

### Requirement: Button mapping
The owner SHALL be able to give M1, M2 and Back one of the functions of the vendor list. Back SHALL keep a way back: the page SHALL ask before it takes the Back function away from the Back button.

#### Scenario: M1 as A
- **WHEN** the owner sets M1 to A and presses M1 in a game
- **THEN** the game gets the A key

### Requirement: Dead zones
The owner SHALL be able to set the dead zone of each stick from 0 to 50% and of each trigger from 5 to 50%, in steps of 5.

#### Scenario: Stick dead zone
- **WHEN** the owner sets the left stick to 30% and moves it by 20%
- **THEN** the game gets no motion of that stick

### Requirement: Calibration
While the factory test of the console offers its calibration screen, the Device Page SHALL offer a row that opens it.

#### Scenario: Open the calibration
- **WHEN** the owner uses the row
- **THEN** the calibration screen opens, and Back returns to Atrio

### Requirement: Mouse mode
While the mouse mode is on, a stick SHALL move a pointer, the other stick SHALL scroll, and buttons SHALL click, go back and open the recent apps. The mode SHALL apply in apps, and not in the Hub, in the Overlay or on the lock screen. The owner SHALL be able to turn it on and off from the Overlay.

#### Scenario: Leave the mouse mode
- **WHEN** the mouse mode is on in an app and the owner holds Home
- **THEN** the Overlay works with the buttons, and its tile turns the mode off

#### Scenario: Game Assistant is on
- **WHEN** Game Assistant is on
- **THEN** the tile of the mouse mode is dimmed

#### Scenario: Atrio stops
- **WHEN** the mouse mode is on and the Overlay service stops
- **THEN** the buttons work as a gamepad again

### Requirement: Gyroscope
The owner SHALL be able to use the motion of the console as the left or the right stick, while a chosen button is down, with a sensitivity and a dead zone. It SHALL be off by default.

#### Scenario: Aim with the motion
- **WHEN** the gyroscope is on for the right stick with L2, and the owner holds L2 and turns the console
- **THEN** the game gets a motion of the right stick, which ends when L2 is up

### Requirement: Switches
The Device Page SHALL offer the vibration strength in four steps, the swap file, the reduced charge power, the network speed in the status bar, the forced landscape and the screen that stays on. The screen that stays on SHALL end when the screen goes off or the console restarts.

#### Scenario: Swap file off
- **WHEN** the owner turns the swap file off
- **THEN** the swap file is not active and its 4 GB are free again

#### Scenario: Not enough space
- **WHEN** the owner turns the swap file on with less than 6 GB free
- **THEN** a message says so, and the switch goes back to off

### Requirement: Equalizer
The owner SHALL be able to turn an equalizer on, with six presets and one curve of their own, from -10 to 10 for each band that the console reports. It SHALL be off by default, and while it is off Atrio SHALL hold no audio effect.

#### Scenario: Game with the equalizer
- **WHEN** the equalizer is on and a game plays sound
- **THEN** the effect is on the output that the game uses

#### Scenario: Off
- **WHEN** the owner turns the equalizer off
- **THEN** the system lists no effect of Atrio
