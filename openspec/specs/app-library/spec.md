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
The Library page SHALL let the owner pin the app in focus and hide the app in focus, each with one button.

#### Scenario: Pin
- **WHEN** the owner pins a Library app
- **THEN** the app leaves the grid and is the last Pinned App on the home screen

#### Scenario: Hide
- **WHEN** the owner hides a Library app
- **THEN** the app leaves the grid and the count of hidden apps grows by one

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
