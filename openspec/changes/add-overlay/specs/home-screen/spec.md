## MODIFIED Requirements

### Requirement: Default home
Atrio SHALL be an Android home app. When Atrio is the default home, a short press of the Home button SHALL show the home screen. Over a running app, a short press SHALL follow the Home protection of Atrio, and a long press SHALL open the Overlay.

#### Scenario: Home button from another app
- **WHEN** an app is in the foreground, the Home protection is off and the owner presses the Home button for a short time
- **THEN** the home screen of Atrio is shown

#### Scenario: Protection on
- **WHEN** an app is in the foreground, the Home protection is on and the owner presses the Home button for a short time
- **THEN** a message asks for a second press, and the app stays in front

#### Scenario: Second press
- **WHEN** the message for a second press shows and the owner presses the Home button again within 2 seconds
- **THEN** the home screen of Atrio is shown

#### Scenario: Long press from another app
- **WHEN** an app is in the foreground and the owner holds the Home button for the long press time
- **THEN** the Overlay opens over the app, also when the Home protection is on

#### Scenario: Home button after a start from the Library
- **WHEN** the owner starts an app from the Library and then presses the Home button
- **THEN** the home screen is shown, not the Library

#### Scenario: Home button on a page of the Hub
- **WHEN** the Library or the settings page is open and the owner presses the Home button
- **THEN** the page closes and the home screen is shown with the first Pinned App in focus

## ADDED Requirements

### Requirement: Home protection
Atrio SHALL take over the vendor setting that asks for a second press of Home while the Overlay service is on. When the service comes on, and each time the vendor setting turns 1 while the service is on, Atrio SHALL copy the value 1 into the Home protection and SHALL set the vendor setting to 0. When the service goes off, Atrio SHALL write the Home protection back to the vendor setting.

#### Scenario: First start with the vendor setting on
- **WHEN** the vendor setting is 1 and the Overlay service comes on for the first time after the install of this version
- **THEN** the Home protection is on, and the vendor setting is 0 within 2 seconds

#### Scenario: Owner turns the vendor setting on again
- **WHEN** the Overlay service is on, the Home protection is off, and the owner turns the vendor setting on in Handheld Settings
- **THEN** the Home protection is on, and the vendor setting is 0 within 2 seconds

#### Scenario: Service off
- **WHEN** the Home protection is on and the owner turns the Overlay service off
- **THEN** the vendor setting is 1
