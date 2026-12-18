# command-tiles Specification

## Purpose

A Command Tile runs a shell command that the owner wrote, as root. This capability defines how the owner manages the tiles and what happens at a run.

## Requirements

### Requirement: A tile has a name, a glyph and a command
A Command Tile SHALL have a name, one glyph from a set, and a command. The owner SHALL type the name and the command with the keyboard of the system. A tile with an empty name or an empty command SHALL NOT be saved.

#### Scenario: Add a tile
- **WHEN** the owner adds a tile with a name, a glyph and a command
- **THEN** the tile is in the commands section and in the Device Panel, also after a restart of the device

#### Scenario: Empty command
- **WHEN** the owner tries to save a tile with no command
- **THEN** the tile is not saved, and the page says what is missing

### Requirement: Edit and remove
The owner SHALL be able to change each part of a tile and to remove a tile. A removal SHALL need a second confirm.

#### Scenario: Remove
- **WHEN** the owner removes a tile and confirms the question
- **THEN** the tile is gone from the commands section and from the Device Panel

#### Scenario: Remove, then cancel
- **WHEN** the owner removes a tile and answers the question with back
- **THEN** the tile stays

### Requirement: Run a tile
A confirm on a Command Tile in the Device Panel SHALL run its command as root through the Root Helper. The command SHALL run completely, whatever its length. While it runs, the tile SHALL show that it runs and SHALL take no second confirm.

#### Scenario: Run
- **WHEN** the owner confirms on a tile whose command writes a marker file
- **THEN** the marker file exists

#### Scenario: Long command
- **WHEN** the owner runs a tile with a command of 2000 characters that writes a marker with its last statement
- **THEN** the marker is written

### Requirement: Result of a run
After a run, the Hub SHALL show a message with the name of the tile and its result: done, or failed with the exit code. When the command did not start, the message SHALL say so. The commands section SHALL show the output of the last run of each tile.

#### Scenario: Command fails
- **WHEN** a command ends with exit code 3
- **THEN** the message says that the tile failed with code 3

#### Scenario: Root Helper is not available
- **WHEN** the owner runs a tile and the Hub cannot reach the Root Helper
- **THEN** the message says that the tile did not start

### Requirement: Time limit of a run
A run SHALL have a time limit of 30 seconds. When the limit passes, the Hub SHALL end the command, and the message SHALL say that the tile took too long. The Device Functions SHALL work again after it.

#### Scenario: Command that does not end
- **WHEN** the owner runs a tile whose command waits for 5 minutes
- **THEN** after 30 seconds the message says that the tile took too long, and a change of the fan mode then works

### Requirement: A run does not block the Device Functions
While a Command Tile runs, a change of a Device Function SHALL reach the device.

#### Scenario: Fan mode during a run
- **WHEN** a tile runs a command that waits for 20 seconds, and the owner changes the fan mode
- **THEN** the device holds the new fan mode within 2 seconds

### Requirement: Only the owner runs a command
The Hub SHALL run a Command Tile only on a confirm of the owner on that tile. The Hub SHALL keep the tiles in its private storage.

#### Scenario: Hub starts
- **WHEN** the Hub starts
- **THEN** no command runs
