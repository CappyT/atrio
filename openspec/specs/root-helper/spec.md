# root-helper Specification

## Purpose

The Root Helper is the firmware service that runs a shell command as root. This capability defines how Atrio uses it and how Atrio behaves when it is missing, slow or wrong.

## Requirements

### Requirement: Probe
Atrio SHALL test the Root Helper before the first use in a session. The Root Helper is available only if a test command reports the root identity.

#### Scenario: Stock firmware
- **WHEN** Atrio probes the Root Helper on the stock firmware
- **THEN** the probe reports that the Root Helper is available

#### Scenario: No Root Helper
- **WHEN** the firmware has no Root Helper service
- **THEN** the probe reports that it is not available, and Atrio does not crash

### Requirement: One command at a time
Atrio SHALL send one command at a time to the Root Helper. It SHALL NOT send a command while an earlier one has not returned.

#### Scenario: Two requests together
- **WHEN** two parts of Atrio ask for a command at the same moment
- **THEN** the second command starts only after the first returned

#### Scenario: A caller is cancelled
- **WHEN** a part of Atrio is cancelled while its request waits or runs
- **THEN** the next request from another part gets its result

#### Scenario: An earlier call is stuck
- **WHEN** a command passed its time limit and has not returned, and a part of Atrio asks for another command
- **THEN** the new request fails at once and the Root Helper receives nothing

### Requirement: Time limit
Each command SHALL have a time limit. When the limit passes, Atrio SHALL report a failure to the caller and SHALL stay responsive.

#### Scenario: Helper hangs
- **WHEN** the Root Helper does not answer
- **THEN** the caller gets a timeout failure within the limit, and the interface still reacts to the gamepad

### Requirement: Command length
Atrio SHALL run a command of any length completely. A command that is longer than the Root Helper runs inline SHALL run through a script file in the private storage of Atrio. Atrio SHALL NOT send a command that the Root Helper cuts. After the run, Atrio SHALL remove the script file.

#### Scenario: Command over the limit
- **WHEN** a part of Atrio asks for a command of 2000 characters that writes a marker with its last statement
- **THEN** the marker is written, and the caller receives the exit code of the command

#### Scenario: Script file is removed
- **WHEN** a command that ran through a script file has returned
- **THEN** the private storage of Atrio holds no file of that command

### Requirement: Output
Atrio SHALL return the output of a command to its caller, with each line in order and with the exit code of the command. Empty lines at the end of the output are not kept.

#### Scenario: Three lines of output
- **WHEN** a command prints three lines
- **THEN** the caller receives the three lines in order

#### Scenario: Command fails
- **WHEN** a command ends with exit code 3
- **THEN** the caller receives the exit code 3

#### Scenario: Output with a backslash
- **WHEN** a command prints the text `a\b`, with one backslash between the letters
- **THEN** the caller receives the same text

### Requirement: Failure is visible
When a privileged action fails, the Hub SHALL tell the owner which action failed. It SHALL NOT report success.

#### Scenario: Default home setup fails
- **WHEN** the command that sets the default home fails
- **THEN** the Hub shows a message and the system dialog for the home app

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
