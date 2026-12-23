## Purpose

The owner lowers the highest CPU and GPU clocks for less heat, noise and battery drain.

## ADDED Requirements

### Requirement: Limits of the clocks
Atrio SHALL offer the CPU limits none, 2.5, 2.1 and 1.6 GHz, named after the fastest core, and the GPU limits none, 550, 475, 401 and 295 MHz. Atrio SHALL NOT raise a clock above its factory value.

#### Scenario: Set a limit
- **WHEN** the owner sets the CPU limit 1.6 GHz on the Device Page
- **THEN** under load no core of the console runs above the clock of that limit

#### Scenario: Remove a limit
- **WHEN** the owner sets the limit to none
- **THEN** the cores reach the factory clocks under load

#### Scenario: The vendor writes its limits again
- **WHEN** a limit is set, and an app starts, the performance mode changes, or 20 seconds pass
- **THEN** the limit applies again within 3 seconds

### Requirement: End at a restart
A limit SHALL end at a restart of the console, and Atrio SHALL then show none.

#### Scenario: After a restart
- **WHEN** a limit was set and the console restarts
- **THEN** the clocks have no limit, and the Device Page shows none

### Requirement: Limits in an App Profile
An App Profile SHALL hold a CPU limit and a GPU limit, or leave each one alone.

#### Scenario: Game with a limit
- **WHEN** a game whose profile sets both limits comes to the front, and the owner then goes home
- **THEN** both limits apply in the game, and the values of before apply in the Hub
