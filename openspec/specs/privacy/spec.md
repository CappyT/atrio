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
