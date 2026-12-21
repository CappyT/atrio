## MODIFIED Requirements

### Requirement: Live readings
The surfaces with Device Functions SHALL show the temperature of the processor, the speed of the fan and the power that the battery gives or takes. A reading that the Hub cannot read SHALL be hidden. The readings SHALL stop when no such surface, no Overlay and no performance bar over apps is shown.

#### Scenario: Readings are available
- **WHEN** the Device Panel is open
- **THEN** the three readings show values that are at most 5 seconds old

#### Scenario: Another app is in front
- **WHEN** another app covers the Hub, the Overlay is closed and the performance bar over apps is off
- **THEN** the Hub reads no value

#### Scenario: Performance bar over apps
- **WHEN** another app covers the Hub and the performance bar over apps shows
- **THEN** the Hub reads the values of the bar, and no value that only the Device Panel shows
