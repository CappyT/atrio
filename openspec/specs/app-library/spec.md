# app-library Specification

## Purpose

The Library holds every app that the owner can start but did not pin. Together with the Pinned Apps and the Hidden Apps it decides where each installed app appears in the Hub.

## Requirements

### Requirement: Three visibility levels
Each app that the system can launch SHALL have exactly one level: Pinned App, Library, or Hidden App. A new app SHALL start in the Library.

#### Scenario: App is installed
- **WHEN** the owner installs an app while the Hub runs
- **THEN** the app appears in the Library without a restart of the Hub

#### Scenario: App is removed
- **WHEN** the owner uninstalls an app
- **THEN** the app disappears from the Pinned Apps, the Library and the Hidden Apps

### Requirement: Library page
The Library page SHALL show the apps of the Library level as a grid of plates with the app name under each plate, sorted by name. It SHALL show how many apps are in the Library and how many are hidden, and the same device readings as the home screen.

#### Scenario: Open the Library
- **WHEN** the owner opens the Library from the home screen
- **THEN** the grid shows every Library app in name order and no Pinned App and no Hidden App

#### Scenario: More apps than fit
- **WHEN** the Library has more apps than two rows hold
- **THEN** the grid scrolls and the app in focus stays visible

### Requirement: Start an app from the Library
The Library page SHALL start the app in focus when the owner confirms.

#### Scenario: Start
- **WHEN** an app is in focus in the Library and the owner presses the confirm button
- **THEN** the app comes to the foreground

### Requirement: Pin and hide
The Library page SHALL let the owner pin the app in focus, hide the app in focus, and edit its App Profile from an options panel. The options button SHALL open the panel for the app in focus, with these rows: pin to the home screen, hide, app profile, app info. Back SHALL close the panel with no change.

#### Scenario: Pin
- **WHEN** the owner opens the options of a Library app and selects the pin row
- **THEN** the app leaves the grid and is the last Pinned App on the home screen

#### Scenario: Hide
- **WHEN** the owner opens the options of a Library app and selects the hide row
- **THEN** the app leaves the grid and the count of hidden apps grows by one

#### Scenario: App profile
- **WHEN** the owner opens the options of a Library app and selects the app profile row
- **THEN** the profile editor of that app opens

#### Scenario: Close the options
- **WHEN** the options panel is open and the owner presses back
- **THEN** the panel closes, the same app is in focus, and no app changes its level

### Requirement: Levels survive a restart
The Hub SHALL keep the level of each app and the order of the Pinned Apps across a restart of the Hub and of the device.

#### Scenario: Reboot
- **WHEN** the device restarts
- **THEN** the Pinned Apps, their order and the Hidden Apps are the same as before

### Requirement: Levels survive an app that is not available
The Hub SHALL keep the level and the place of an app while the system cannot launch it, and SHALL NOT show the app during that time. The Hub SHALL remove the level of an app only when the app is uninstalled.

#### Scenario: App returns
- **WHEN** a Pinned App is not available for a time, as a disabled app is, and then is available again
- **THEN** the app is a Pinned App at the same place

### Requirement: Levels survive an app update
The Hub SHALL keep the level and the place of an app when an update of that app renames the activity that starts it.

#### Scenario: Renamed start activity
- **WHEN** an update renames the start activity of a Pinned App that has one start activity
- **THEN** the app is still a Pinned App at the same place

### Requirement: The Hub does not list itself
The Hub SHALL NOT show Atrio as an app at any level.

#### Scenario: Atrio in the app list
- **WHEN** the Library is shown
- **THEN** Atrio is not in the grid
