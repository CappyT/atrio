## ADDED Requirements

### Requirement: Mouse mode before the scheme of the app
While the mouse mode is on, Atrio SHALL send the scheme of the mouse mode for each app in the front, in place of the scheme of the app.

#### Scenario: Mouse mode over a game with a scheme
- **WHEN** the mouse mode is on and a game with a scheme is in the front
- **THEN** the stick moves the pointer, and the scheme of the game applies again when the mode is off

## MODIFIED Requirements

### Requirement: Apply while the app is in the front
While the Overlay service is on, and Game Assistant and the mouse mode are off, Atrio SHALL send the scheme of the app in the front to the Controller Driver when the scheme is on. For the Hub, and for an app with no scheme or with a scheme that is off, Atrio SHALL send an empty scheme. Atrio SHALL send nothing when the Controller Driver already holds what Atrio sent last. While the device is locked, Atrio SHALL hold an empty scheme. While the vendor mouse mode is on, Atrio SHALL send nothing.

#### Scenario: Start a game with a scheme
- **WHEN** a game with a scheme that maps A to a tap comes to the front and the owner presses A
- **THEN** the game gets a touch at the place of the element, and no A key

#### Scenario: Button that the scheme does not hold
- **WHEN** the same game is in the front and the owner presses B, which the scheme does not hold
- **THEN** the game gets the B key

#### Scenario: Back to the Hub
- **WHEN** the owner goes home from the game
- **THEN** A works as a button in the Hub

#### Scenario: Lock screen
- **WHEN** the screen goes off and on over the game and the lock screen shows
- **THEN** the buttons work as buttons, and the scheme applies again after the unlock

#### Scenario: End of the mouse mode
- **WHEN** the owner turns the vendor mouse mode on and off over the game
- **THEN** the scheme of the game applies again within 2 seconds

#### Scenario: Controller Driver starts again
- **WHEN** the Controller Driver restarts while the game is in the front
- **THEN** Atrio sends the scheme of the game again
