## Purpose

Atrio offers what Handheld Settings offers on a Retroid Pocket 6, so its removal costs nothing.

## ADDED Requirements

### Requirement: App Profiles
An App Profile SHALL hold none of these values and SHALL NOT change them.

#### Scenario: Leave a game
- **WHEN** the owner changes the dead zone in a game with a profile and goes home
- **THEN** the dead zone keeps the new value

### Requirement: Rows of the driver
A row that only the driver of Atrio can apply SHALL show only while Handheld Settings is not installed for the user. A disabled Handheld Settings SHALL count as installed.

#### Scenario: Handheld Settings is installed
- **WHEN** Handheld Settings is installed and the owner opens the Device Page
- **THEN** the rows for the fan curve, the buttons, the dead zones, the gyroscope, the mouse mode, the vibration strength, the charge power, the forced landscape, the swap file, the TV, Ultra Black, the smart fan while charging, the sticks off, the limit of cached apps and the music at startup do not show

### Requirement: Fan curve
The owner SHALL be able to set the fan share at 25, 45, 65, 85 and 105 C, from 20 to 100% in steps of 5, and at least 70% at 105 C. A point SHALL NOT be lower than the point before it. The owner SHALL be able to restore the default curve. The curve SHALL apply to the Smart mode at once, and SHALL NOT weaken the guard at 90 C, which SHALL follow the hotter of the CPU and the GPU.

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
While the mouse mode is on, a stick SHALL move a pointer, the other stick SHALL scroll, and buttons SHALL click, go back and open the recent apps. The mode SHALL apply in apps, and not in the Hub, in the Overlay or on the lock screen. The owner SHALL be able to turn it on and off from the Overlay. It SHALL end at a restart of the console, when Game Assistant goes on and when Handheld Settings comes back.

#### Scenario: Leave the mouse mode
- **WHEN** the mouse mode is on in an app and the owner holds Home
- **THEN** the Overlay works with the buttons, and its tile turns the mode off

#### Scenario: Game Assistant is on
- **WHEN** Game Assistant is on
- **THEN** the tile of the mouse mode is dimmed, and the mode is off

#### Scenario: Atrio stops
- **WHEN** the mouse mode is on and the Overlay service stops
- **THEN** the buttons work as a gamepad again

### Requirement: Gyroscope
The owner SHALL be able to use the motion of the console as the left or the right stick, while a chosen button is down, with a sensitivity and a dead zone. A turn SHALL always move the stick in the direction of the turn. It SHALL be off by default.

#### Scenario: Aim with the motion
- **WHEN** the gyroscope is on for the right stick with L2, and the owner holds L2 and turns the console
- **THEN** the game gets a motion of the right stick, which ends when L2 is up

### Requirement: Switches
The Device Page SHALL offer the vibration strength in four steps, the swap file, the reduced charge power, the network speed in the status bar, the forced landscape and the screen that stays on. The screen that stays on SHALL end when the screen goes off or the console restarts.

#### Scenario: Swap file off
- **WHEN** the owner turns the swap file off
- **THEN** the swap file is not active and its 4 GB are free again

#### Scenario: Removal that stops half way
- **WHEN** the console stops during the removal
- **THEN** the removal ends after the next start

#### Scenario: Not enough space
- **WHEN** the owner turns the swap file on with less than 6 GB free
- **THEN** a message says so, and the switch goes back to off

### Requirement: External display
The Device Page SHALL offer the resolution of the external display in eight modes, and switches for its sound, the internal screen, the standby and the landscape. The four switches SHALL be on until the owner turns them off, and the resolution SHALL be automatic. While a display is connected and its landscape switch is on, Atrio SHALL force the landscape.

#### Scenario: Cable in and out
- **WHEN** the owner connects a display with the landscape switch on and "Force landscape" off, and removes it later
- **THEN** the landscape is forced only while the display is connected, and "Force landscape" stays off

#### Scenario: Sound on the console
- **WHEN** the owner turns the sound on the TV off
- **THEN** the sound of a connected display stays on the console

### Requirement: Panel, sticks and background
The Device Page SHALL offer OLED Ultra Black, the hidden home bar, the smart fan while charging, the sticks off, the limit of cached apps from 0 to 4 or the default, and the music at startup. A row that does nothing on the console SHALL NOT show. A function that the owner never set SHALL change nothing.

#### Scenario: Sticks off
- **WHEN** the owner turns the sticks off and moves a stick in a game
- **THEN** the game gets no motion, and the buttons and the D-pad still work

#### Scenario: Sticks after a restart
- **WHEN** the sticks are off and the console restarts, or Atrio stops
- **THEN** the sticks work

#### Scenario: Default limit
- **WHEN** the owner sets the limit of cached apps back to the default
- **THEN** Android has its own limit again

#### Scenario: Charge without the smart fan
- **WHEN** the switch of the smart fan is off and a charge starts
- **THEN** the fan keeps the mode of the owner

### Requirement: Equalizer
The owner SHALL be able to turn an equalizer on, with six presets and one curve of their own, from -10 to 10 for each band that the console reports. It SHALL be off by default, and while it is off or the Overlay service is off, Atrio SHALL hold no audio effect. It SHALL NOT take the sound from the equalizer app of the owner.

#### Scenario: Game with the equalizer
- **WHEN** the equalizer is on and a game plays sound
- **THEN** the effect is on the output that the game uses

#### Scenario: Off
- **WHEN** the owner turns the equalizer off
- **THEN** the system lists no effect of Atrio
