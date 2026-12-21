## MODIFIED Requirements

### Requirement: Button map
The pages of the Hub SHALL use these buttons: A confirms, B goes back, X opens the options or the first action of the screen, Y opens the Device Panel from the home screen and from the Library, R1 opens the Library from the home screen, L1 returns to the home screen, Start opens the settings of Atrio. The Overlay SHALL use its own map, which the overlay capability defines.

#### Scenario: Back on the home screen
- **WHEN** the home screen is shown and the owner presses B
- **THEN** nothing changes and the Hub stays in front

#### Scenario: Back from the Library
- **WHEN** the Library is open and the owner presses B
- **THEN** the home screen is shown, and the focus is where it was before the Library opened

#### Scenario: Device button on the Library
- **WHEN** the Library is open and the owner presses Y
- **THEN** the Device Panel opens, and no app changes its level

#### Scenario: L1 in the Overlay
- **WHEN** the Overlay is open over a game with the Device Panel in focus and the owner presses L1
- **THEN** the session panel has the focus, and the home screen is not shown
