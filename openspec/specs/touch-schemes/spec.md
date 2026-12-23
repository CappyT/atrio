# touch-schemes Specification

## Purpose

A Touch Scheme turns the buttons and sticks into touches for one app that has no gamepad support. Atrio keeps the schemes and gives the scheme of the app in front to the Controller Driver.

## Requirements

### Requirement: Content of a scheme
A Touch Scheme SHALL belong to one Android package and SHALL hold at least one element. An element SHALL have an input and a place on the screen. The owner SHALL be able to make these elements: a tap that holds the touch while its button is down, a swipe up, down, left or right with a length, and a virtual stick with a size. A scheme SHALL be on or off.

#### Scenario: Scheme with a tap and a stick
- **WHEN** the owner saves a scheme for a game with a tap on A and a virtual stick on the left stick
- **THEN** the scheme of the game holds those two elements with their places after a restart of Atrio

#### Scenario: No element
- **WHEN** the scheme in the editor has no element
- **THEN** the save action is not available

### Requirement: Apply while the app is in the front
While the Overlay service is on and Game Assistant is off, Atrio SHALL send the scheme of the app in the front to the Controller Driver when the scheme is on. For the Hub, and for an app with no scheme or with a scheme that is off, Atrio SHALL send an empty scheme. Atrio SHALL send nothing when the Controller Driver already holds what Atrio sent last. While the device is locked, Atrio SHALL hold an empty scheme. While the vendor mouse mode is on, Atrio SHALL send nothing.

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

### Requirement: The Overlay keeps the gamepad
While the Overlay is open, Atrio SHALL hold an empty scheme in the Controller Driver, so each button works in the Overlay. It SHALL send the scheme of the app again after the Overlay window is gone.

#### Scenario: Overlay over a game with a scheme
- **WHEN** the Overlay opens over a game whose scheme maps A and the D-pad
- **THEN** the D-pad moves the focus of the Overlay and A confirms

### Requirement: One owner of the scheme
While Game Assistant is on, Atrio SHALL send no scheme, and the editor SHALL say that schemes start when Game Assistant is off. When the service stops, Atrio SHALL leave an empty scheme in the Controller Driver, unless Game Assistant or the vendor mouse mode holds the scheme.

#### Scenario: Game Assistant is on
- **WHEN** Game Assistant is on and the owner opens the editor over a game
- **THEN** the editor shows the notice, and the owner can still edit and save

#### Scenario: Overlay service turned off
- **WHEN** a scheme applies and the owner turns the Overlay service off
- **THEN** the buttons work as a gamepad again

### Requirement: Editor over the game
The editor SHALL show a marker at the place of each element over the picture of the game. It SHALL let the owner add, change, place and remove elements with the gamepad and with touch. Two elements SHALL NOT take the same input when the owner chooses it in the editor. A place SHALL stay on the screen. Only the save action SHALL change the stored scheme.

#### Scenario: Place an element
- **WHEN** the owner chooses to place an element and holds right on the D-pad
- **THEN** the panels are hidden, the marker moves right in steps, and it stops at the edge of the screen

#### Scenario: Keep the old place
- **WHEN** the owner moves the marker and presses B
- **THEN** the marker is at its place of before

#### Scenario: Place with a finger
- **WHEN** the owner places an element and touches the screen
- **THEN** the marker is at the finger

#### Scenario: Leave with no save
- **WHEN** the owner adds an element, leaves the editor with B and opens it again
- **THEN** the stored scheme does not change, and the editor still holds the new element

#### Scenario: App in portrait
- **WHEN** the display is in portrait and the owner confirms the touch scheme row
- **THEN** a message says that schemes need a landscape app, and the editor does not open

#### Scenario: Remove the scheme
- **WHEN** the owner uses the remove action of the editor
- **THEN** the app has no scheme

### Requirement: Built-in schemes
The editor SHALL offer each built-in scheme that Game Assistant has for the app in the front, also while Game Assistant is off. The choice SHALL replace the elements in the editor, and the store SHALL change only at the save. Atrio SHALL keep each element of a built-in scheme that its editor cannot make, and SHALL send it unchanged except for its input and its place.

#### Scenario: Use a built-in scheme
- **WHEN** the app in the front has a built-in scheme and the owner chooses it and saves
- **THEN** the scheme of the app holds each stick and each key of the built-in scheme

#### Scenario: App with no built-in scheme
- **WHEN** no built-in scheme names the app in the front
- **THEN** the editor offers no built-in scheme
