# home-screen Specification

## Purpose

The home screen is the first screen of the Hub. It lets the owner start a Pinned App with the gamepad and see the state of the device at a glance.

## Requirements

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

### Requirement: Setup as default home
On its first start, Atrio SHALL make itself the default home through the Root Helper. If that fails, Atrio SHALL show the system dialog where the owner confirms Atrio as the home app.

#### Scenario: Root Helper works
- **WHEN** Atrio starts for the first time and the Root Helper is available
- **THEN** Atrio is the default home with no action from the owner

#### Scenario: Root Helper fails
- **WHEN** Atrio starts for the first time and the Root Helper is not available
- **THEN** Atrio shows a message and the system dialog that asks to make it the home app

#### Scenario: Owner declines
- **WHEN** the owner declines the system dialog
- **THEN** Atrio does not show the dialog again at the next start

### Requirement: Fullscreen landscape
The Hub SHALL fill the screen in landscape. It SHALL hide the status bar and the navigation bar while it is in the foreground.

#### Scenario: Hub in the foreground
- **WHEN** the home screen is shown
- **THEN** no system bar is visible and the layout is landscape

### Requirement: Pinned Apps dock
The home screen SHALL show the Pinned Apps in a row, in the order the owner set, followed by one plate that opens the Library. The row SHALL scroll when the plates do not fit.

#### Scenario: Pinned Apps exist
- **WHEN** the owner has four Pinned Apps
- **THEN** the row shows the four apps in the owner's order and then the Library plate

#### Scenario: No Pinned App
- **WHEN** the owner has no Pinned App
- **THEN** the row shows only the Library plate and a line of text that says how to pin an app

### Requirement: App in focus
The home screen SHALL show the name of the app in focus and when the owner last opened it. The plate in focus SHALL be larger than the other plates and SHALL carry the focus ring.

#### Scenario: Focus moves
- **WHEN** the owner moves the focus from one Pinned App to the next
- **THEN** the name and the last-opened line change to the new app, and the new plate is the large one

### Requirement: Start an app
The home screen SHALL start the app in focus when the owner confirms. If the app cannot start, the Hub SHALL stay on the home screen and say why.

#### Scenario: App starts
- **WHEN** a Pinned App is in focus and the owner presses the confirm button
- **THEN** the app comes to the foreground

#### Scenario: App was removed
- **WHEN** the owner confirms on a Pinned App that is no longer installed
- **THEN** the Hub shows a message, and the app is no longer on the home screen

#### Scenario: Start is refused
- **WHEN** the owner confirms on a Pinned App that is installed, and the system refuses the start
- **THEN** the Hub shows a message that says that the app cannot be opened, and the app stays a Pinned App

### Requirement: Clock
The home screen SHALL show the current time and date. The time SHALL follow the 12 or 24 hour setting of the system, and the date SHALL be in the system language.

#### Scenario: Minute changes
- **WHEN** the system clock passes to the next minute while the home screen is shown
- **THEN** the time on the home screen changes within one second

### Requirement: Device readings
The home screen SHALL show the temperature of the processor, the fan mode, the performance mode, and the battery level with its charging state. The readings SHALL follow the device while a page that shows them is in front and SHALL stop when it is not. A reading that the Hub cannot read SHALL be hidden.

#### Scenario: Readings are available
- **WHEN** the home screen is shown
- **THEN** the four readings show the current values, and the temperature is at most 10 seconds old

#### Scenario: A mode changes
- **WHEN** the fan mode changes in the system Quick Settings while the home screen is shown
- **THEN** the fan reading shows the new mode within 3 seconds

#### Scenario: Another app is in front
- **WHEN** another app covers the Hub
- **THEN** the Hub reads no device value

#### Scenario: A reading is not available
- **WHEN** the Hub cannot read one of the values
- **THEN** that reading is hidden and the other readings stay

### Requirement: Options for the app in focus
The home screen SHALL offer a menu for the app in focus with these actions: move it in the row, remove it from the Pinned Apps, hide it, edit its App Profile, open its system info page, and open the settings of Atrio.

#### Scenario: Move a Pinned App
- **WHEN** the owner chooses to move a Pinned App and presses right once, then confirms
- **THEN** the app is one place to the right, and the order is the same after a restart of the Hub

#### Scenario: App profile
- **WHEN** the owner opens the options of a Pinned App and selects the app profile row
- **THEN** the profile editor of that app opens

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
