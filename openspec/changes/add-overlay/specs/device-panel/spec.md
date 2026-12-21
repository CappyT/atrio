## MODIFIED Requirements

### Requirement: Content
The panel SHALL hold, from the top: the live readings; a row for the performance mode; a row for the fan mode; a slider for the brightness; a slider for the volume; tiles for the stick LEDs, the refresh rate, the charge limit and the performance bar; and the Command Tiles of the owner. When the content is higher than the panel, the panel SHALL scroll and keep the element in focus in view.

#### Scenario: No Command Tile
- **WHEN** the owner has no Command Tile
- **THEN** the panel shows the three tiles of the Device Functions, the tile of the performance bar, and no empty place

#### Scenario: Switch the performance bar
- **WHEN** the tile of the performance bar is in focus and off, and the owner confirms
- **THEN** the switch of the performance bar is on in the settings, and the tile shows the on state
