# Proposal

## Why

The owner sets the performance mode, the fan, the refresh rate and the controller layout by hand for each game, each time. The Device Panel and the Overlay make the change quick, but not automatic. This change is phase 4 of `docs/roadmap.md`: App Profiles. A profile holds Device Function values for one app. Atrio applies them when the app comes to the front, and gives the values of before back when it leaves.

## What Changes

- An App Profile holds, for one Android package: the performance mode, the fan mode with the speed of the custom mode, the refresh rate, the controller style and the trigger mode. Each value can be "do not change".
- Atrio applies the profile when the app comes to the front. It remembers the values that the device held before, and gives them back when the app leaves for the Hub or for an app with no profile. From one app with a profile to another, the second profile applies over the remembered values.
- A change that the owner makes while a profile is active lasts until the app leaves. Only the editor writes a profile.
- The profile editor shows the five values, each with "do not change". The owner saves with A, leaves with B, and can remove the profile.
- Three ways to the editor: the row "Edit profile" in the session panel of the Overlay, a row "App profile" in the options panel of an app on the home screen and in the Library, and a section "App profiles" of the Device Page with every profile.
- The session panel names the profile of the app in front under its name, as the mock shows: "Profile: High, fan Sport".
- Game Assistant keeps a table of values for each app, and it stays enabled until phase 5. A measurement shows what it applies. Atrio imports its rows once as App Profiles, then empties the table, so only Atrio writes values for each app. The Touch Schemes stay.

Out of scope:

- Brightness and volume in a profile: the owner changes them often by hand.
- Touch Schemes in a profile: phase 5.
- Tuning values: phase 7.
- A profile for one game inside an emulator. Android sees the package of the emulator only, so RetroArch has one profile for every core.
- A mark on the icons of apps with a profile.

## Capabilities

### New Capabilities

- `app-profiles`: the content of a profile, its apply and its release, the temporary changes, the editor, and the import from Game Assistant.

### Modified Capabilities

- `session-actions`: the session panel names the profile and gains the row "Edit profile".
- `device-page`: a section "App profiles".
- `home-screen`: the options for the app in focus gain "App profile".
- `app-library`: the options panel of the Library gains "App profile".

## Impact

- New code in the app: a package `profiles` (the model, the rules of apply and release, the import), the editor composable, a section of the Device Page, a row in two options panels and in the session panel.
- The Overlay service drives the apply: it already knows the app in front. Without the service, no profile applies.
- The store gains the profiles, the remembered values, and the flag of the import.
- On the device: Atrio writes up to six settings through the Root Helper at each change of the app in front that has a profile, and once empties a table of Game Assistant.
- The version catalog gets no new entry.
