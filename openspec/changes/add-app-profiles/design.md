# Design

## Context

This change is phase 4 of `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. Repository paths start at the repository root.

- Phases 1 to 3 are the base: their designs are in `openspec/changes/archive/`. This file names only what changes or is new.
- The Device Functions of phase 2 (`app/src/main/kotlin/sh/cappyt/atrio/device/DeviceFunction.kt` and `DeviceFunctions.kt`) hold the values, the commands, the reads and the checked write of each function. A profile reuses them.
- The Overlay service of phase 3 knows the app in front (`overlay/FrontApp.kt`). It drives the profiles.
- Game Assistant writes no profile value for an app (measured, `docs/device/game-assistant.md`, section "Per-app table"). Its table for each app is empty on the device. So this change imports nothing from it and needs no defence against it.

Terms of this file:

- A profile is an App Profile. The profile values are the six values that a profile can hold: performance mode, fan mode, fan speed, refresh rate, controller style, trigger mode.
- The values of before are the profile values that the device held when the first app with a profile came in front.
- The active package is the package whose profile applies now, or none.
- The editor is the profile editor.
- A return is live from the moment the Overlay opens the Device Page with a return target until an app is in front again or the Hub drops the target.

## Goals / Non-Goals

**Goals:**

- A profile applies within 2 s after its app is in front, and the values of before return within 2 s after it leaves.
- One rule for apply and release, pure and tested on the JVM.
- One editor for the Overlay and the Hub.
- No write when the device already holds the value.
- A temporary change of the owner lasts until the app leaves.

**Non-Goals:**

- Brightness, volume, lights and charge values in a profile.
- Touch Schemes and Tuning in a profile: phases 5 and 7.
- A profile for one game inside an emulator.
- A profile while the Overlay service is off.
- An import from Game Assistant: its table is empty.

## Decisions

### Measurements before the wiring

| Point | Fact | Source |
|---|---|---|
| Game Assistant writes a profile value | No, at a change of the app in front and at screen off and on | Measured 2026-12-21, `docs/device/game-assistant.md` |
| Time of six writes | One `settings put` through the Root Helper takes 43 to 50 ms, so six writes take about 300 ms | `docs/device/device-facts.md` |
| Fan after a performance write | System UI writes `fan_mode` 45 to 99 ms after a performance write: 1 for Standard, 4 for the other modes | `docs/device/system-ui.md`, `docs/device/device-facts.md` |
| Controller style write | The controller input device is replaced by a new one with a new id within 650 ms | Measured 2026-12-17, `docs/device/handheld-settings.md` |
| What an app sees at a style change | The stand-in game keeps the focus and gets each key, with a new device id. The new device is there 72 ms after the start of the writes at the latest | Measured 2026-12-21, `docs/device/handheld-settings.md` |
| Trigger mode write | No new device. A trigger press gives the same event in each mode at the node | Measured 2026-12-21, `docs/device/handheld-settings.md` |

The owner keeps the controller style in profiles and checks it with a real emulator in the owner session (owner decision). A key written at the node does not pass the Controller Driver, so only a real press shows the layout of each style. When the emulator loses the controller, the style leaves the profiles before the phase closes.

### Packages

| Package | Kind | Holds | May import |
|---|---|---|---|
| `profiles` | Shared | `ProfileValue`, `AppProfile`, `ProfileCodec`, `ProfileState`, `ProfileRules`, `ProfileSummary`, `ProfileEditorModel`, `ProfileEditor` | `design`, `input`, `feedback` |
| `overlay` | Shared | As in phase 3 | as in phase 3, and `profiles` |

- `profiles` imports no `device`: it holds the values as `Int`. The hosts give it the choices of each value and their texts.
- `store` keeps the profiles as text: it imports nothing, as before. `profiles` reads and writes that text.
- The base package gains `ProfileDriver`. `ProcessWide.profileDriver` holds one for the process.
- The pages `home`, `library` and `devicepage` may import `profiles` as a shared package.

### Profile model

```kotlin
enum class ProfileValue { Performance, FanMode, FanSpeed, RefreshRate, ControllerStyle, TriggerMode }

/** A missing key is "do not change". */
data class AppProfile(val values: Map<ProfileValue, Int>)
```

- The order of `ProfileValue` is the order of the summary. The writes follow `ProfileValue.writeOrder`: `ControllerStyle`, `TriggerMode`, `Performance`, `FanMode`, `FanSpeed`, `RefreshRate`. The style goes first, because the controller device takes up to 650 ms to come back, and the app may set up its input early.
- A profile is valid when it has at least one value, and when it has `FanSpeed` only together with `FanMode` 6, the custom mode. A profile with the custom mode and no fan speed keeps the speed that the device holds.
- `ProfileValue` holds its codec name (`key`) and its value table (`takes`). `CustomFanMode` is 6. The types of the rule live in `ProfileRules.kt`.
- Each value is an `Int` of its phase 2 function: performance `0, 1, 2`; fan mode `0, 1, 4, 5, 6`; fan speed `0` to `100` in steps of 5; refresh rate `60` or the highest rate of the display; controller style `0` Xbox, `1` Retro; trigger mode `0, 1, 2`.

### Store

`HubState` gains two fields:

| Field | Type | Default | Key |
|---|---|---|---|
| `profiles` | `Map<String, String>` | empty | `profile:<package>`, one key per profile |
| `profileState` | `String?` | null | `profile_state` |

- The values are texts of `ProfileCodec`.
- `HubStore` gains `updateNow(transform)`: it writes with `commit()`. The driver and the editor use it, so the state is on disk before the first write to the device.
- `removePackage` of phase 1 does not touch `profiles`: a profile of an app that is not installed stays.
- The debug option `atrio.set` takes `profile:<package>=<codec text>`, `profile:<package>=null` and `profile_state=null`. It stores the codec text of the parsed profile, so a pair that the codec drops never reaches the store.

### Codec

`ProfileCodec` in `profiles`:

```kotlin
object ProfileCodec {
    fun profile(text: String): AppProfile?
    fun text(profile: AppProfile): String
    fun state(text: String, profiles: Map<String, AppProfile> = emptyMap()): ProfileState?
    fun text(state: ProfileState): String
}
```

- A profile is `performance=2;fan_mode=5`: the names of `ProfileValue` in snake case, then `=` and the number.
- A pair with an unknown name, or a number that its value does not take, is dropped. The codec does not know the rates of the display: it takes any refresh rate from 1 to 1000, and the driver drops a rate that the display does not have. A profile that is then not valid gives null, and the store drops it.
- A state is `active=<package>;`, the values of before with the prefix `before.`, and the values that the active profile set as `applied=` with the names joined by `,`, for example `active=org.dolphinemu;before.performance=0;before.fan_mode=1;applied=performance`. A state with no `applied` takes the values of the profile of the active package, from the profiles that the driver passes. `applied` holds only the values that P set and that the values of before hold. The values of before follow no validity rule: they may hold a fan speed with any fan mode.

### Rule of apply and release

`ProfileRules` in `profiles` is a pure function:

```kotlin
sealed interface ProfileFront {
    data class App(val packageName: String) : ProfileFront
    data object Hub : ProfileFront
}

sealed interface ProfileEvent {
    data class Front(val front: ProfileFront, val returnLive: Boolean) : ProfileEvent
    data class Edited(val packageName: String, val front: ProfileFront, val returnLive: Boolean) : ProfileEvent
    data object Stop : ProfileEvent
}

data class ProfileState(val active: String?, val before: Map<ProfileValue, Int>, val applied: Set<ProfileValue>)
data class ProfileStep(val target: Map<ProfileValue, Int>, val next: ProfileState?)

fun step(state: ProfileState?, event: ProfileEvent, profiles: Map<String, AppProfile>, device: Map<ProfileValue, Int>): ProfileStep
```

- `device` holds the profile values that the device holds now. A value that the driver cannot read is missing.
- `target` holds the values that the device must hold after the step. Each value of `target` that the device already holds needs no write.
- A null state means no active package.

The first row that matches gives the step. P is the package of the event.

| Event | Condition | Target | Next state |
|---|---|---|---|
| `Front(Hub)` | `returnLive` | none | same |
| `Front(Hub)`, `Front(App P)` with no profile of P, or `Stop` | an active package | the values of before | null |
| `Front(Hub)`, `Front(App P)` with no profile of P, or `Stop` | no active package | none | null |
| `Front(App P)`, P has a profile | no active package | `device`, with the values of P over it | active P, before = `device`, applied = P |
| `Front(App P)`, P has a profile | another active package | the values of before, with the values of P over them | active P, same before, applied = P |
| `Front(App P)`, P has a profile | active P | none | same |
| `Edited(P)` | the front is neither App P nor the Hub with a live return and active P | none | same |
| `Edited(P)`, P has a profile | the front is App P, no active package | `device`, with the values of P over it | active P, before = `device`, applied = P |
| `Edited(P)`, P has a profile | an active package | `device`, with the values of P over it, and the value of before for each value in `applied` that P does not hold | active P, same before, applied = P |
| `Edited(P)`, P has no profile | active P | the values of before | null |
| `Edited(P)` | any other case | none | same |

- The front of an `Edited` event is App P, or the Hub with a live return while P is active: the owner edits the profile from the Device Page that the Overlay opened, and the new values apply at once.
- After a performance write, System UI changes the fan mode. A target of `device` with the values of P over it holds the fan mode of before, so the driver writes it back when the profile does not set it.
- The row "active P, front App P" writes nothing. So a change of the owner during a profile lasts until the app leaves: only a save in the editor writes the profile again.
- A save keeps the temporary changes too: its target starts at `device`. A value that the old profile set and the new one does not goes back to its value of before.
- A value of P is part of a target only when the values of before hold that value. So the driver never writes a value that it cannot give back: a key that the driver cannot read, or a value outside the table of its function, such as the Disconnect style of the vendor tile, stays as it is.
- The values of before hold every profile value that the driver could read at the first apply, also the values that the profile does not set. So a temporary change of any profile value returns at the release.
- A value of the device that its function does not take is snapped first, by the driver: the fan speed goes to the nearest step of 5, and any other such value is dropped. A dropped value is never written back.

Rejected: a fixed set of base values that the owner sets once. A change that the owner makes outside games would be undone at each release, and the base values would need their own editor. The values of before keep each change outside games.

Rejected: write the profile again at each event while its app is in front. It ends the temporary changes of the owner, which the spec keeps.

### Driver

`ProfileDriver` in the base package. `ProcessWide.profileDriver` holds one for the process, so the service, the Overlay and the Hub reach the same driver.

```kotlin
class ProfileDriver(
    store: HubStore,
    functions: DeviceFunctions,
    scope: CoroutineScope,
    text: (Int) -> String,
    afterPerformance: Duration = 300.milliseconds,
) {
    fun attach(fronts: Flow<ProfileEvent.Front>, say: (String) -> Unit)  // the service, at connect
    fun detach()                                                         // the service, at stop: sends Stop
    fun edited(packageName: String)                                      // the editor, after a save or a removal
    val front: StateFlow<ProfileFront?>                                  // the last front, for the Overlay and the editor
}
```

- `text` turns the string resource of `failedWriteText` into its text: the driver holds no Context.
- The service sends its `Front` events to the driver through an unlimited channel, so no event between the connect and the attach is lost.
- `edited` does nothing while the driver has no front yet.
- A service that comes on while an app is already in front reads the top activity once when a profile state or a Touch Scheme is stored. Otherwise it sends no `Front` event, and the profile of that app applies at its next window change.
- `ProcessWide.profileDriver(context)` builds it once, with `ProcessWide.store`, a `DeviceFunctions` on the client `root` with the highest refresh rate of the display, and `ProcessWide.scope`. A JVM test builds it with fakes.

- It owns one `DeviceFunctions` on the client `root`. It writes each value with the `FunctionControl.write` of phase 2, which checks the exit code, the output and a read-back. The refresh rate function comes from that instance, with the highest rate of the display.
- Events: the `Front` events of the service, a save or a removal in the editor, and the stop of the service.
- The service builds each `Front` event on its main thread, from one front and one value of the live flag, so the two never race:
  - A change of the package of `FrontApp` gives `Front(front, live)`, with `distinctUntilChanged` on the package. A second activity of the same app is no event. `Front.Nothing` is no event.
  - For an App front, the service emits the event first, then clears the live flag.
  - A change of the live flag to false while the last front is the Hub gives `Front(Hub, false)`.
- While no service is attached, the driver sends no event, and `edited` does nothing. The hosts of the editor store the profile.
- At each event, it reads the six values, snaps them, runs `ProfileRules.step`, saves the next state with `updateNow`, then applies the target.
- Apply: for each value of the target, in `ProfileValue.writeOrder`, it reads the device again and writes the value when it differs. After a write of the performance mode, it waits 300 ms before the fan mode, because System UI writes the fan mode up to 99 ms after it.
- Events run one after the other on one queue in `ProcessWide.scope`, which outlives the service.
- `edited` puts a request on the queue. The queue builds the `Edited` event with its own last front and live flag when it takes the request, so a save never races a change of the front.
- At `attach`, when the store holds an active state, the service reads the top resumed activity once on the client `root` (the read of section "Device Page from the Overlay and back" of phase 3) and sends one `Front` event for it, so a restart with the Hub in front releases at once. A failed read waits for the next event. A write never throws out of the driver: an exception counts as a failed write.
- Before the apply, the driver drops each value of the target that its function does not take, such as a refresh rate that the display does not have.
- A write that gives `WriteResult.Failed`, or throws, calls `say` with the text of `failedWriteText` of phase 2 for its function. The service gives its `MessageTimer` as `say`.
- `detach` puts `Stop` on the same queue, after the apply that runs. So the values of before return when the owner turns the service off, and no write lands after the release.
- After a start of the process with a saved state, the first event of `FrontApp` runs the step: a release when the front has no profile.

Rejected: a driver in the Hub. The Hub does not know the app in front while another app is in front.

Rejected: raw `DeviceFunction.command` calls. They skip the checks of `FunctionControl.write`.

### Live return

- `PendingReturn` of phase 3 gains `live: StateFlow<Boolean>`.
- The service sets it true together with the return target.
- It turns false after the `Front` event of the next App front (the service clears it, section "Driver"), at a `HOME` intent, and when the Device Page closes with no return.
- A new `HomeActivity` with no pending target sets it false (`PendingReturn.activityCreated`). `ReturnTarget` calls `PendingReturn.endLive` when it clears, and when the page closes with no return.
- So Back on the Device Page keeps it true until the app is in front again: the profile is not released in between.
- When no App front comes within 3 s after the Hub brings the app back, for example because the app ended while the Device Page was open, the Hub ends the live return, and the driver releases.

### Editor

`ProfileEditor` in `profiles` is a composable, with its model `ProfileEditorModel`.

- It shows the label of the app, then the rows: performance, fan mode, fan speed, refresh rate, controller style, trigger mode, then the save row and, for an existing profile, the remove row.
- The rows are the rows of variant A (`docs/design/screens/7-profile-1.png`): the label on the left and the value with arrows on the right, as in the Device Panel. The editor in the Overlay is 348 dp wide and scrolls.
- Labels: the strings of the Device Page, `devicepage_section_performance`, `devicepage_section_fan`, `devicepage_custom_speed`, `profile_refresh_rate` (new), `devicepage_style`, `devicepage_triggers`.
- The value rows other than fan speed are segments: their choices, then "Do not change". Left and right change the choice.
- The fan speed row shows only while the fan mode row is the custom mode. It is a slider from 0 to 100 in steps of 5. It always holds a value, because the custom mode needs a speed.
- Start values: the profile when it exists. Otherwise the six values that the device holds, snapped. A start value that the choices do not hold starts on "Do not change".
- The fan speed slider starts at the speed of the profile, then at the speed of the device when the device is in the custom mode, then at 50%, snapped to a step of 5. In another mode the speed key of the device is stale or absent, and reads 0: a slider that started there would save a profile that stops the fan.
- The save row is disabled while every row is "Do not change".
- The host gives the choices of each value with their texts, the start values, and two callbacks for save and remove. `ProfileHost` in the base package gives the choices, the texts and the summary to both hosts. `ProfileEditorBinding.kt` maps the model to the view of `ProfileEditor` and turns a tap into model steps.
- Save writes the profile with `updateNow` on `Dispatchers.IO`, then calls `ProcessWide.profileDriver.edited`. Remove deletes it, then calls `edited`. From the Hub, the front is the Hub, so `edited` writes nothing.
- When the Overlay service is off, the editor shows `profile_needs_service` above the rows. Save still stores the profile.

Rejected: an editor for each surface. One model and one composable serve the Overlay and the Device Page.

### Session panel

- Under the label of the app, the session panel shows the summary of its profile, in the style of the subtitle of the mock (`docs/design/screens/5-overlay.png`).
- `ProfileSummary` joins the values in the order of `ProfileValue` with ", ", after "Profile: ": "Maximum", "fan Sport", "fan 40%", "60 Hz", "Retro", "triggers Digital". It takes a function that gives the text of a value, so a JVM test needs no Android resources.
- The rows are resume, screenshot, record, edit profile, close the app. The glyph of edit profile is `Sliders` (new).
- Confirm on edit profile shows the editor in place of the session panel. Back in the editor shows the session panel with the focus on edit profile. `Home` (L1) and `Library` (R1) still move the focus between the editor and the Device Panel.
- `OverlayModel` gains the row and a mode with the editor open. Its action table gains the editor mode. `PanelRow` holds the five rows of the panel; `SessionRow` keeps the four rows that `SessionRunner` runs.
- Save keeps the editor open and shows the remove row. Remove closes the editor and shows the session panel on edit profile.
- With the editor open, `Back` with the Device Panel in focus still closes the Overlay.

### Hub

- The options panels of the home screen and of the Library gain "App profile", before "App info", with the glyph `Sliders`.
- `Hub.openDeviceSection(section, packageName)` sets a start field of the Hub, then pushes `Page.Device`. The Device Page reads the start once, opens that section and the editor of that app. `Page` stays an enum. A new activity of the Hub has no start: the Device Page opens on its first section.
- "App profile" calls `openDeviceSection(AppProfiles, package)`.
- The Device Page gains the section "App profiles", after "Commands", with the glyph `Sliders`. It lists each profile by the label of its app, or by its package when the app is not installed, in the order of the Library (`apps/AppLists.kt`), with its summary. Confirm opens the editor in the content side of the page. Back in the editor shows the list.
- With no profile, the section shows the text `profiles_empty`.
- A page may not import `devicepage` or the base package, so `Hub` gives the pages `openAppProfile(packageName)` and the profile choices, texts, summary, start, save and remove. The list sorts by the shown name. After a save, the focus goes to the row of that app.
- In the Device Page, the editor draws its own legend inside the content side, and the page shows no legend while the editor is open.

### Strings

| Key | English | Italian |
|---|---|---|
| `profile_edit` | Edit profile | Modifica profilo |
| `profile_refresh_rate` | Refresh rate | Frequenza |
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

The texts of the values reuse the strings of phase 2: `hub_performance_*`, `hub_fan_*`, `devicepage_trigger_*`, the style names and `devicepage_refresh_rate`.

### Checks

The rules of the checks of phase 3 hold. Rules for this change:

- A check reads the start of each key that a profile write touches: `performance_mode`, `persist.vendor.debug.mode`, `fan_mode`, `fan_speed`, `min_refresh_rate`, `peak_refresh_rate`, `temp_abxy_layout_mode`, `flip_button_layout`, `no_create_gamepad_button_layout`, `trigger_input_mode`. At the end it writes each one back, with `settings delete` for a key that was absent.
- A check removes each profile that it made, and sets `profile_state` to null.
- A check uses the stand-in game only. It never makes a profile for an app of the owner.
- The scripts of this change go in `.scratch/checks/p4-<task>/`.

## Risks / Trade-offs

- [A style change during a game] -> The controller is replaced by a new device. The driver writes the style first in `writeOrder`, as soon as the app is in front. The stand-in game kept every key (task 1.2); the owner session checks a real emulator.
- [The process of Atrio dies with a profile active] -> The state is on disk before the first write. The first event after the restart releases.
- [An absent key] -> The read gives a default value, so a release writes that value, and the key is no longer absent. The device behaves the same.
- [The owner changes a value in the vendor Quick Settings during a profile] -> It is temporary: the release gives the values of before back.
- [A failed write] -> The message window names the function. The next event reads the device again.
- [Root writes at each change of the app in front] -> Only for apps with a profile, and only values that differ: at most six calls of about 50 ms.
- [Profile text reaches root commands] -> A value reaches the shell only as an `Int` from the closed table of its function, and `DeviceFunction.command` refuses any other value. A package name never reaches the shell.

## Migration Plan

- This change keeps `versionCode` 1. Install the release build over the installed one with `adb install -r`. The store and the home role stay.
- The new store fields have defaults, so the store of phase 3 loads.
- Rollback: go home first, so no profile is active. Then install the release build of phase 3 with `adb install -r`. Its first write of the store clears every key it does not know (`HubStore.write`), so the profiles are lost.

## Open Questions

- None. The owner session checks the controller style with a real emulator.
