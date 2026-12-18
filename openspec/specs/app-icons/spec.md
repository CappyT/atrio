# app-icons Specification

## Purpose

The Hub shows every app with a one-colour icon, so that icons of different styles look like one set over any Backdrop.

## Requirements

### Requirement: Icon source order
For each app the Hub SHALL take the icon from the first source that has one: an image the owner picked, the monochrome layer of the app's own icon, the installed icon pack, a silhouette that the Hub makes from the colour icon.

#### Scenario: App with a monochrome layer
- **WHEN** an app ships a monochrome icon layer and the owner picked no image
- **THEN** the Hub shows that layer in one colour

#### Scenario: App without a monochrome layer, pack has it
- **WHEN** an app ships no monochrome layer and the selected icon pack has an icon for it
- **THEN** the Hub shows the icon of the pack in one colour

#### Scenario: No source but the colour icon
- **WHEN** an app has no monochrome layer and no icon in the pack
- **THEN** the Hub shows a silhouette made from the colour icon

### Requirement: Icon pack choice
The settings of Atrio SHALL let the owner select one of the installed icon packs, or none.

#### Scenario: Pack is uninstalled
- **WHEN** the selected icon pack is uninstalled
- **THEN** the Hub falls back to the other sources and the setting shows none

### Requirement: Owner-picked icon
The Hub SHALL let the owner pick an image file as the icon of an app, and remove that choice.

#### Scenario: Pick an image
- **WHEN** the owner picks an image for an app
- **THEN** the Hub shows that image as a one-colour icon, also after a restart

### Requirement: Icon colour
The Hub SHALL draw every icon in one colour that contrasts with its plate: light on a plate that is not in focus, dark on the plate in focus.

#### Scenario: Focus changes
- **WHEN** a plate gets the focus
- **THEN** its icon turns from the light colour to the dark colour
