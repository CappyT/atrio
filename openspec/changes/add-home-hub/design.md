# Design

## Context

This change is phase 1 of the seven phases in `docs/roadmap.md`. The motivation is in `proposal.md`, the work items are in `tasks.md`, and the terms are in `GLOSSARY.md`. Paths in this file start at the repository root.

- The target is one Retroid Pocket 6 on stock firmware, Android 13 (SDK 33). Its facts are in `docs/device/device-facts.md`.
- Atrio is the product name and the package name of the Hub. This file says "the Hub" for the app and "Atrio" for the package.
- The approved mock is `docs/design/mock.html`, with its rules in `docs/design/README.md`. The renders are the PNG files in `docs/design/screens/`.
- The Root Helper is a service of the stock firmware that runs a shell command as root for any app. `docs/device/root-helper.md` describes it, and ADR 0001 (`docs/adr/0001-unrestricted-root-helper.md`) records the choice to use it.
- Agents write the code, at most four at a time. Each task lists the paths it may write, and no two tasks that run together write the same file.

## Goals / Non-Goals

**Goals:**

- Shared parts that later phases reuse: the Root Helper client, the device readings, the design system, the input actions and the focus helpers.
- No work while the Hub is not in the foreground: no service, no timer, no animation.
- Pure logic that runs in JVM unit tests, with no device.

**Non-Goals:**

- Support for another device or another firmware.
- A dependency injection framework. The Hub builds about ten objects by hand in one class.
- A signing key for release builds.

## Decisions

### One Gradle module, with packages as boundaries

The app is one module, `app`, with the base package `sh.cappyt.atrio`.

| Package | Holds | May import |
|---|---|---|
| (base) | `HomeActivity`, `Hub`, `PageStack`, debug options | every package |
| `root` | Root Helper client | none |
| `device` | Device readings, names of the vendor values | `root` |
| `store` | Settings and app levels on disk | none |
| `apps` | Installed apps, visibility levels, start of an app | `store` |
| `icons` | Icon sources, silhouette rule, owner images | none |
| `design` | Tokens, font, shared components, colours for the components | none |
| `input` | Actions, key map, focus helpers | none |
| `feedback` | Sound synthesis and haptics | none |
| `backdrop` | Backdrop modes, landscape, veil, colours from the Backdrop | `design` |
| `setup` | Home role | `root`, `store` |
| `home`, `library`, `settings` | One page each | every shared package, and the base types `Hub`, `Page` and `PageStack` |

A JVM test reads the imports of each source file and fails on an import that this table does not allow. The test looks only at imports that start with `sh.cappyt.atrio.`. Every package may import the generated `R` and `BuildConfig` classes. A shared package imports no base type, and a page imports no other page.

Paths:

| Content | Path |
|---|---|
| Sources | `app/src/main/kotlin/sh/cappyt/atrio/<package>/` |
| JVM tests | `app/src/test/kotlin/sh/cappyt/atrio/<package>/` |
| Instrumented tests | `app/src/androidTest/kotlin/sh/cappyt/atrio/<package>/` |
| Debug-only code | `app/src/debug/kotlin/sh/cappyt/atrio/<package>/` |
| Strings | `app/src/main/res/values/strings_<package>.xml` and `app/src/main/res/values-it/strings_<package>.xml` |
| Font | `app/src/main/res/font/bricolage_grotesque.ttf`, copied from `docs/design/fonts/` |
| Font licence | `app/src/main/assets/licenses/bricolage-grotesque-ofl.txt` |

Shared files have one owner at a time: the tasks of group 1, then the wiring task. The shared files are the Gradle files, `gw`, `app/src/main/AndroidManifest.xml` and the files of the base package. A task that needs a change in a shared file stops and reports it.

Each task writes the English and the Italian strings of its own package.

Rejected: several Gradle modules. They add build files and build time, and one app for one device does not need them.

### Dependencies

Group 1 adds every dependency. No later task adds one. Each library has the newest stable version that accepts `compileSdk` 36: newer Compose, core and lifecycle versions need platform 37.1, which is not installed.

- Build: Android Gradle Plugin, Kotlin with the Compose compiler plugin, JDK 21. `minSdk` 33, `targetSdk` 33 (the SDK of the device), `compileSdk` 36 with build tools 36.0.0. The debug build has no application id suffix.
- App: the Compose BOM with `ui`, `ui-graphics`, `foundation` and `ui-tooling-preview`; `androidx.activity:activity-compose`; `androidx.core:core-ktx`; `androidx.lifecycle:lifecycle-runtime-compose`; `kotlinx-coroutines-android`.
- Debug only: Compose `ui-tooling`.
- JVM tests: JUnit 4, `kotlin-test-junit`, `kotlinx-coroutines-test`, `net.sf.kxml:kxml2` for XML parsing outside Android.
- Instrumented tests: `androidx.test:runner` and `androidx.test.ext:junit`.

Rejected: the Material 3 components, whose shapes and states do not match the approved mock. Rejected: Robolectric. Android-bound code stays thin, and pure functions hold the logic.

### One activity, a page stack and the Hub object

- `HomeActivity` is the only activity of the release build. It holds a `PageStack` and a `Hub`.
- `Page` has three values: home, Library, settings. The home screen is the bottom of the stack.
- `PageStack` has `top`, `topId`, `push(page)`, `pop()` and `reset()`. `pop()` returns false on the home screen, and the Hub then consumes back: the activity never finishes.
- Each entry of the stack has its own id. `push` does nothing when the page is already on top. `reset()` replaces the stack with a new home entry.
- The stack is one state value, and each change is one write: a reader on another thread never sees an empty stack.
- The activity saves the stack with its instance state: the pages, their ids and the next id. A new activity instance restores it, so an id is never used for two entries. The state of each entry is saved under its id.
- The activity keeps the state of each entry with a saveable state holder, by entry id, and drops the state of an entry that leaves the stack. A page gets its focus back when the page above it closes. A page that opens again starts new.
- The system sends a `HOME` intent for each press of the Home button, also when another app is in front. On every `HOME` intent the activity calls `reset()`. The new home entry starts with the first Pinned App in focus.
- `Hub` is one class that holds the shared objects. Group 1 creates it with the page stack and the clock. The clock is a function that returns the current `LocalDateTime`. The wiring task adds the store, the app list, the icons, the Root Helper client, the readings, the feedback, the Backdrop state, the key map and the colours.
- Each page is one composable that takes the `Hub`: `HomeScreen(hub)`, `LibraryPage(hub)`, `SettingsPage(hub)`. Group 1 creates them as placeholders. The task of each page replaces its placeholder.
- The activity declares the `HOME` and `DEFAULT` categories and no `LAUNCHER` category, so no app list shows Atrio. It is `singleTask`, landscape, and out of the Recents list.
- The theme gives the window a transparent background. It does not use the translucent window attribute, which changes how the system treats the activity under it. The activity sets and clears the show-wallpaper flag of the window in code, and the Backdrop decision says when.
- The system bars are hidden. A swipe from the edge shows them for the time the system sets.
- The manifest declares package visibility for the launcher intent and for the two icon pack actions. Without it the system hides other apps from the Hub. The manifest also requests the vibrate permission.

### Wiring of the Hub

The activity builds the `Hub` in `onCreate` and closes it in `onDestroy`. A page reaches every shared object through the `Hub`.

| Member of `Hub` | Use |
|---|---|
| `store`, `apps`, `icons`, `ownerImages`, `root`, `setup` | The shared objects of their packages |
| `pages`, `clock` | The page stack, and the function that gives the current time |
| `readings` | A state flow of the device readings |
| `controllerStyle` | A state flow of the controller style value |
| `act(action)` | Runs an action as a key press does. A tap on a legend entry calls it |
| `report(outcome)` | Plays the feedback of an outcome that came from a touch |
| `say(text)` | Shows a message |
| `ActionHandler(handler)` | Composable. The page in front registers its handler with it |
| `appIcon(component)` | Composable. Gives the painter of the icon of an app, or null while it loads |
| `readingsRow()` | Composable. Gives the entries of the readings row, with their text |
| `legendEntry(action, text)` | Composable. Gives a legend entry with the label of the button for the current controller style |

Actions:

- The handler of a page takes an action and returns an outcome. `Outcome` is in `input`: not handled, silent, moved, confirmed, closed, opened.
- The Hub plays the feedback of the outcome, in one place: the focus sound and the tick for moved, the confirm sound and the click for confirmed, the back sound for closed, the page-open sound for opened.
- For an action that the page did not handle, the Hub applies the default. Back removes the top page (closed). Home resets the stack. Settings opens the settings page (opened). Library opens the Library from the home screen (opened). Any other action does nothing.
- The activity acts on the press of a key, not on its release. A held key repeats only for a move, through the repeat limit.
- The activity gives the back gesture of the system to the Hub as the back action.
- The platform sends no event for a stick that does not move. While the stick is past its threshold, the activity calls the stick handler on a timer.
- The controller declares the D-pad both as keys and as hat axes (measured). The activity consumes each joystick motion event, and moves for a hat value with the rules of the stick. A D-pad key moves through the key map.
- For an action that the design names no outcome for, the default is silent: home has no sound.
- When the controller style cannot be read, the style is Retro, the value of the device.
- A key with no action goes to the system.

Backdrop:

- The activity draws the Backdrop and the veil under the pages: the home veil for the home screen, the full veil for the other pages. The veil changes with the page fade.
- The activity sets the show-wallpaper flag from the Backdrop state, and gives the Accent and Plate colours to the components through `LocalComponentColors`.

Readings, icons and messages:

- The Hub runs the readings while the activity is resumed and the page in front is the home screen or the Library.
- `readingsRow()` gives the temperature as whole degrees, the names of the two modes, and the battery level with the bolt glyph while it charges. Its texts are in `strings_hub.xml`. The Italian mode names are those of the mock: Spenta, Piano, Smart, Sport, Manuale, and Standard, Performance, Massima.
- `appIcon` resolves the icon off the main thread, with the selected icon pack. It resolves again when the pack setting or an owner image changes.
- The activity shows one message at a time at the bottom left: 36 dp from the left, 12 dp from the bottom, at most 380 dp wide, for 4 s. A new message replaces the one on the screen.

Life of the activity:

- A stick driver stops at pause and when the window loses its focus. A release of the stick or of the D-pad then goes to another window, so the driver must not wait for it.
- Each move from the stick, from the hat and from a key repeat passes one repeat limit, so two held controls give 8 moves per second together. A new press and a change of direction run at once, as a first key press does: they start the limit again.
- The Hub holds the audio tracks only while the activity is resumed. It builds them at resume, off the main thread, and releases them at pause. A sound that is asked for before the tracks are ready does not play. A track of the low-latency kind takes one of the few fast mixer slots of the device, and a game in front needs them.
- The clouds, the readings and the stick drivers run only while the activity is resumed. The palette and the colours of the wallpaper follow while the activity is visible, also when it is paused under a dialog.
- The Hub reads the colours of the wallpaper once for each start of the activity, off the main thread, and shares the result.
- The Root Helper client is one object for the process, so two activity instances never send two commands at once.
- The home role steps at start run at most once in a process.
- An action that arrives in the frame between a page change and the first frame of the new page gets the default of its action. This needs two presses less than 30 ms apart, so the Hub does not queue it.

Home role:

- At start the activity runs the start entry point of `setup`. When the result needs the dialog, the activity shows the message and starts the role dialog.

Debug builds read the options only from a new start intent, not from the intent of a restored activity. An option with a bad value is ignored. A start intent with no `atrio.time` gives the real clock again.

Debug builds read options from the extras of the start intent: `atrio.time` (`HH:mm`, fixes the clock), `atrio.page` (`home`, `library` or `settings`, opens that page) and `atrio.set` (`key=value`, writes a setting, or the Pinned Apps or the Hidden Apps as launch components with commas between them). Release builds ignore them. Debug builds also write a log line for each key event (tag `AtrioInput`), each sound and haptic (tag `AtrioFeedback`) and each home role step (tag `AtrioSetup`).

Rejected: the Navigation Compose library. The stack has three pages, and back only removes the top one.

### Input actions and an explicit focus model

- `input` turns key events into actions: move in a direction, confirm, back, options, secondary action, Library, home, settings.
- The map uses the key code only and ignores the source of the event. `input keyevent` over adb then drives the Hub in a check.
- The key map, the focus helpers, the repeat limit and the stick handler are in `input` and do not depend on the activity. The key-press rule and the stick timers are in the base package, next to the activity that feeds them. The Overlay of phase 3 draws outside the activity: that phase moves the two to `input`.
- The intended map is in the `gamepad-navigation` spec: A confirms, B is back, X is options, Y is the secondary action, R1 opens the Library, L1 returns to the home screen, Start opens the settings. The D-pad and the left stick move.
- The map uses the Android key codes: `BUTTON_A`, `DPAD_CENTER` and `ENTER` confirm; `BUTTON_B`, `BACK` and `ESCAPE` go back; `BUTTON_X` is options; `BUTTON_Y` is the secondary action; `BUTTON_R1` opens the Library; `BUTTON_L1` returns to the home screen; `BUTTON_START` opens the settings; the four `DPAD` codes move.
- The D-pad of the device reaches the app as hat axes, not as keys (measured, `docs/device/input.md`). The `DPAD` key codes serve a keyboard and `adb shell input keyevent`.
- The style key is the vendor setting `temp_abxy_layout_mode`: 0 Xbox, 1 Retro, 2 None. The device has 1, and its Quick Settings tile says "Retro". In the Xbox style, each face button sends the code of its place on an Xbox controller, so the printed A sends `BUTTON_B` (measured, `docs/device/input.md`).
- The owner session measured the codes: the owner pressed the buttons in the Retro and the Xbox style with the debug build in front, and the log of the debug build showed the codes. `docs/device/input.md` holds them.
- The map is the same for each style (owner decision): the Hub follows the key codes, and the legend shows the letter of the code. It does not map the buttons back to their printed letters.
- `device` reads and observes the style key with the read path that the readings task measures, and the activity gives each new value to the key map.
- The activity passes each stick motion to `input` and consumes it, so the platform makes no D-pad keys from the stick. `input` treats an axis value over 0.5 as a direction, repeats it after 400 ms, and then every 125 ms while the stick is held.
- Each page keeps its focus as state, as an index or a key. The focus stops at the end of a row or a grid and does not wrap.
- In a grid, a move down into a missing cell of the last row goes to the last item of that row.
- A held key repeats with the repeat events of the platform, limited to 8 moves per second. A held D-pad or stick repeats with the timing of the stick handler: the first repeat after 400 ms, then every 125 ms.
- On a page with a side menu, up and down move in the menu, and right or confirm enters the content. In the content, up and down move between rows, confirm changes the row, and left or back returns to the menu. In the menu, back closes the page.

Touch produces the same actions:

- A tap on a plate or a row puts the focus on it and confirms.
- A tap on a menu entry of a page with a side menu selects the entry and shows its content. The content is then open to a tap.
- A long press on a plate opens the options.
- A long press on a row of the settings puts the focus on it and does not confirm, so that a touch on a legend entry can run its other action.
- Each entry of the legend is a button: a tap runs its action.
- Start is a shortcut and has no legend entry. With touch, the settings of Atrio open from the home screen: from the options panel of an app, or from the Library plate.
- A drag scrolls the dock and the grid.

Rejected: the focus search of Compose. It picks the next element by geometry, so the order, the end-of-row rule and the feedback triggers are harder to control.

### State on disk

One class in `store` owns the SharedPreferences file `hub` and exposes each value as a flow.

| Key | Type | Default | Meaning |
|---|---|---|---|
| `pinned` | string | empty | Launch components of the Pinned Apps, in order, one per line |
| `hidden` | string set | empty | Launch components of the Hidden Apps |
| `backdrop` | string | `landscape` | `landscape` or `wallpaper` |
| `icon_pack` | string | empty | Package of the selected icon pack, empty for none |
| `sounds` | boolean | true | Interface sounds |
| `haptics` | boolean | true | Haptics |
| `opened:<component>` | long | absent | Last start of the app from the Hub, in epoch milliseconds |
| `setup_done` | boolean | false | The Hub tried to take the home role |

- The key of an app is its launch component, written as `package/class`.
- The logic is a set of pure functions on an immutable state value: pin, unpin, hide, unhide, move, remove, rename. JVM tests cover them. A thin adapter reads and writes the file, and an instrumented test covers it.
- The store removes the entries of a package only when the system reports that the package was removed. An app that is missing from the list for another reason keeps its level and its place: a disabled app, an app on a storage that is not ready, a list that is empty for a moment at boot. The app returns to them when it is back.
- An entry of a package that was removed while the Hub did not run stays in the store and is not shown.
- An update can rename the launch activity of an app. If a stored component is gone, its package is in the list, and the package has exactly one launchable activity, the entry moves to that activity. When that activity already has a level, the moved entry wins: an app has one level.
- A stored value of the wrong type counts as absent, and its default applies. A broken store must not stop the home screen.

Rejected: DataStore and Room. The data is a few dozen small values, and the platform API covers it.

### App list

- `apps` reads the activities that answer the launcher intent from `LauncherApps`, and listens to its callbacks for added, removed and changed packages.
- `LauncherApps` adds an entry for an app that has no such activity. `apps` drops those entries.
- `apps` joins the list with the levels from `store` and exposes three lists: Pinned Apps, Library and Hidden Apps. `apps` also drops the entries of the Atrio package, so a debug activity cannot put Atrio in a list.
- `apps` starts an app with `LauncherApps.startMainActivity` and writes the `opened` time to the store.
- On each callback, `apps` moves the entry of a renamed launch activity. On the callback for a removed package, it removes the entries of that package.
- `apps` tells its caller about each rename and each removal, and counts the changes of the app list in a revision number. The Hub uses them: an owner image follows a rename, the image of a removed app is deleted, and an icon on the screen is resolved again when the revision changes.
- The lists are sorted by name with the collation of the system language, so a name with an accent sits at its letter.

Rejected: an intent query through `PackageManager`. It gives no callback when the app list changes.

### Icons

The order of the sources is the order of the `app-icons` spec: owner image, monochrome layer, icon pack, silhouette.

- Each source gives an alpha mask of 128 x 128 px with 8-bit values. The Hub applies the colour when it draws the icon.
- The glyph is 34 dp on a 72 dp plate and 50 dp on a 108 dp plate.
- Monochrome layer: `AdaptiveIconDrawable.getMonochrome()`, cropped to its middle 72 of 108 parts, as the foreground layer is.
- Icon pack: the Hub finds packs by the intent actions `org.adw.launcher.THEMES` and `com.novalauncher.THEME`. The parser takes an `XmlPullParser` and maps a component to a drawable name. The Hub opens `appfilter.xml` from the assets of the pack, or from its `res/xml`.
- The selected pack applies only while it is installed. When it is not, the Hub acts as if the setting were empty, and the settings page shows none.
- Silhouette rule, on an array of pixels. It finds the glyph of an icon: the part that stands out from its plate or its background.
- The shape is the set of pixels with an alpha of 128 or more. The edge colour is the mean colour of the rim of the shape: each shape pixel at the border of the image or next to a pixel outside the shape.
- The distance of a pixel is its Euclidean distance in RGB from the edge colour. A threshold splits the shape pixels into near and far. The threshold comes from the method of Otsu on the distances, and is at least 40. When several thresholds split equally well, the rule takes the middle of them.
- When the far pixels are between 3 % and 60 % of the shape, the icon is a glyph on a plate. The mask is then the far pixels: 0 at the threshold minus 16, 255 at the threshold plus 16, linear between.
- In every other case the shape itself is the glyph, and the mask is the alpha of the image.
- An image that is not square keeps its aspect ratio and sits in the middle of the mask.
- Each source is first drawn at 384 x 384, and its rule runs there. The glyph box is the bounding box of the pixels that the mask lights at 128 or more. The Hub scales that box, with its aspect ratio, so that its longer side is 80 % of the mask, and puts it in the middle of the 128 x 128 mask.
- A glyph then has the same size from every source. An icon pack draws its glyph in less than half of its drawable (seen with Lawnicons), so its icons came out much smaller than the others. A source with no lit pixel gives no mask, and the next source applies. The scale is an area average. With Lawnicons, the glyph box is 45 % of the drawable before the rule (measured).
- The rule gives a readable mask for the seven apps on the device that ship no monochrome layer (checked on 2026-12-17). With a minimum of 24, the Gallery icon lost its sun and mountains.
- The rule turns a pack drawable, an app icon and an owner image into a mask. For an adaptive icon the input is the foreground layer, cropped to its middle 72 of 108 parts. For any other icon the input is the whole bitmap.
- Owner image: the system document picker returns the file. `icons` scales it so that its longer side is at most 512 px and writes it to `files/icons/<name>.png` in the private storage. The name is the first 16 hex digits of the SHA-256 of the component. The file itself is the record: `icons` sets and removes it. No storage permission is needed.
- When a source fails for an app, for example on a broken pack file, the resolver uses the next source.
- `icons` caches masks in memory, by component and source. It clears the cache when an owner image or the pack setting changes, and when the app list changes. A resolve that began before a clear does not write into the cache. There is no disk cache in this phase: no measurement shows a slow start.
- `icons` refuses an owner image that gives no mask, such as a fully transparent image, and stores nothing.

Rejected: a colour filter on the full colour icon. A full-bleed icon then becomes a filled square.

### Backdrop

- With the system wallpaper, the window shows the wallpaper and the Hub draws nothing behind the veil.
- With the built-in landscape, the window does not show the wallpaper, and a Compose canvas draws a triangle mesh. A live wallpaper then stops its own drawing.
- The mesh generator is a Kotlin port of the script in the approved mock: `rng`, `mix`, `ramp`, `poly` (with its stroke of 1.6 units), `ngon`, `cloud`, `pine`, `ridge` and `lowpoly`, with the `dusk` values and seed 21. The port keeps the order of the calls to the random function.
- The generator code of the mock sits between the comments `mesh:begin` and `mesh:end`. A Node script, `tools/mesh-reference.mjs`, takes that code and runs it with seed 21 and the `dusk` values. It replaces `poly` with a function that records the unrounded points, the fill and the opacity, and it needs no DOM.
- The script writes `app/src/test/resources/backdrop/mesh-seed21.txt`: one polygon per line, as its group (`static`, `cloud1` or `cloud2`), its fill, its opacity and its coordinates, separated by spaces. A JVM test reads the lines with plain string functions.
- The JVM test compares the Kotlin mesh, coloured with the `dusk` palette, with that file: the same polygons, in the same order, the same fill, and each coordinate within 0.001.
- A palette holds colours only: five sky stops, sun, cloud, light and dark of each of the three ridges, pine, Accent and Plate. The shapes do not change with the time of day.
- Each polygon of the mesh keeps how its colour comes from the palette: a place on the sky ramp, a ridge with its mix factor, or the sun, cloud or pine colour. A new palette then colours the same mesh again.
- The `dusk` palette is the one of the mock. The dawn, day and night palettes are new, and the owner approved them.
- A pure function maps the time to a palette. Night holds from 22:00 to 05:00. Night turns to dawn from 05:00 to 06:30, and dawn to day from 06:30 to 09:00. Day holds from 09:00 to 17:00. Day turns to dusk from 17:00 to 19:00, and dusk to night from 19:00 to 22:00. Between two palettes each colour changes linearly in RGB.
- The static layers (sky, sun, ridges, pines) are drawn once into a bitmap. The Hub draws them again when the palette changes, at most once a minute.
- The two cloud groups move as in the mock: from -520 to 2300 units, in 150 s and in 220 s, and the second starts 90 s into its loop. A timer moves them at 12 frames per second, only while the activity is resumed.

Rejected: a shader for the landscape. The mesh is easier to match to the approved mock, and a JVM test can check it.

### Veil, Accent and Plate colours

The veil belongs to `backdrop`. It is Ink (`#14132B`) with an alpha that changes down the screen. The colour tokens are in `docs/design/README.md`.

- Mock veil of the home screen, from the top: alpha 0.80 at 0 %, 0 at 30 % and at 40 %, 0.85 at 76 %, 0.95 at 100 %, linear between.
- Full veil of the Library and settings pages: alpha 0.84 everywhere.
- Over the built-in landscape the veil is the mock veil, with no change: the owner approved that look. A stronger veil made the scene dark and left a light stripe between the text areas.
- Each palette keeps the text readable under the mock veil. A JVM test checks each palette at the text rows of the home screen: clock 24 to 83 dp, readings 30 to 50 dp, date 93 to 116 dp, app name 216 to 248 dp, last-opened line 254 to 272 dp, legend 424 to 448 dp.
- In that test, Paper text over the veil over the brightest sky or ridge colour of the row reaches 4.5 to 1. The clock and the app name are large text and need 3 to 1. The sun and the clouds do not count: they are small, and the clouds move.
- Over the system wallpaper the Hub does not know the picture, so the veil gets stronger where text is. A pure function takes one Backdrop colour and a contrast ratio, and returns the alpha that gives Paper text that ratio over it. For 4.5 to 1 over white the result is 0.60.
- The text bands over the system wallpaper are: the top to 116 dp, and 210 dp to the bottom. In a band the alpha is the larger of the mock alpha and the needed alpha. Between the bands the alpha follows a smooth curve down to the mock alpha in the middle of the gap, with no flat step.
- The input colour for the system wallpaper is the brightest colour that the system reports, or white when it reports none. The Hub does not read the pixels of the wallpaper.

Accent and Plate:

- Landscape: the Accent and Plate fields of the palette.
- System wallpaper: `backdrop` reads `WallpaperManager.getWallpaperColors` and follows its change listener. The primary colour gives the Accent. The secondary colour, or the primary when there is none, gives the Plate.
- No colours from the system: the values of the mock, `#F7C98B` and `#5A4A8E`.
- Accent rule, in HSL: raise the lightness in steps of 2 points until the contrast against Ink is at least 4.5 to 1.
- Plate rule, in HSL: set the saturation to at most 45 % and the lightness to 42 %, then lower the lightness in steps of 2 points until Paper on it reaches 3 to 1.
- `design` declares a colour holder for its components. `backdrop` computes the two colours, and the activity gives them to the components.

### Design system

- `design` holds the sizes, colours and type scale of `docs/design/README.md` as constants in dp and sp, and the bundled Bricolage Grotesque font.
- Some sizes are only in the style sheet of `docs/design/mock.html`: gaps, offsets, shadow, grid. The design task adds them to the README and to the constants.
- The shared components are: plate, focus ring, legend, readings row, page layout with a side menu, option row, switch, list panel, message. Pages use them and add no size of their own.
- The option row takes an optional icon in front of its label.
- A switch that is off has an Ink raised track and a Paper knob at the left. A message has the look of the readings bar of the Overlay.
- `design` holds the line glyphs of the mock, and a battery glyph with a bolt for the charging state. It also holds the glyphs that the pages need and the mock does not have: a speaker, an eye with a line, a circle with an "i", two arrows, and a gear with teeth.
- A text style cannot make a line lower than the font. Pages draw the clock and the titles with the `Label` component, which sets the line box.
- Motion: a focus change animates the size, the colours and the ring of a plate, and the highlight of a row, over 120 ms with an ease-out curve. A held direction moves 8 times per second, so each change ends before the next. A page change fades over 150 ms. The dock and the grid scroll with an animation to keep the focus in view. The section "Motion" of `docs/design/README.md` has each value.
- `design` gives the motion helpers that pages use: `PageFade` for a page change, `KeepInView` for a row or a grid, and `dockFocusMargin` for the space of a plate in the dock.
- A gallery shows each component. It is an activity of the debug build only, declared in `app/src/debug/AndroidManifest.xml`. The debug build has a second activity there, `BackdropActivity`: it shows the Backdrop and the veil alone, with the extras `atrio.backdrop` (`landscape` or `wallpaper`), `atrio.veil` (`home` or `full`) and `atrio.time`, and the log tag `AtrioBackdrop`.

### Sound and haptics

- `feedback` makes four sounds when the Hub starts. The app ships no audio file.
- Format: 48000 Hz, mono, 16 bit. Peak level 0.5. Attack 4 ms, then an exponential decay with a time constant of one quarter of the length. The first and the last sample are 0. A sound with two notes gives half of its length to each note.

| Sound | Wave | Notes | Length |
|---|---|---|---|
| Focus move | sine | 1320 Hz | 45 ms |
| Confirm | triangle | 880 Hz, then 1320 Hz | 90 ms |
| Back | triangle | 660 Hz, then 440 Hz | 90 ms |
| Page open | sine | 660 Hz and 990 Hz together | 120 ms |

- The synthesis is a pure function. Unit tests check the length, the peak level and the silent ends.
- The Hub plays each sound from a static `AudioTrack` on the media stream. There is one focus sound per move, and the input limit of 8 moves per second also limits the sound.
- Haptics: the tick effect on a focus move and the click effect on confirm. The device supports both effects (measured, `docs/device/haptics.md`), so the Hub has no other vibration path.
- The synthesis scales each sound to the peak level, and both notes of a two-note sound share one phase, so the note change has no step.
- `feedback` takes the two switches as flows in its constructor.

### Root Helper client

- `root` has one entry point. A suspend function takes a command and a time limit. It returns the output with the exit code, or a failure: not available, busy, timeout, too long.
- The binder call is a function value, so a test can replace it.
- In this phase the client sends the command inline, as `[command, "1"]`. The vendor code uses the flag `"1"` when it waits for the output.
- The helper returns the first line of stdout and no exit code (measured). The client sends a wrapper: it runs the command in `o=$({ <command> } 2>&1)`, keeps `$?`, joins the lines of `o` with the character 0x1E, and prints the exit code, a `|` and the joined output with `printf '%s\n'`.
- The command sits on its own line inside the braces. The helper runs a command that holds a newline (measured), and an unquoted `#` in the command then ends at the end of that line.
- The wrapper prints with `printf`, not with `echo`: the `echo` of the helper shell reads backslash escapes and changes the output (measured).
- The reply is then one line. The client splits the lines again. Empty lines at the end of the output are lost, and a 0x1E byte in the output splits a line.
- A command with a shell syntax error breaks the wrapper: the reply has no `|`, and the client reports "not available". The commands of this phase are constants with tests.
- One call is in flight at a time. A request waits while the call in flight is inside its time limit. The wait counts against the time limit of the request.
- A call that passes its time limit stays in flight until the binder call returns. During that time, waiting and new requests fail at once with "busy". When the call returns, the client works again.
- After a timeout the client does not know if the helper ran the command. The command can also reach the helper just after the caller got its timeout.
- A caller that is cancelled never keeps the slot: later requests work.
- The client owns its coroutine scope, and no caller can cancel it. Its constructor takes a coroutine context for tests. A caller always gets its answer by its time limit, also when the binder call throws any exception.
- Time limits: 2 s for the probe, 5 s for the home role.
- The client refuses a wrapped command that is longer than 255 bytes (measured). The helper cuts a longer command and runs the cut part, so the client never sends one. The wrapper takes 75 bytes, and a command can be 180 bytes long.
- The probe runs `id -u` through the same path as every command and expects `0`. It runs before the first use in a process, and again after a failure.
- The measured behaviour of the helper is in `docs/device/root-helper.md`: identity, SELinux context, command length, lines returned, flags, and access to the private storage of Atrio.

Rejected for this phase: a script-file transport, where the client writes the command to a file and the helper runs the file. It removes the length limit, which only the Command Tiles of phase 2 need. Phase 2 adds it, with the file-access measurement of this phase.

Rejected: a new thread for each stuck call. It sends a second command to a helper that still runs the first one.

### Device readings

- The readings row is on the home screen and on the Library page, as in the renders. The readings run while one of these two pages is in front. The `Hub` exposes that state.
- Each value has a direct read from the app process (measured, section "Read paths" of `docs/device/device-facts.md`). The readings send no command to the Root Helper.
- Battery: a receiver for battery changes. The bolt shows only while the battery charges. A full battery on the charger, or a battery at the charge limit, shows no bolt.
- Fan mode and performance mode: the Hub reads the key from `Settings.System` and observes it with a `ContentObserver`.
- Temperature: the mean of the thermal zones whose type contains `cpu`, read from their files every 3 s. This is the rule of the vendor fan loop in `docs/device/handheld-settings.md`.
- `device` also gives a reader and an observer for any vendor setting. The activity uses them for the controller style.
- A value that the Hub cannot read is hidden at once, at the read that fails. The temperature is read every 3 s, so a value on the screen is a few seconds old. A value that comes from a receiver or an observer stays until its next event.
- The names of the vendor values live in `device`, and phase 2 reuses them: fan mode 0 Off, 1 Quiet, 4 Smart, 5 Sport, 6 Custom; performance mode 0 Standard, 1 Performance, 2 High Performance. Each name is a stable key, and a page turns it into text. An unknown value shows as its number.

Rejected: a poll of all four values every 3 s. Three of them have change events.

Rejected: reads through the Root Helper. The app process reads each value itself, so a root command adds risk and no gain.

### Home role

- At start, if `setup_done` is false, `setup` checks the home role. If Atrio does not hold it, `setup` runs `cmd role add-role-holder android.app.role.HOME sh.cappyt.atrio` through the Root Helper and checks again.
- After a failure of the Root Helper, `setup` checks the role once more: a command that timed out can still run.
- On failure the Hub shows a message that names the failure, and then the role request dialog of the system (`RoleManager.createRequestRoleIntent`). The owner confirms there with one tap, and no root is needed.
- `setup` then sets `setup_done`, also when the owner declines. The Hub does not ask again at the next start.
- `setup` has two entry points: one for the start, which does nothing when `setup_done` is true, and one that always runs the steps.
- The about section of the settings shows whether Atrio holds the home role, and has a row that calls the second entry point.

Rejected: an adb step as the only way to set the role. The owner decided that Atrio sets itself up with the Root Helper, and later phases give Atrio its permissions the same way.

Rejected: the system home settings page as the fallback. The role dialog needs fewer steps.

### Pages

Rules for each page:

- A page builds only on the shared components of `design` and on the members of `Hub`. Its sizes and places come from `docs/design/README.md` and from the style sheet of `docs/design/mock.html`.
- A page registers one action handler. A move returns "moved" when the focus changed and "silent" when it did not. A confirm that runs returns "confirmed". A panel or a mode that opens returns "opened", and one that closes returns "closed". An action with no effect on the page returns "not handled".
- The legend shows the actions that work in the current state of the page. Its texts in both languages are in the string file of the page.
- A list or a grid that is longer than its area scrolls, and keeps the item in focus in view.
- A vertical list or grid that holds more than it shows has a scroll thumb at its right side: 3 dp wide, Paper at 40 %, with round ends. Its length is the share of the items in view, and its place follows the scroll. The dock scrolls sideways and has no thumb.
- A vertical list fades to nothing over 24 dp at an edge where more rows exist, so no row is cut with a hard line.
- A text under a plate is narrower than its cell by 4 dp at each side, and ends with an ellipsis when it is longer.
- The scroll thumb is 3 dp to the right of the list or the grid, so the focus ring of a full-width row does not cover it.
- When the items change, the focus stays on the same item if it is still there, and moves to the nearest item if not.

Home screen, as in `docs/design/screens/1-home.png`:

- Clock and date at the top left. The clock reads the clock of the `Hub` on each time-tick broadcast of the system, and follows the 12 or 24 hour setting. The date uses the pattern weekday, day, month in the system language. The clock also reads again when the system time or the time zone changes. The date and the line under the app name are full Paper: the mock dims them, and dimmed text does not reach 4.5 to 1 over the day landscape.
- Readings row at the top right, from `readingsRow()`.
- The dock: the Pinned Apps, then the Library plate. A new home entry has the first Pinned App in focus, or the Library plate when there is none.
- Name of the plate in focus, and one line under it. For an app, the last-opened line: "Opened today", "Opened yesterday", "Opened N days ago" up to 30 days, "Opened on" with the date after that, and "Not opened yet". For the Library plate, the counts of the Library page. With no Pinned App, the line says: "Pin an app from the Library."
- Confirm starts the app in focus, or opens the Library from the Library plate. When the app does not start and is no longer installed, the page shows the message "This app is no longer installed". When the system refuses the start of an installed app, of the Device screen or of the app details page, the message is "This cannot be opened".
- The secondary action (Y) is the Device button. Until phase 2 it starts `com.rp.settings/com.ro.settings.activity.MainSettingsActivity`.
- Options (X) opens a list panel over the dock, in the style of the session card of `docs/design/screens/5-overlay.png`: the name of the app, then rows of 44 dp with an icon. Rows for an app: move, remove from the home screen (the row says "Remove from Home"), hide, app info, settings of Atrio. On the Library plate there is no panel: X opens the settings of Atrio, and the legend names it "Settings".
- In the panel, up and down move, confirm runs the row, and back closes the panel. "Remove from the home screen" returns the app to the Library. "App info" opens the app details page of the system.
- Move mode: left and right move the plate, confirm keeps the new place, back restores the old place. The plate slides to its new place with the focus timing. A tap on another plate moves the plate to that place.
- While the panel is open, the name and its line fade out. In move mode they stay: they name the plate that moves. In both states the other actions do nothing, except the home action: it closes the panel, or cancels the move. A tap outside the panel closes it.
- The panel rows have these glyphs: two arrows for move, a cross for remove, an eye with a line for hide, a circle with an "i" for app info, a gear for the settings of Atrio.
- The "Opened on" form shows day, month and year. Its Italian text is "Ultima apertura:" with the date.
- Legend: Open, Options, Device, Library. On the Library plate: Open, Settings, Device. With the panel open: Select, Close. In move mode: Move (with the key text "D-pad"), Keep, Cancel. The Move entry is a hint and takes no tap: a tap on a plate does the move.

Library page, as in `docs/design/screens/2-library.png`:

- Title, counts ("N apps, M hidden"), readings row, and a grid of six columns with the name under each plate.
- Confirm starts the app in focus. Options (X) pins it: the app becomes the last Pinned App. The secondary action (Y) hides it.
- When the app does not start, the Library shows the same two messages as the home screen: "This app is no longer installed" or "This cannot be opened".
- A long press on a plate puts the focus on it and does not start the app, so that a touch on a legend entry can pin or hide it.
- With no app in the Library, the page says: "Each app is on the home screen or hidden."
- Legend: Open, Pin to Home, Hide, Home, Back.

Settings page, in the layout of `docs/design/screens/4-device-page.png`: the title "Settings", a side menu of sections, and the content of the section in focus as a list of option rows. It is not the Device Page, which phase 2 adds.

| Section | Content |
|---|---|
| Backdrop | Two option rows: built-in landscape, system wallpaper. Confirm selects the row. The row of the Backdrop in use shows the value "In use" |
| Icons | One row for the icon pack: confirm goes to the next of none and each installed pack, and the value is the name of the pack or "None". Then one row for each app, with its icon, its name and the source of its icon as the value: confirm picks an image with the document picker of the system, and options removes the image |
| Sound and haptics | Two rows with a switch: interface sounds, haptics |
| Hidden Apps | One row for each Hidden App, with its icon and name: confirm returns the app to the Library, and the legend names the action "Show in Library". With no Hidden App, the text "No app is hidden" |
| About | Version. Root Helper: "Available" or "Not available", from the probe. Home app: "Atrio" or "Another app". While another app holds the role, confirm runs the home role steps again, with the message and the dialog when the steps need them. While Atrio holds it, the row has no action. Font: "Bricolage Grotesque, SIL Open Font License 1.1" |

- The icon sources have these names: your image, app icon, icon pack, silhouette.
- When the picked image cannot be read, the page shows the message "This image cannot be used".
- The menu glyphs are: a picture for Backdrop, a grid for Icons, a speaker for Sound and haptics, an eye with a line for Hidden Apps, and a circle with an "i" for About.
- Legend: in the menu, Open and Back. In the content, Change and Back, and Remove image on the row of an app with an owner image.

### Languages and privacy

- Text is in Android string resources: English by default, Italian in `values-it`.
- The "Avoid" words of the glossary are English. The Italian interface says "Sfondo" for Backdrop, "Libreria" for Library and "App nascoste" for Hidden Apps.
- The manifest removes the internet permission from the merged manifest, so a library cannot add it.
- A Gradle task, `checkNoInternetPermission`, reads the merged manifest of the debug and the release variant and fails when it requests the permission. The `check` task and both `assemble` tasks depend on it.

### Build

- Gradle wrapper and a version catalog. The scaffold task takes the current versions from the official documentation.
- `gradle.properties` turns the Gradle daemon off, limits the workers to 4 and the heap to 3 GB, and runs the Kotlin compiler in the Gradle process.
- The script `gw` is the only way to run Gradle. It sets `TMPDIR` and `java.io.tmpdir` to `.scratch/tmp`, and the Gradle user home to `.scratch/gradle-home`. `/tmp` is RAM on the workstation, and the sandbox of the agents cannot write `~/.gradle`.
- In a linked git worktree, `gw` uses the `.scratch` folder of the main checkout, so each worktree shares one Gradle home. `gw` holds a lock for each run, so one build runs at a time on the workstation. For a task that uses the device (a task with "connected" in its name), `gw` also holds the device lock of `tools/with-device`.
- `gw` sets `JAVA_HOME` to `/usr/lib/jvm/java-21-temurin-jdk` and `ANDROID_HOME` to `~/Android/Sdk` when they are not set. The `java` on the path is version 27.
- `gw` sets the Android user home to `.scratch/android-home`, because the agents cannot write `~/.android`. Both build types name `~/.android/debug.keystore` as their key.
- When the environment has a proxy (`HTTPS_PROXY`), `gw` passes its host, port and credentials to Gradle as system properties. Gradle does not read the proxy variables.
- The Android SDK is read-only for the agents. The build uses only installed components: platform 36 and build tools 36.0.0.
- There are two build types. `debug` is for tests and checks. `release` is not debuggable, is minified, and is signed with the debug key of the workstation. The owner uses the `release` build, because Compose is slow in a debuggable build.

### Checks

Each scenario of the specs gets one kind of evidence:

- A JVM unit test, for pure logic and for cases that the device cannot produce: a missing Root Helper, a helper that hangs, a renamed start activity.
- A device check over adb: install, start, `input keyevent`, `screencap`, `dumpsys`, `cmd role`, an instrumented test.
- An owner session, when a person must act: a press of the physical buttons, a look at the palettes. The main session runs it with the owner.
- "Not checked", with the reason. The scenarios with a live wallpaper are not checked unless the owner installs a live wallpaper app.

Instrumented tests and visual checks run on the debug build. Checks of the home role, the permissions, the frames and the memory run on the release build.

Visual check: the agent starts the debug build with `atrio.time` 19:00 and the landscape, and takes a screenshot. It measures in pixels the elements that the task names (1 dp is 2.306 px, tolerance 2 px) and compares the layout with the render. The main session looks at the screenshot before it accepts the task.

Frame check, on the `release` build: `dumpsys gfxinfo` over 20 focus moves, with the static system wallpaper and with the landscape. At most 5 % of the frames are janky. The limit reads the line "Janky frames" of `gfxinfo`: it counts a frame that misses its frame deadline, so the screen shows it late. The line "Janky frames (legacy)" is not the limit: it counts each frame that takes more than one refresh interval (8.3 ms at 120 Hz), also when the frame reaches the screen in time. Over that value with the landscape, the main session opens a new Backdrop task that lowers the cloud rate or the mesh detail.

## Risks / Trade-offs

- [The Root Helper refuses a call from Atrio] -> The first root task checks it before other tasks depend on it. Without the helper the owner confirms the home role in the system dialog. No other part of this phase needs the helper.
- [A wrong root command] -> In this phase every root command is a constant in the code, and no text from the owner reaches the helper. ADR 0001 accepts the wider risk of the later phases.
- [A helper call that never returns] -> Root requests fail with "busy", and the rest of the Hub works. A restart of the Hub clears the state.
- [A physical button sends an unexpected key code] -> The input task records the codes for each controller style and with the Punktfunk key filter on.
- [A live wallpaper under a transparent home window costs frames] -> Not measured in this phase: no live wallpaper app is on the device. The Hub has no control over the cost of a live wallpaper. The owner can select the landscape.
- [An icon pack uses a layout that the parser does not know] -> The resolver uses the next source for that app.
- [A silhouette of a full-bleed icon is an unreadable shape] -> The owner picks an image for that app.
- [The wallpaper gives no colours] -> The Hub uses the mock colours and the veil for a white Backdrop.
- [The Hub crashes at each start while it is the default home] -> Quickstep stays enabled, and the rollback command below gives it the home role over adb.
- [A static clock and dock can burn into the AMOLED panel] -> Not handled in this phase. See Open Questions.
- [The debug key differs on another workstation] -> The owner uninstalls Atrio before an install from that workstation. The home role then returns to another home app, and the app data is lost.

## Migration Plan

Install:

1. Build with `./gw :app:assembleRelease` and install with `adb install -r`.
2. Start the Hub once: `adb shell am start -n sh.cappyt.atrio/.HomeActivity`. It takes the home role.

Rollback:

- `adb shell cmd role add-role-holder android.app.role.HOME com.android.launcher3`. An uninstall alone can show a chooser, because ES-DE is also a home app.

## Open Questions

- Burn-in protection for the clock and the dock: decide after a week of use.
- A signing key for release builds: decide before a public release.
