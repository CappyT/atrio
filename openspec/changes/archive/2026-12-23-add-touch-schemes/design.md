# Design

## Context

This change is phase 5 of `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. `docs/device/touch-schemes.md` holds the vendor facts that this design uses: the binder call, the parcel layout, the units and the types.

- Phase 4 (`openspec/changes/add-app-profiles/`) is the base. `ProfileDriver.front` gives the app in front, and the editor rows of `profiles/ProfileEditor.kt` are reused.
- Each fact that only the device shows is in the section "Device checks". `verification.md` has the results.

Terms of this file:

- A scheme is a Touch Scheme.
- The empty scheme has no element. The driver then gives the plain gamepad.
- The scheme editor is the editor of this change. The profile editor is the one of phase 4.

## Goals / Non-Goals

**Goals:**

- The scheme of an app applies within 1 s after its app is in front, and the plain gamepad returns within 1 s after it leaves.
- The buttons always work in the Overlay and in the Hub.
- A lossless copy of the elements of a built-in scheme.
- An editor that needs no touch screen, and that takes one.

**Non-Goals:**

- An app in portrait. The places are shares of the long and the short side, and the vendor editor works in landscape only. The row then shows a message.
- The points under "Out of scope" in `proposal.md`.
- A check that the native engine accepts each value. Atrio sends only the types and ranges that the vendor editor writes, or what a built-in scheme holds.

## Decisions

### Owner decisions taken by default

The owner asked for work with no stop. These defaults stand until the owner changes them.

| Point | Default | Why |
|---|---|---|
| Who sends the scheme while Game Assistant is on | Only Game Assistant | It replaces any other scheme at each change of the app in front. Two owners would race |
| When Game Assistant goes off | The owner uses a row in the settings. Atrio never turns it off by itself | The step disables a system app, and the row also undoes it |
| Schemes for each app | One | The roadmap says "a scheme per app" |
| Where the editor is | Only in the Overlay | The places need the picture of the game |
| Import of the owner's schemes | None | `config_list` holds only the scheme `empty` |
| Work in the editor with no save | It stays in memory for each app until the save, the removal or the end of the process | One B press too many, or the screen off, would else lose a dozen placed elements |

### Packages

| Package | Kind | Holds | May import |
|---|---|---|---|
| `schemes` | Shared | `TouchScheme`, `SchemeElement`, `SchemeJson`, `SchemeParcel`, `SchemeEditorModel`, `SchemeMarkers` | `design`, `input`, `profiles` |
| `overlay` | Shared | As in phase 4 | as in phase 4, and `schemes` |

- `store` keeps each scheme as text and imports nothing, as for the profiles.
- The base package gains `ControllerClient` (the binder), `SchemeDriver`, `BuiltInSchemes` and `GameAssistant`. `ProcessWide` holds one of each.

### Scheme model

`SchemeElement` is one flat class for a key and for a stick, with a field for each value of the parcel layout. A built-in scheme so keeps every value. `TouchScheme` is a list of elements and the flag `on`.

- `x` and `y` are 0 to 9999, `radius` is 0 to 9999. The reader clamps them.
- `ElementKind` is Tap (key types 4001 to 4004), Swipe (4011 to 4014), Stick (stick types 5001 and 5005), or Other.
- A new tap is type 4001 with radius 0. A new swipe is type 4011 with width 50. A new stick is type 5001 with radius 1500. Each starts at the centre, 5000 and 5000.

### Text form

`SchemeJson` reads and writes the JSON of the vendor: `keyConfigs` and `joystickConfigs` with the vendor field names. Atrio adds one field, `atrioOn`. So one reader serves the store and the built-in schemes.

- An absent field takes the default of the vendor class: 0, false, null, and 1000100 for `sensitivity`. An absent `atrioOn` is true.
- A string field reads as null when `isNull` is true: `optString` of Android gives the text "null" for a JSON null. The reader drops a byte order mark at the start.
- `swipeData` comes from `swipeUpOut`, `swipeUpScale` and `swipeUpPercentage`. The writer writes the three fields.
- An element with no `name` or no `type` is dropped. A text that is not a JSON object gives null.
- The store key is `scheme:<package>`, and `HubState.schemes` maps the package to the text.
- The debug option `atrio.set` takes `scheme:<package>=<json>`, and `=null` removes the scheme. The device scripts use it.
- `org.json` is a platform class. The JVM tests use the library `org.json:json`.

### Parcel

`SchemeParcel.write(scheme, id, packageName, sink)` writes the layout of `docs/device/touch-schemes.md` to a `ParcelSink`, an interface with `string`, `int`, `long`, `float` and `flag`. `ControllerClient` gives a sink over `android.os.Parcel`, and the JVM test gives a list.

- An empty map is the int 0. A list is its size, then for each item the int 1 and the item.
- The id is `atrio:<package>`. The empty scheme has the id `empty`, as in the vendor app: Game Assistant then sends nothing for an app with no scheme.
- `builtIn` and `readOnly` are false, `type` is 0, `alpha` is 1, `version` is 1, the times and `toolbarLocation` are 0.

### Driver

`SchemeDriver` has one state, `SchemeInput`: the app in front, whether the Overlay window is present, whether the device is unlocked, whether the mouse mode is on, and the schemes of the store.

`schemeFor(input)` is pure. The first row that matches wins:

| Condition | Result |
|---|---|
| The vendor mouse mode is on | nothing to send |
| The Overlay window is present, or the device is locked or its screen is off | the empty scheme |
| The app in front has a scheme that is on | that scheme |
| Any other case, also a front that is not known | the empty scheme |

- The driver owns the scheme while the service is attached and Game Assistant is off or absent. Only then does it hold the binder.
- It sends the result when it differs from what it sent last on this binder. A new binder has nothing sent.
- Handheld Settings sends a scheme of its own while `global_gamepad_to_mouse_mode` is 1, and an empty one when the key goes to 0. When the key leaves 1, the driver waits 500 ms, counts nothing as sent, and sends the result.
- Before each scheme the driver calls code 7 and waits for its return. It lifts every held input. A stick held at the Home press would else keep its touch.
- A send that fails is tried again 3 times, 500 ms apart, for the newest state only. Then the driver shows the message `scheme_not_applied`. The next change of the state tries again.
- The work runs on one coroutine of `ProcessWide.scope`. The last state wins over the ones before it.
- `release()` is one step of that coroutine: it sends the empty scheme on the held binder, waits for the reply, drops the binder and counts nothing as sent. It waits 2 s at most for a binder, and sends nothing while Game Assistant or the mouse mode holds the scheme. `detach` uses it. The switch to Game Assistant calls `handOver()`, which returns after 5 s also when the Controller Driver hangs, and `takeBack()`.
- After a restart of the process in a game, no window event comes. The service reads the top activity once when a scheme is stored, as it does for an active profile. Until then the empty scheme holds.
- The Hub calls `releaseAtStart()` at the start of its activity. With the service not connected and Game Assistant off, it binds, sends the empty scheme and unbinds. A dead service so never leaves the Hub with touches in place of buttons.

The Overlay counts as present until its window is gone, not until the close starts. B closes the Overlay, and a scheme that maps B would else turn the end of that press into a touch.

### Client of the Controller Driver

`ControllerClient` binds `com.ro.mapping.action.MAPPING_SERVICE` in `com.rp.mapping` with `BIND_AUTO_CREATE`. `ControllerProbeService` of the debug build is the pattern.

- `open()` starts the bind, `close()` ends it, and `connection` is a `StateFlow` with the live connection or null. `onServiceDisconnected` gives null. `onBindingDied` binds again.
- A bind that returns false is tried again after 2 s while the client is open.
- At each connect it reads the API version with code 1. With a version other than 10, `connection` stays null and Atrio sends nothing.
- It never starts, stops or kills the driver (ADR 0002).

### Game Assistant

`GameAssistant` reads `ApplicationInfo.enabled` of `com.rp.gameassistant` with `MATCH_DISABLED_COMPONENTS`, and gives a `StateFlow<Boolean?>`: on, off, or null when the package is not installed. Null counts as off for the driver.

- It reads the state at its creation, at the attach of the driver, at the resume of the settings page, after its own command, and at `ACTION_PACKAGE_CHANGED`, `ACTION_PACKAGE_ADDED` and `ACTION_PACKAGE_REMOVED` of the package. So `adb shell pm enable` also ends the sends of Atrio.
- Off: `pm disable-user --user 0 com.rp.gameassistant`. On: `pm enable com.rp.gameassistant`. Both run through the Root Helper with a limit of 10 s.
- For On, the driver runs `handOver()` first and sends nothing until the state is read again. After the command it sends nothing: Game Assistant has the scheme.
- The app is persistent: its process survives the disable and a force stop, and Android starts it again after a kill. So the switch does not end it. It gets no window event while it is disabled, so it sends no scheme. Its floating icon stays until the next restart, and the message `settings_game_assistant_restart` says so.
- `Hub` gives the pages `gameAssistant`, the state, and `switchGameAssistant(on)`, which returns whether the asked state holds. The settings page shows `settings_game_assistant_failed` when it does not.
- What the owner loses: the floating icon and its drawer, whose functions phase 3 replaced, and the property `sys.sensor.ver`, which is 1 only for a gyroscope test app. The two writes at the screen off are from Handheld Settings, so they stay.

### Built-in schemes

`BuiltInSchemes.forPackage(name)` gets the `ApplicationInfo` of `com.rp.gameassistant` with `MATCH_DISABLED_COMPONENTS`, opens its assets with `getResourcesForApplication(info)`, and parses each file of `configs/`. It builds the map from package to schemes once per process, on `Dispatchers.IO`, at the first open of the editor. A file that does not parse is skipped. The title is `titles.default`, else the file name with no extension.

The editor can open before the map is ready. `SchemeEditorModel.withBuiltIns` adds the rows later and keeps the work, the page and the focus.

### Editor model

`SchemeEditorModel` is pure, as `ProfileEditorModel`. Its state holds the scheme in work, whether a stored scheme exists, the built-in schemes, the page, and the focus as a row id. An element row has the index of its element as its id.

| Page | Rows |
|---|---|
| List | on or off, each element, add tap, add swipe, add stick, each built-in scheme, save, remove scheme |
| Element | input, direction (swipe), length (swipe), size (stick), place, remove element |
| Place | none: the marker has the focus |

The input row:

- Its choices are the inputs that no other element takes, plus the input of the element itself, in the order below. An input that is not in the list comes first. A built-in scheme can hold one input twice: both keep it until the owner changes one.
- A key takes `A`, `B`, `X`, `Y`, `L1`, `R1`, `L2`, `R2`, `L3`, `R3`, `UP`, `DOWN`, `LEFT`, `RIGHT`, `SELECT`, `START`, `M1`, `M2`. A stick takes `LEFT_JOYSTICK` and `RIGHT_JOYSTICK`. `HOME` and `BACK` are not offered: Home opens the Overlay.
- The ends do not wrap, as in every value row.

The sliders:

- Length goes from 20 to 300 in steps of 10. Size goes from 500 to 4500 in steps of 250: the vendor editor stops at about 4600.
- The length shows its value, and the size a rounded percentage. A press goes to the next step in its direction, so 1879 goes to 2000 or 1750.

| Action | Then the page and the focus | Store |
|---|---|---|
| Add | Element of the new element, input row. The element has the first free input. With no free input the row is dimmed | no change |
| Confirm an element row | Element, input row | no change |
| Place, then A | Element, place row, new place | no change |
| Place, then B | Element, place row, old place | no change |
| Remove element | List, the row at the same index, or the add tap row | no change |
| Built-in scheme | List, the switch row. The elements are replaced and the switch keeps its value | no change |
| Save | List, save row. The remove row shows | the scheme |
| Remove scheme | The editor closes | no scheme |
| B on Element | List, the row of that element | no change |
| B on List | The editor closes. The work stays in memory | no change |

- A new scheme is on. The first focus is the switch row.
- Place moves by 100 of 10000 for each press or repeat, and stops at 0 and 9999. A touch or a drag sets the place at the finger.
- Save is dimmed with no element. Remove scheme shows only with a stored scheme.
- X, Y, L1, R1 and Start do nothing in the editor.

### Overlay

- `PanelRow.TouchScheme` comes after `EditProfile`, with the glyph `Touch`.
- `OverlayState.scheme` is true while the scheme editor is open. `handleOverlay` then gives each action to the scheme editor. Not handled means that the editor closes, with the focus on the touch scheme row.
- With the display in portrait, the row shows the message `scheme_landscape_only` and opens nothing.
- The rows show in `ProfileEditorPanel`, at the place of the profile editor. The Device Panel does not show. `EditorRowKind.Segment` gains the parameter `muted`, false by default. `ProfileEditorBinding` sets it for "Do not change", and so does the gallery.
- The notice of the panel shows `scheme_needs_off` while Game Assistant is on.
- On the page Place, the panel, the performance bar and the veil are hidden, and a legend shows at the bottom centre.
- A tap on the veil closes the Overlay as before, except on the page Place, where it places the marker.

`SchemeMarkers` draws on the whole screen. With the width `w` and the height `h` in pixels, the centre of an element is `x * w / 10000` and `y * h / 10000`, and a radius is `radius * h / 10000`.

| Element | Marker |
|---|---|
| Tap and Other | A disc of 36 dp with the name of the input in the style `Small`. A stick shows L or R |
| Swipe | The same disc, and an arrow of 40 dp from its edge in the direction. The arrow has one length and does not show the length of the swipe |
| Stick | A disc with the letter L or R, and a ring of 2 dp at the real radius |

The disc is Ink at 80%, with a Paper line of 2 dp. The element in work has the accent colour in place of Paper. Every marker shows on each page. 
### Store

`HubState.schemes: Map<String, String>`. The save and the removal use `updateNow`. A removed package keeps its scheme, as it keeps its profile.

### Strings

`R/values*/strings_schemes.xml`, except the ones that start with `settings_`, which are in `strings_settings.xml`.

| Key | English | Italian |
|---|---|---|
| `scheme_title` | Touch scheme | Schema touch |
| `scheme_on` / `scheme_off` | On / Off | Attivo / Spento |
| `scheme_state` | Scheme | Schema |
| `scheme_element` | %1$s: %2$s | %1$s: %2$s |
| `scheme_kind_tap` | Tap | Tocco |
| `scheme_kind_swipe` | Swipe | Scorrimento |
| `scheme_kind_stick` | Virtual stick | Levetta virtuale |
| `scheme_kind_other` | Special | Speciale |
| `scheme_add_tap` | Add tap | Aggiungi tocco |
| `scheme_add_swipe` | Add swipe | Aggiungi scorrimento |
| `scheme_add_stick` | Add virtual stick | Aggiungi levetta |
| `scheme_built_in` | Use "%1$s" | Usa "%1$s" |
| `scheme_save` / `scheme_remove` | Save scheme / Remove scheme | Salva schema / Rimuovi schema |
| `scheme_input` | Button | Tasto |
| `scheme_direction` | Direction | Direzione |
| `scheme_up` / `_down` / `_left` / `_right` | Up / Down / Left / Right | Su / Giù / Sinistra / Destra |
| `scheme_length` / `scheme_size` | Length / Size | Lunghezza / Dimensione |
| `scheme_place` | Place on screen | Posiziona |
| `scheme_remove_element` | Remove element | Rimuovi elemento |
| `scheme_left_stick` / `scheme_right_stick` | Left stick / Right stick | Levetta sinistra / Levetta destra |
| `scheme_place_here` / `scheme_place_cancel` | Place here / Cancel | Posiziona qui / Annulla |
| `scheme_needs_off` | Schemes start when Game Assistant is off | Gli schemi partono con Game Assistant spento |
| `scheme_landscape_only` | Touch schemes need a landscape app | Gli schemi touch richiedono un'app orizzontale |
| `scheme_not_applied` | Touch scheme not applied | Schema touch non applicato |
| `settings_game_assistant` | Game Assistant | Game Assistant |
| `settings_game_assistant_turn_on` / `_turn_off` | Turn on / Turn off | Attiva / Spegni |
| `settings_game_assistant_restart` | Game Assistant leaves the screen at the next restart | Game Assistant sparisce dallo schermo al prossimo riavvio |
| `settings_game_assistant_failed` | Game Assistant did not change | Game Assistant non è cambiato |

The inputs of a key show their letters, and the D-pad shows the arrow words of the directions with "D-pad" before them (`scheme_dpad`, "D-pad %1$s").

## Device checks

These checks need the device. They are task 5.2, at the end of the work.

1. The Controller Driver takes the parcel: code 5 returns the elements that code 4 sent.
2. A tap, a swipe and a stick reach the stand-in game at their places, and B stays a key. A real press is needed: a key written at the node does not pass the Controller Driver, but the call `injectEvents` may.
3. Overlay, Hub and Home with a scheme that maps A, B and the D-pad.
4. `pm disable-user` stops the schemes of Game Assistant and does not end the Controller Driver or Handheld Settings. After it, the screen off and on still gives the two writes. `pm enable` brings it back with its accessibility entry.
5. The built-in schemes are readable while Game Assistant is off.
6. The length of a swipe for the widths 20, 50 and 300.
7. The time from the app in front to the send.
8. A stick held at the Home press, and B held for 400 ms at the close: no touch stays and none starts.
9. The vendor mouse mode on and off over a game with a scheme.
10. The lock screen over a game with a scheme: the buttons are buttons.

## Risks

- The native engine may refuse or misread a scheme. The first check covers the parcel. Until it passes, Game Assistant stays on, and Atrio sends nothing.
- A crash of Atrio leaves the last scheme in the driver. The system starts the service again, and the driver sends the right scheme at the attach. When the service stays dead, the start of the Hub sends the empty scheme. Outside Atrio, `adb shell pm enable com.rp.gameassistant` gives the vendor behaviour back.
- An update of the firmware can change the interface. The version check of `ControllerClient` then stops the sends.

## Migration Plan

The store gains keys that phase 4 drops at its first write. Rollback: turn Game Assistant on in the settings, then install the build of phase 4. The schemes are lost.
