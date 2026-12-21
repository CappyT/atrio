# device-panel Specification

## Purpose

The Device Panel is the compact surface for the Device Functions that the owner uses often. In this phase it opens over the home screen and the Library. A later phase shows the same panel over a running app.

## Requirements

### Requirement: Open and close
The Device button SHALL open the Device Panel at the right side of the home screen and of the Library. Back and the Device button SHALL close it. While the panel is open, the page behind it SHALL take no action.

#### Scenario: Open from the home screen
- **WHEN** the home screen is shown and the owner presses the Device button
- **THEN** the panel opens at the right side with its first row in focus, and the home screen stays visible behind it

#### Scenario: Close
- **WHEN** the panel is open and the owner presses back
- **THEN** the panel closes, and the focus of the page is where it was

#### Scenario: Home button
- **WHEN** the panel is open and the owner presses the Home button
- **THEN** the panel closes, and the home screen is shown

### Requirement: Content
The panel SHALL hold, from the top: the live readings; a row for the performance mode; a row for the fan mode; a slider for the brightness; a slider for the volume; tiles for the stick LEDs, the refresh rate, the charge limit and the performance bar; and the Command Tiles of the owner. When the content is higher than the panel, the panel SHALL scroll and keep the element in focus in view.

#### Scenario: No Command Tile
- **WHEN** the owner has no Command Tile
- **THEN** the panel shows the three tiles of the Device Functions, the tile of the performance bar, and no empty place

#### Scenario: Switch the performance bar
- **WHEN** the tile of the performance bar is in focus and off, and the owner confirms
- **THEN** the switch of the performance bar is on in the settings, and the tile shows the on state

### Requirement: Change a value in the panel
In the panel, up and down SHALL move the focus between the rows. Left and right SHALL change the value of a row or of a slider, and SHALL move between the tiles of a tile row. Confirm on a tile SHALL switch it. A change SHALL apply at once.

#### Scenario: Next fan mode
- **WHEN** the fan row is in focus with the Smart mode and the owner presses right
- **THEN** the device holds the Sport fan mode, and the row shows it

#### Scenario: End of the values
- **WHEN** a row shows its last value and the owner presses right
- **THEN** the value does not change

#### Scenario: Switch a tile
- **WHEN** the tile of the stick LEDs is in focus and off, and the owner confirms
- **THEN** the stick LEDs are on, and the tile shows the on state

### Requirement: Way to the Device Page
The panel SHALL offer one action that opens the Device Page.

#### Scenario: All settings
- **WHEN** the panel is open and the owner presses the options button
- **THEN** the panel closes and the Device Page opens

### Requirement: Legend and feedback
The panel SHALL show a legend with the actions that work in it. A move, a change and a close in the panel SHALL give the same sound and haptic feedback as on a page.

#### Scenario: Legend of the panel
- **WHEN** the panel is open
- **THEN** its legend shows the action that opens the Device Page and the action that closes the panel

### Requirement: Touch in the panel
Each action of the panel SHALL be possible with a touch: a tap on the arrows of a row, a drag on a slider, a tap on a tile, and a tap outside the panel to close it.

#### Scenario: Drag a slider
- **WHEN** the owner drags the volume slider to its middle
- **THEN** the media volume is at half

#### Scenario: Tap outside
- **WHEN** the owner taps the page beside the panel
- **THEN** the panel closes, and the page takes no action from that tap
