## MODIFIED Requirements

### Requirement: Only the owner changes a function
The Hub SHALL change a Device Function, the brightness or the volume only on an action of the owner, or for an App Profile that the owner made. A profile SHALL never change the brightness or the volume.

#### Scenario: Hub starts
- **WHEN** the Hub starts
- **THEN** each Device Function has the value that it had before the start
