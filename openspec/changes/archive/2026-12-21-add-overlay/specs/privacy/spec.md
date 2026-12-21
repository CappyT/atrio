## ADDED Requirements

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
