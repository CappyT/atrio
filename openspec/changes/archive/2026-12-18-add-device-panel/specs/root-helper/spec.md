# Spec Delta

## Purpose

A Command Tile holds a command of any length, and a command of the owner can run for ever. The Root Helper client runs a long command through a script file, and it makes the device end a command at its time limit.

## MODIFIED Requirements

### Requirement: Command length
Atrio SHALL run a command of any length completely. A command that is longer than the Root Helper runs inline SHALL run through a script file in the private storage of Atrio. Atrio SHALL NOT send a command that the Root Helper cuts. After the run, Atrio SHALL remove the script file.

#### Scenario: Command over the limit
- **WHEN** a part of Atrio asks for a command of 2000 characters that writes a marker with its last statement
- **THEN** the marker is written, and the caller receives the exit code of the command

#### Scenario: Script file is removed
- **WHEN** a command that ran through a script file has returned
- **THEN** the private storage of Atrio holds no file of that command

## ADDED Requirements

### Requirement: End of a command on the device
A caller SHALL be able to ask that the device ends the command at the time limit. For such a command, the Root Helper SHALL be free for the next command when the limit has passed.

#### Scenario: Command that does not end
- **WHEN** a part of Atrio runs a command that waits for 5 minutes, with a time limit of 30 seconds and the end on the device
- **THEN** the caller gets a timeout failure after 30 seconds, and the next command gets its result

### Requirement: Output of a command from a script file
Atrio SHALL take at most the last 4000 bytes of the output of a command that runs from a script file.

#### Scenario: Large output
- **WHEN** a part of Atrio runs a command from a script file that prints 100000 bytes
- **THEN** the caller receives the exit code and at most the last 4000 bytes of the output
