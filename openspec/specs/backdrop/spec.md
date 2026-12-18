# backdrop Specification

## Purpose

The Backdrop is the animated background that fills the screen behind the Hub. It gives the Hub its look, and the interface takes its accent colour from it.

## Requirements

### Requirement: System wallpaper as Backdrop
The Hub SHALL be able to show the system wallpaper as the Backdrop, also when it is a live wallpaper.

#### Scenario: Live wallpaper is set
- **WHEN** the owner selects the system wallpaper as the Backdrop and a live wallpaper is active
- **THEN** the live wallpaper moves behind the home screen

### Requirement: Built-in landscape
The Hub SHALL ship one built-in Backdrop: a low-poly landscape that it draws itself. The landscape SHALL be an original scene with a neutral subject.

#### Scenario: Built-in Backdrop is selected
- **WHEN** the owner selects the built-in landscape
- **THEN** the landscape fills the screen and the system wallpaper is not visible

#### Scenario: Live wallpaper under the landscape
- **WHEN** the built-in landscape is selected and a live wallpaper is set in the system
- **THEN** the live wallpaper draws no frame while the Hub is in front

### Requirement: Time of day
The built-in landscape SHALL follow the real time: dawn, day, dusk and night each have their own colours, and the colours change gradually between them.

#### Scenario: Night
- **WHEN** the system time is 23:00
- **THEN** the landscape uses the night colours

#### Scenario: Between two times of day
- **WHEN** the system time is 21:00
- **THEN** each colour of the landscape is between its dusk value and its night value

### Requirement: Slow motion
The built-in landscape SHALL move slowly and SHALL stop its animation when the Hub is not in the foreground.

#### Scenario: A game is in the foreground
- **WHEN** another app covers the Hub
- **THEN** the Hub draws no Backdrop frame

### Requirement: Readable interface
The Hub SHALL keep its text readable over any Backdrop with a dark veil behind the text areas. Text over the veil SHALL have a contrast ratio of at least 4.5 to 1. Large text, such as the clock and the app name, SHALL have at least 3 to 1.

#### Scenario: Bright wallpaper
- **WHEN** the system wallpaper is a white image
- **THEN** the clock, the readings, the app name and the legend still meet the contrast ratio

#### Scenario: Built-in landscape at each time of day
- **WHEN** the built-in landscape is the Backdrop, at any time of the day
- **THEN** each text of the home screen meets the contrast ratio over the landscape

### Requirement: Accent from the Backdrop
The Hub SHALL take its accent colour from the active Backdrop and SHALL change it when the Backdrop changes. When the Backdrop gives no colour, the Hub SHALL use its default accent.

#### Scenario: Wallpaper changes
- **WHEN** the owner sets a new system wallpaper while it is the Backdrop
- **THEN** the focus ring uses a colour from the new wallpaper without a restart of the Hub

#### Scenario: Wallpaper gives no colour
- **WHEN** a live wallpaper that reports no colours is the Backdrop
- **THEN** the focus ring uses the default accent
