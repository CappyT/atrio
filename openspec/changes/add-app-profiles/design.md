# Design

## Context

This change is phase 4 of `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. Repository paths start at the repository root.

- Phases 1 to 3 are the base: their designs are in `openspec/changes/archive/`. This file names only what changes or is new.
- The Device Functions of phase 2 (`app/src/main/kotlin/sh/cappyt/atrio/device/DeviceFunction.kt`) hold the values, the commands and the reads of each function. A profile reuses them.
- The Overlay service of phase 3 knows the app in front (`overlay/FrontApp.kt`). It drives the profiles.
- Game Assistant facts are in `docs/device/game-assistant.md`, section "Foreground app and per-app work". They are decompiled, not measured.

Terms of this file:

- A profile is an App Profile. The profile values are the six values that a profile can hold: performance mode, fan mode, fan speed, refresh rate, controller style, trigger mode.
- The values of before are the profile values that the device held when the first app with a profile came to the front.
- The active package is the package whose profile applies now, or none.
- The editor is the profile editor.
- The Game Assistant table is the table `application_config` of `configs.db` of Game Assistant.

## Goals / Non-Goals

**Goals:**

- A profile applies within 2 s after its app is in the front, and the values of before return within 2 s after it leaves.
- One rule for apply and release, pure and tested on the JVM.
- One editor for the Overlay and the Hub.
- No write when a value already holds.

**Non-Goals:**

- Brightness, volume, lights and charge values in a profile.
- Touch Schemes and Tuning in a profile: phases 5 and 7.
- A profile for one game inside an emulator.
- A profile while the Overlay service is off.

## Decisions

### Measurements before the wiring

Group 1 of `tasks.md` measures these points on the device. Task 1.3 writes the results here before group 4 starts.

| Point | Preferred route | Fallback |
|---|---|---|
| What Game Assistant writes per app | It writes the controller style and the trigger mode of its table at a change of the app in front, and the fan and performance values 2 s after screen on (decompiled) | Atrio writes again the values that Game Assistant changed |
| Read the Game Assistant table | `sqlite3` on the device through the Root Helper | Copy `configs.db` through the Root Helper into the cache of Atrio, and read it with `SQLiteDatabase` of the platform |
| Empty the Game Assistant table | `sqlite3 <db> 'DELETE FROM application_config'` through the Root Helper, then `am force-stop com.rp.gameassistant` so it drops its cache | The import does not empty the table, and the driver writes again after Game Assistant (row above) |
| Time to apply six values | Six Root Helper calls on the client `root` in less than 1 s | One call with the six commands joined by `&&` |
| Controller style during a game | The game gets the codes of the new style at once, with no disconnect of the controller | The owner session checks a real game. The profile still writes the style at the start of the app |

### Profile model

`profiles` is a new shared package. It may import `device`, `design`, `input` and `feedback`. `overlay` may import it.

```kotlin
enum class ProfileValue { Performance, FanMode, FanSpeed, RefreshRate, ControllerStyle, TriggerMode }

/** A missing key is "do not change". */
data class AppProfile(val values: Map<ProfileValue, Int>)
```

- Each value is an `Int` of its `DeviceFunction` of phase 2: performance `0, 1, 2`, fan mode `0, 1, 4, 5, 6`, fan speed `0..100` in steps of 5, refresh rate `60` or the highest rate, controller style `0, 1`, trigger mode `0, 1, 2`.
- `FanSpeed` is a valid key only with `FanMode` 6, the custom mode. A profile with `FanSpeed` and no `FanMode` 6 is not valid.
- An empty map is not a valid profile.
- `ProfileValue.function` gives the `DeviceFunction` of phase 2. The apply and the read use its `command` and its `read`.
- Order of writes: `Performance`, `FanMode`, `FanSpeed`, `RefreshRate`, `ControllerStyle`, `TriggerMode`. The firmware can change the fan mode after a change of the performance mode (spec of phase 2), so the fan comes after.

### Store

`HubState` gains:

| Field | Type | Default | Key |
|---|---|---|---|
| `profiles` | `Map<String, AppProfile>` | empty | `profile:<package>` |
| `profileBefore` | `Map<ProfileValue, Int>?` | null | `profile_before` |
| `profileActive` | `String?` | null | `profile_active` |
| `gameAssistantImported` | `Boolean` | false | `ga_import_done` |

- `ProfileCodec` writes a profile as `performance=2;fan_mode=5`, with the names of `ProfileValue` in snake case. A text that does not parse gives no profile, and the store drops it.
- `removePackage` of phase 1 keeps the profile: a profile of an app that is not installed stays, as the levels do.
- The debug option `atrio.set` takes `profile:<package>=<codec text>` and `profile:<package>=null`.

### Rule of apply and release

`ProfileRules` in `profiles` is a pure function:

```kotlin
data class ProfileState(val active: String?, val before: Map<ProfileValue, Int>?)
data class ProfileStep(val writes: List<Pair<ProfileValue, Int>>, val next: ProfileState)

fun step(state: ProfileState, front: Front, profiles: Map<String, AppProfile>, device: Map<ProfileValue, Int>): ProfileStep
```

`device` holds the profile values that the device holds now. A value that the Hub cannot read is missing.

| Front | Profile of the front | State | Writes | Next state |
|---|---|---|---|---|
| App P | yes | no active | Each value of P that differs from `device` | active P, before = `device` |
| App P | yes | active Q | The target is `before` with the values of P over it. Each value of the target that differs from `device` | active P, same before |
| App P | yes | active P | The values of P that differ from `device` | same |
| App P | no | active Q | Each value of `before` that differs from `device` | no active, no before |
| Hub | any | active Q, a return target is pending | none | same |
| Hub | any | active Q | Each value of `before` that differs from `device` | no active, no before |
| Nothing | any | any | none | same |
| any | any | no active, no before | none, except the first row | same |

- The order of the writes is the order of `ProfileValue`.
- A value of `before` that the Hub could not read is not written back.
- The driver saves the next state in the store before the first write, so a restart in the middle still gives the values back.

### Driver

`ProfileDriver` in the base package runs in the Overlay service.

- Inputs: each change of `FrontApp`, the store of the process, `ProcessWide.returnPending`, and `ACTION_USER_PRESENT`.
- `ProcessWide.returnPending` is a new `StateFlow<Boolean>`. The service sets it true with the return target of the Device Page. The Hub sets it false when it brings the app back or clears the target.
- At each input, it reads the six values through `VendorSettings`, runs `ProfileRules.step`, saves the next state, then writes each value with its `DeviceFunction.command` on the client `root`.
- Writes run one after the other on one coroutine. A new input cancels no write: the next step starts after the last write, and reads the device again.
- A failed write goes to the failed writes of phase 2, so the message window names the function.
- After `ACTION_USER_PRESENT`, the driver waits 3 s, then runs the step again with the same front. Game Assistant changes the fan 2 s after screen on (decompiled).
- When the service connects with an active state in the store, the driver waits for the first change of `FrontApp`, then runs the step.
- When the pending return of the Device Page clears while the Hub is in front, the driver runs the step with the Hub.
- A save or a removal of a profile in the editor runs the step with the current front.

Rejected: a driver in the Hub. The Hub does not know the app in front while another app is in front.

### Editor

`ProfileEditor` in `profiles` is a composable with its model `ProfileEditorModel`.

- Rows: performance, fan mode, fan speed (only while the fan row is custom), refresh rate, controller style, trigger mode, then the save row and, for an existing profile, the remove row.
- Each value row is a segment: its choices, then "Do not change" as the last choice. Left and right change the choice, as in the Device Page.
- Start values: the profile when it exists, otherwise the six values that the device holds.
- Save is disabled while every row is "Do not change".
- Save writes the profile in the store and runs the step of the driver. Remove deletes it and runs the step.
- When the Overlay service is off, the editor shows the message `profile_needs_service` above the rows.
- The look comes from task 3.1. The editor in the Overlay takes the place of the session panel, and its height can grow to the screen height, with scroll.

### Session panel

- The session panel shows the summary of the profile under the label of the app, in the style of the subtitle of the mock (`docs/design/screens/5-overlay.png`).
- Summary: "Profile: " and the values, joined by ", ", in the order of `ProfileValue`, with the texts of the Device Page: "High", "fan Sport", "fan 40%", "60 Hz", "Retro", "triggers Digital".
- The rows are resume, screenshot, record, edit profile, close the app. The glyph of edit profile is `Sliders` (new).
- Confirm on edit profile shows the editor in place of the session panel. Back in the editor shows the session panel with the focus on edit profile. L1 and R1 still move the focus between the editor and the Device Panel.

### Hub

- The options panel of the home screen gains "App profile" before "App info". The options panel of the Library gains it before "App info".
- "App profile" opens the Device Page on the section "App profiles", with the editor of that app open.
- The Device Page gains the section "App profiles" after "Commands". It lists each profile by the label of its app, or its package when the app is not installed, with its summary. Confirm opens the editor in the content side of the page. Back in the editor shows the list.
- With no profile, the section shows the text `profiles_empty`.

### Import from Game Assistant

`GameAssistantImport` runs once, at the first start of the service with `gameAssistantImported` false, through the routes of task 1.3.

- It reads `SELECT package_name, controller_style, performance_mode, fan_mode, custom_fan_speed, triiger_input_mode FROM application_config`.
- A column that is null, or holds a value that its `DeviceFunction` does not take, is "do not change".
- A row with at least one value gives a profile, when that package has no profile in the store.
- After the save in the store, it empties the table, then sets `gameAssistantImported` to true.
- A failure of the read leaves the flag false: the next start tries again. A failure of the empty step after a good import sets the flag and leaves the table: the driver writes again after Game Assistant.
- It never touches `config_list` and `last_config`, the Touch Schemes.

### Strings

| Key | English | Italian |
|---|---|---|
| `profile_edit` | Edit profile | Modifica profilo |
| `profile_app` | App profile | Profilo app |
| `profile_summary` | Profile: %1$s | Profilo: %1$s |
| `profile_fan` | fan %1$s | ventola %1$s |
| `profile_triggers` | triggers %1$s | grilletti %1$s |
| `profile_keep` | Do not change | Non cambiare |
| `profile_save` | Save profile | Salva profilo |
| `profile_remove` | Remove profile | Rimuovi profilo |
| `profile_needs_service` | Profiles need the Overlay service | I profili richiedono il servizio Overlay |
| `profiles_section` | App profiles | Profili app |
| `profiles_empty` | No profile yet. Make one from the options of an app, or from the Overlay. | Nessun profilo. Creane uno dalle opzioni di un'app o dall'Overlay. |

### Checks

The rules of the checks of phase 3 hold. Rules for this change:

- A check sets each profile value back to its start value at the end, and removes each profile that it made.
- A check of the import makes a copy of `configs.db` of Game Assistant first, and puts the copy back at the end, with its owner, mode and SELinux context.
- A check uses the stand-in game only. It never makes a profile for an app of the owner.

## Risks / Trade-offs

- [Game Assistant writes the same values] -> Group 1 measures it. The import empties its table. The driver writes again 3 s after unlock.
- [A controller style change during a game] -> Group 1 measures what the game sees. A profile applies at the start of the app, before the owner plays.
- [The process of Atrio dies with a profile active] -> The state is in the store. The first step after the restart gives the values back.
- [The owner changes a value in the vendor Quick Settings during a profile] -> It is temporary, as a change in the Overlay is.
- [A failed write] -> The message window names the function. The step after the next change reads the device again and writes what still differs.
- [Writes at each change of the app in front] -> Only for apps with a profile, and only values that differ.

## Migration Plan

- The new store fields have defaults, so the store of phase 3 loads.
- The import runs once at the first start of the service of this version.
- Rollback: install the release build of phase 3. The new keys stay in the store and phase 3 ignores them. The Game Assistant table stays empty: it held no value that phase 3 needs.

## Open Questions

- The look of the editor: the owner picks it in task 3.1.
- The routes of the table "Measurements before the wiring": tasks 1.1 to 1.3.
