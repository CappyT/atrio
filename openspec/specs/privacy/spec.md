# privacy Specification

## Purpose

The owner replaces vendor software to have less code that can send data out of the device. This capability states what Atrio never does.

## Requirements

### Requirement: No network access
Atrio SHALL NOT ask for the permission to use the network.

#### Scenario: Installed package
- **WHEN** the installed Atrio package is inspected
- **THEN** it does not request the internet permission

### Requirement: No account and no telemetry
Atrio SHALL work with no account and SHALL NOT collect usage data for anyone but the owner.

#### Scenario: First start
- **WHEN** Atrio starts for the first time
- **THEN** it asks for no sign-in and shows the home screen

### Requirement: No sound from the microphone
A recording of Atrio SHALL hold the sound that the apps play, and SHALL NOT hold sound from the microphone.

#### Scenario: Owner speaks during a recording
- **WHEN** a recording runs over a game and the owner speaks near the device
- **THEN** the file holds the sound of the game and no sound of the voice

### Requirement: Captures stay on the device
Atrio SHALL save screenshots and recordings only in the shared storage of the device.

#### Scenario: Saved recording
- **WHEN** a recording stops
- **THEN** its file is in the shared movies of the device, and Atrio sends it nowhere
