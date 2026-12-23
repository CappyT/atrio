## MODIFIED Requirements

### Requirement: Page with sections
The Device Page SHALL be a page with a side menu and these sections: performance, fan, lights, battery, controller, screen, commands, app profiles. It SHALL work with the gamepad and with touch, as the settings page of Atrio does.

#### Scenario: Open the page
- **WHEN** the owner opens the Device Page from the Device Panel
- **THEN** the page opens with its first section in focus

#### Scenario: Back from the page
- **WHEN** the menu of the Device Page is in focus and the owner presses back
- **THEN** the page closes, and the page under it is shown

## ADDED Requirements

### Requirement: App profiles section
The app profiles section SHALL list each App Profile with the name of its app and its values, in the order of the names. Confirm on a profile SHALL open its editor. A profile of an app that is not installed SHALL stay in the list with its package name.

#### Scenario: List
- **WHEN** Dolphin and RetroArch have a profile and the owner opens the app profiles section
- **THEN** the section shows Dolphin and RetroArch with their values

#### Scenario: No profile
- **WHEN** no app has a profile
- **THEN** the section says how to make one: from the options of an app, or from the Overlay
