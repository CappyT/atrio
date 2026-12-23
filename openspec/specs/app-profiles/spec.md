# app-profiles Specification

## Purpose

An App Profile holds Device Function values for one app. Atrio applies them while the app is in the front, and gives the values of before back when it leaves.

## Requirements

### Requirement: Content of a profile
An App Profile SHALL belong to one Android package. It SHALL hold a value or "do not change" for each of these Device Functions: the performance mode, the fan mode, the speed of the custom fan mode, the refresh rate, the controller style and the trigger mode. A profile SHALL have at least one value. The speed of the custom fan mode SHALL be a value only when the fan mode of the profile is the custom mode.

#### Scenario: Profile with two values
- **WHEN** the owner saves a profile for Dolphin with the High Performance mode, the Sport fan mode, and "do not change" for the other values
- **THEN** the profile of Dolphin holds those two values, and the editor shows "do not change" for each other row that shows

#### Scenario: No value
- **WHEN** each value in the editor is "do not change"
- **THEN** the save action is not available

### Requirement: Apply when the app comes to the front
When an app with a profile comes to the front, Atrio SHALL write each value of the profile that differs from the value that the device holds. It SHALL write the performance mode before the fan mode. Atrio SHALL NOT write a value that it cannot read on the device, so it can always give the value back.

#### Scenario: Start a game with a profile
- **WHEN** the profile of Dolphin holds the High Performance mode and the Sport fan mode, the device holds Standard and Smart, and the owner starts Dolphin
- **THEN** the device holds High Performance and Sport within 2 seconds after Dolphin is in the front

#### Scenario: App with no profile
- **WHEN** the owner starts an app with no profile
- **THEN** Atrio writes no Device Function

### Requirement: Give the values back
When the app with the active profile leaves the front for the Hub or for an app with no profile, Atrio SHALL give back the values that the device held before the first app with a profile came to the front.

#### Scenario: Back to the Hub
- **WHEN** the device held Standard and Smart, Dolphin with its profile is in the front, and the owner goes home
- **THEN** the device holds Standard and Smart within 2 seconds

#### Scenario: From one profile to another
- **WHEN** the device held Standard and Smart, Dolphin with High Performance and Sport is in the front, and the owner switches to an app whose profile holds only the Performance mode
- **THEN** the device holds Performance and Smart

#### Scenario: Back from the second app
- **WHEN** the owner leaves that second app for the Hub
- **THEN** the device holds Standard and Smart

### Requirement: A change during a profile is temporary
A change of a value that a profile can hold, made while a profile is active, SHALL last until the app leaves the front. Atrio SHALL then give back the values of before, as for the values of the profile. Only the editor SHALL change a profile. A change of another Device Function, such as the brightness, SHALL stay.

#### Scenario: Change the fan in the Overlay
- **WHEN** Dolphin with its profile is in the front, the owner sets the Quiet fan mode in the Overlay, and then goes home
- **THEN** the device holds the fan mode of before Dolphin, and the profile of Dolphin still holds Sport

#### Scenario: Save during a temporary change
- **WHEN** Dolphin with a profile of only the High Performance mode is in the front, the owner sets the Quiet fan mode in the Overlay, and saves the profile with the Digital trigger mode added
- **THEN** the device holds the Quiet fan mode until Dolphin leaves the front

#### Scenario: Change the brightness in a game
- **WHEN** Dolphin with its profile is in the front, the owner sets the brightness to 80% in the Overlay, and then goes home
- **THEN** the brightness stays at 80%

### Requirement: The profile stays through a visit to the Device Page
When the owner opens the Device Page from the Overlay, the profile SHALL stay active until the app comes back to the front or the owner goes home. The profile SHALL end before that when the owner opens a vendor screen from the Device Page, when the page closes with no return to the app, and when the app does not come back within 3 seconds after Back. It SHALL then apply again when the app is in the front.

#### Scenario: Device Page from the Overlay
- **WHEN** Dolphin with its profile is in the front, and the owner opens the Device Page from the Overlay and goes back to Dolphin
- **THEN** the device holds the values of the profile the whole time

#### Scenario: Vendor screen from the Device Page
- **WHEN** the owner opens the controller test from that Device Page
- **THEN** the device holds the values of before Dolphin, and the values of the profile again when Dolphin is in the front

### Requirement: The values of before survive a restart
Atrio SHALL keep the values of before on the device. When the Overlay service starts again while no app with a profile is in the front, Atrio SHALL give them back.

#### Scenario: Atrio restarts after a game
- **WHEN** the process of Atrio ends while Dolphin with its profile is in the front, and the owner goes home after it starts again
- **THEN** the device holds the values of before Dolphin

### Requirement: The profile stays through a screen off
When the screen turns off and on again while an app with a profile is in the front, the device SHALL hold the values of the profile after the unlock.

#### Scenario: Screen off in a game
- **WHEN** Dolphin with its profile is in the front, and the owner turns the screen off and on and unlocks
- **THEN** the device holds the values of the profile of Dolphin within 5 seconds after the unlock

### Requirement: Profile editor
The editor SHALL show the name of the app and one row for each value of the profile, each with its choices and "do not change". For an app with a profile, the rows SHALL start at the values of the profile. For an app with no profile, the rows SHALL start at the values that the device holds. Confirm on the save row SHALL save the profile and apply it when the app is in the front. Back SHALL leave the editor with no change. The editor SHALL offer to remove an existing profile.

#### Scenario: New profile from the Overlay
- **WHEN** Dolphin has no profile, the device holds High Performance, and the owner opens the editor from the Overlay
- **THEN** the performance row shows High Performance

#### Scenario: Remove a profile
- **WHEN** the owner removes the profile of Dolphin in the editor while Dolphin is in the front
- **THEN** the profile is gone, and the device holds the values of before Dolphin

### Requirement: Speed of the custom fan mode in the editor
The row of the speed of the custom fan mode SHALL show only while the fan mode row is the custom mode, and SHALL then hold a speed. With no speed in the profile, it SHALL start at the speed of the device in the custom mode, and at 50% in another mode.

#### Scenario: Custom fan mode
- **WHEN** the owner sets the fan mode row of the editor to the custom mode
- **THEN** the speed row shows with a speed, and it has no "do not change"

### Requirement: No profile without the Overlay service
Atrio SHALL apply profiles only while the Overlay service is on. The editor SHALL say so when the service is off. When the service goes off while a profile is active, Atrio SHALL give the values of before back.

#### Scenario: Service off
- **WHEN** the Overlay service is off and the owner opens the editor from the Library
- **THEN** the editor shows that profiles need the Overlay service

#### Scenario: Service turned off in a game
- **WHEN** Dolphin with its profile is in the front and the owner turns the Overlay service off
- **THEN** the device holds the values of before Dolphin within 2 seconds
