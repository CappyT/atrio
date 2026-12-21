# Design reference

The owner approved this design on 2026-12-17. It is the reference for every screen of Atrio.

- [mock.html](mock.html): the five screens as live HTML. Inside a screen, 1 CSS px is 1 dp.
- [screens/](screens/): the same screens at 1920 x 1080, the native size of the panel.

| Screen | Render |
|---|---|
| Home | [1-home.png](screens/1-home.png) |
| Library | [2-library.png](screens/2-library.png) |
| Device Panel | [3-device-panel.png](screens/3-device-panel.png) |
| Device Page | [4-device-page.png](screens/4-device-page.png) |
| Overlay | [5-overlay.png](screens/5-overlay.png) |
| Performance bar, picked | [6-performance-bar-1.png](screens/6-performance-bar-1.png) |
| Performance bar, not picked | [6-performance-bar-2.png](screens/6-performance-bar-2.png), [6-performance-bar-3.png](screens/6-performance-bar-3.png) |
| Profile editor in the Overlay, picked | [7-profile-1.png](screens/7-profile-1.png) |
| Profile editor in the Overlay, not picked | [7-profile-2.png](screens/7-profile-2.png) |
| Device Page, App profiles | [7-profile-3.png](screens/7-profile-3.png), [7-profile-4.png](screens/7-profile-4.png) |
| Session panel with a profile | [7-profile-5.png](screens/7-profile-5.png) |

The glyphs in the mock are placeholders. The app shows the real icon of each app.

Twelve glyphs and the record mark are not in the other screens of the mock. The glyphs have its line style: a box of 24 units, a stroke of 1.9 units, round caps and joins.

| Glyph | Shape | Use |
|---|---|---|
| `Speaker` | A speaker with two sound waves | Menu of the settings: Sound and haptics |
| `Hidden` | An eye with a line through it | Menu of the settings: Hidden Apps. Options panel: hide |
| `Info` | A circle with an "i" | Menu of the settings: About. Options panel: app info |
| `Move` | Two arrows, one to the left and one to the right | Options panel: move |
| `Cog` | A gear with eight teeth | Options panel: settings of Atrio |
| `Power` | A circle that is open at the top, with a vertical line through the opening | Glyph of a Command Tile |
| `Network` | A globe: a circle with a horizontal line and a vertical ellipse | Glyph of a Command Tile |
| `Rocket` | A rocket that points up and to the right, with one round window and two fins | Glyph of a Command Tile |
| `Memory` | A memory stick: a rounded rectangle of 18 x 10 units, three short ticks inside, three feet below | Performance bar: memory in use |
| `Bars` | Three vertical bars of 6, 11 and 16 units on one base line | Device Panel: tile of the performance bar |
| `Sliders` | Three horizontal lines, each with a round knob of radius 2.5 units, at x = 16, 8 and 11 | Edit profile, App profile, the Device Page section App profiles |
| `Camera` | A camera body with a round lens and a small bump on top | Session panel: screenshot |
| Record mark | A filled circle of 8 dp in Record, not a line glyph | Performance bar and session panel: recording |

## Direction: Diorama

The Backdrop fills the screen and gives the style. The interface is neutral, so it works over a low-poly scene, a pixel-art scene or a system live wallpaper.

- A veil keeps text readable over any Backdrop: dark at the top (behind clock and status) and darker at the bottom (behind the dock and the legend). Library and Device Page use a full veil.
- The mock shows the veil over a dark Backdrop. Over a bright Backdrop the veil gets stronger, until text has a contrast of 4.5 to 1.
- Surfaces are flat and opaque. No blur: the system live wallpaper is a different window, and blur behind a window is not a dependable feature.
- Shadows are hard and offset down, with no blur radius. This matches the flat shading of the Backdrop.
- The accent colour comes from the Backdrop. The other colours do not change.

## Scale

Design in dp, never in pixels. The screen is 832 x 468 dp (density 369 dpi). A first mock that was sized in pixels gave 11 sp text and 26 dp controls, and the owner rejected it.

| Element | Size |
|---|---|
| Smallest text (legend, grid labels, readouts) | 14 sp |
| Body text, row labels, values, menu items | 16 sp |
| Date | 18 sp |
| Panel title | 22 sp |
| Page section title, focused app name | 28 to 32 sp |
| Page title | 40 sp |
| Clock | 68 sp |
| Menu item height | 44 dp |
| Segmented control, option row | 48 to 52 dp |
| Panel value row | 52 dp |
| Panel slider row | 60 dp |
| Panel tile | 62 dp high |
| App plate | 72 dp, radius 16 dp |
| Focused app plate | 108 dp, radius 24 dp |
| Button glyph in the legend | 24 dp |
| Screen margins | 36 dp left and right, 24 dp top, 20 dp bottom |
| Device Panel | 348 dp wide, 12 dp from the screen edges, radius 22 dp |

## Layout

Sizes that the style sheet of the mock gives. Positions are from the screen edges.

### Home

| Element | Size |
|---|---|
| Clock | 36 dp from the left, 24 dp from the top, line height 0.86 |
| Date | 11 dp under the clock, full Paper. The mock dims it to 0.9, and dimmed text does not reach 4.5 to 1 over the day landscape |
| Readings row | 36 dp from the right, 30 dp from the top |
| Reading | Glyph 20 dp, 6 dp to its text, 22 dp between readings |
| Name of the app in focus | 36 dp from the left, its bottom 198 dp from the bottom, line height 1 |
| Line under the name | 6 dp under the name, 16 sp, full Paper. The mock dims it to 0.85 |
| Dock | 36 dp from the left, its bottom 62 dp from the bottom, 14 dp between plates, plates aligned at the bottom |
| Focused plate in the dock | 8 dp more space at the left, the right and the bottom |
| Glyph on a plate | 34 dp on a 72 dp plate, 50 dp on a 108 dp plate |
| Glyph stroke | 1.9 units on a grid of 24 units, round caps and joins |

### Legend

| Element | Size |
|---|---|
| Legend | 36 dp from the right, 20 dp from the bottom, 24 dp high |
| Entry | 20 dp between entries, 7 dp from the button glyph to the label |
| Button glyph | 24 dp high, at least 24 dp wide, 5 dp padding at each side, radius 12 dp, Paper with Ink text, 13 sp, weight 800 |
| Face button (A, B, X, Y) and Start | The button glyph. The cap of Start grows with its text |
| Shoulder button (L1, R1) | A bumper cap: 24 dp high, at least 34 dp wide, corners of 7 dp, outer top corner of 12 dp (top left for L1, top right for R1), text in the centre |

### Library

| Element | Size |
|---|---|
| Page title | 36 dp from the left, 24 dp from the top, line height 1 |
| Counts | 8 dp under the title, 16 sp, opacity 0.85 |
| Grid | 36 dp from the left and the right, 122 dp from the top, 6 equal columns, 22 dp between rows |
| Cell | Plate of 72 dp centred in the column, 8 dp to the label, label line of 18 dp |
| Label width | The column less 4 dp at each side. A longer name ends with an ellipsis, so two long names in one row stay 8 dp apart |
| Label | Opacity 0.88, and 1 for the cell in focus |
| Focused cell | The plate stays at 72 dp, inverts and gets the ring |

### Page with a side menu

| Element | Size |
|---|---|
| Menu | 36 dp from the left, 24 dp from the top, 196 dp wide |
| Menu title | Line of 34 dp, 12 dp to the first item |
| Menu item | 44 dp high, 12 dp padding at each side, radius 12 dp, glyph 20 dp, 10 dp to the label |
| Menu item state | Opacity 0.8. The selected item is Paper with Ink text, opacity 1 |
| Content | 256 dp from the left, 36 dp from the right, 28 dp from the top, 12 dp between blocks |
| Content head | 34 dp high, title and reading on one baseline, reading at opacity 0.88 |
| Segmented control | 48 dp high, radius 14 dp, 4 dp padding, 2 dp between options, option radius 11 dp, Ink raised |
| Segmented option | 16 sp, weight 650, opacity 0.82. The selected option is Paper with Ink text |
| Card | Ink at 0.85, radius 18 dp, padding 12 dp top, 16 dp sides, 8 dp bottom, label of 14 sp at opacity 0.82, 2 dp from the label to the content |
| Control that takes no change | Opacity 0.5 for the whole control |
| Value row with a glyph | The glyph of 20 dp before the value text, 8 dp between them |
| Option rows | Two equal columns, 12 dp between them |
| Option row | 52 dp high, Ink at 0.85, radius 14 dp, padding 14 dp left and 10 dp right |
| Icon of an option row | 24 dp, in Paper, 10 dp to the label |
| Switch | 46 x 28 dp, Accent track, Ink knob of 20 dp, 4 dp from the track edge |
| Small segmented control | 36 dp high, radius 10 dp, 3 dp padding, option radius 8 dp, 12 dp padding at each side, 15 sp, weight 650 |
| Colour row | An option row with its label at the left and the colour dots at the right: each dot 24 dp, 10 dp between dots |
| Selected colour | A ring of 2 dp in Paper around the dot, 3 dp from it |

### Device Panel

| Element | Size |
|---|---|
| Panel | Ink at 0.96, padding 14 dp top and bottom, 18 dp sides, 9 dp between rows |
| Header | 30 dp high, title and readings on one baseline, readings of 14 sp at opacity 0.82 |
| Value row and slider row | Ink raised, radius 14 dp |
| Value row | Padding 14 dp left and 8 dp right |
| Value | 36 dp high, radius 10 dp, 10 dp padding at each side, weight 700, arrows of 16 dp at opacity 0.7, 8 dp gaps |
| Slider row | Padding 9 dp top, 14 dp sides, track 11 dp under the label line |
| Slider with a colour track | The track shows a row of colours from its start to its end, at full opacity, with no fill. The thumb keeps its size and its colour |
| Slider | Track 8 dp high in Ink, fill in Accent, Paper thumb of 22 dp |
| Tiles | 5 equal columns, 8 dp between them, radius 14 dp, glyph 22 dp, 4 dp to the label, label of 14 sp, weight 650, line of 16 dp |
| Tile label | 2 dp from each side of the tile, so a name of seven letters fits. A longer name ends with an ellipsis |
| Active tile | Accent with Ink content |
| Tile that runs | In place of the glyph, a ring of 22 dp: a stroke of 2 dp, three quarters of a circle, in the colour of the content, one turn in 900 ms |
| Footer | At the bottom of the panel, 14 sp, opacity 0.9 |

### Overlay

| Element | Size |
|---|---|
| Performance bar | 14 dp from the left and the top, 28 dp high, Ink at 0.92, radius 14 dp, 12 dp padding at each side |
| Reading in the bar | 15 sp, weight 650, glyph 16 dp, 4 dp to its text, 13 dp between readings. Order: frame rate, CPU load, memory in use, temperature, power, clock. Frame rate and clock have no glyph |
| Record mark in the bar | First in the bar, 6 dp to the time of the recording, 13 dp to the frame rate |
| List panel | 14 dp from the left and the bottom, 264 dp wide, Ink at 0.96, radius 20 dp, padding 16 dp |
| List panel title | 24 sp, weight 750, line height 1 |
| List panel subtitle | 14 sp, weight 500, opacity 0.85, 6 dp under the title, 10 dp to the first row |
| List panel row | 44 dp high, 12 dp padding at each side, radius 12 dp, glyph 20 dp, 10 dp to the label. The row in focus is Paper with Ink content |
| Veil over a game | `#0A0A14` at 0.65 |
| Profile editor (variant A) | In place of the list panel: 14 dp from the left and the bottom, from 14 dp under the performance bar, 348 dp wide, Ink at 0.96, radius 20 dp, padding 16 dp |
| Profile editor header | Title 24 sp weight 750, the label "Profilo app" at the right, 14 sp, opacity 0.85 |
| Profile editor row | 52 dp high, the label at the left, the value with its arrows at the right, as a Device Panel row. A value of "Non cambiare" at opacity 0.7 |
| Profile editor slider row | 60 dp high, the label and the value on one line, the slider under them |
| Profile editor action row | 44 dp high, as a list panel row |
| Profile editor list | It scrolls, with `listFade` and `scrollThumb` |
| Profile editor footer | The legend of `Confirm` and `Back`, as in the Device Panel |

### Lists that scroll

A list or a grid that holds more than it shows uses these helpers of `design`.

| Element | Size |
|---|---|
| Scroll thumb (`scrollThumb`) | 3 dp wide, Paper at 0.40, round ends, 3 dp right of the list. Its track is the height of the list inside the content padding |
| Thumb length and place | The length is the share of the content in view. The place follows the scroll |
| List fade (`listFade`) | 24 dp at an edge where more rows exist, from nothing at the edge to the full row. It grows with the first 24 dp of the scroll |
| Row in focus (`KeepInView` with a margin) | At least 24 dp from an edge of the list, so the fade never covers it. At the first and the last row the list has no fade |
| Library grid | Content padding of 24 dp at the top and the bottom. It holds the fade, and the two rows keep their place |

### Shadows

The shadow colour is `#0C0B20`.

| Element | Offset | Opacity |
|---|---|---|
| App plate | 5 dp down | 0.70 |
| Device Panel | 4 dp left, 6 dp down | 0.45 |
| List panel | 4 dp right, 6 dp down | 0.45 |
| Slider thumb | 3 dp down | 0.60 |

### Focus ring

| Element | Width | Gap | Radius of the outer edge |
|---|---|---|---|
| App plate | 3.5 dp | 4 dp | Plate radius plus 7.5 dp |
| Row | 3 dp | 2 dp | Row radius plus 5 dp |

The ring takes no space in the layout.

## Colour

| Token | Value | Use |
|---|---|---|
| Ink | `#14132B` | Veil, panels, text on light plates |
| Ink raised | `#2C2A55` | Rows and controls inside a panel |
| Paper | `#FFF6E9` | Text, focused plate, selected option |
| Plate | `#5A4A8E` | App plate that is not in focus |
| Accent | `#F7C98B` in the mock | Focus ring, slider fill, active tile. Taken from the Backdrop |
| Record | `#FF5A5F` | Record mark |

Plate and Accent follow the Backdrop. Ink, Paper and Record are fixed.

## Type

Bricolage Grotesque, variable, SIL Open Font License ([fonts/](fonts/)). Weights: 500 for secondary text, 600 for labels, 650 to 750 for values and titles, 700 for the clock. Titles and the clock use negative tracking (-0.02 to -0.035 em).

The font has an optical size axis from 12 to 96. Each text sets it to its own size in sp. The file alone gives weight 800 and optical size 96.

| Text | Size | Weight | Tracking |
|---|---|---|---|
| Clock | 68 sp | 700 | -0.035 em |
| Page title | 40 sp | 750 | -0.025 em |
| Name of the app in focus | 32 sp | 750 | -0.02 em |
| Menu title, content title | 28 sp | 750 | -0.02 em |
| List panel title | 24 sp | 750 | -0.02 em |
| Panel title | 22 sp | 750 | -0.02 em |
| Date | 18 sp | 500 | 0 |
| Line under a title | 16 sp | 500 | 0 |
| Readings, row labels, menu items | 16 sp | 600 | 0 |
| Row value | 16 sp | 700 | 0 |
| Legend, grid labels | 14 sp | 600 | 0 |

## Focus

- The gamepad drives the interface. One element has the focus at every moment.
- An app plate in focus inverts (Paper plate, Ink glyph), grows from 72 to 108 dp and gets an Accent ring 3.5 dp wide with a 4 dp gap.
- A panel row in focus gets an Accent ring, and its value turns to a Paper pill.
- Left and right change the value of a row. Up and down move between rows.
- A legend at the bottom right names the button for each action on the screen.

## Motion

The mock is static. A change of focus, of a switch or of the scroll position takes 120 ms: a held direction moves 8 times per second, so each change ends before the next. The setting of the system that removes animations removes these too.

| Change | What moves | Time | Curve |
|---|---|---|---|
| Focus on a plate | Plate and glyph colours. The ring fades in and moves from the edge of the plate to its gap | 120 ms | Ease-out, `cubic-bezier(0, 0, 0.2, 1)` |
| Focus on a plate of the dock | Also the size, the radius, the glyph size and the space around the plate. The dock keeps its bottom line | 120 ms | Ease-out |
| Focus on a grid cell | Also the opacity of the label | 120 ms | Ease-out |
| Focus on an option row | The ring, as on a plate. The pill of the value and the colour of its text | 120 ms | Ease-out |
| Menu item, list panel row | The Paper highlight fades, the content changes colour | 120 ms | Ease-out |
| Switch | The knob moves, the track and the knob change colour | 120 ms | Ease-out |
| Scroll to the focus | The dock, the grid or the list moves until the item in focus is inside its padding | 120 ms | Ease-out |
| Move mode | The plate and the plate that gives it its place slide to their new places. The plate that moves is on top | 120 ms | Ease-out |
| Page change | The old page fades out while the new page fades in | 150 ms | Linear |

A component shows its first state with no animation.

## Icons

Atrio shows one-colour icons. It takes the icon from the first source that has one:

1. An image that the owner picked for the app.
2. The monochrome layer of the app's adaptive icon.
3. An installed icon pack. Lawnicons is the suggested pack.
4. A silhouette that Atrio makes from the colour icon.

## Backdrop

- The system wallpaper shows behind Atrio. A live wallpaper app, such as Wallpaper Engine for Android, needs no code in Atrio.
- Atrio also has its own Backdrops: low-poly or pixel-art, with neutral subjects. A game can be a reference for a scene, never a copy.
- The first built-in Backdrop is the low-poly landscape of the mock. It follows the real time of day: dawn, day, dusk, night.

## Sound and haptics

A small set of original, synthesized sounds (focus move, confirm, back, panel open) and a short vibration on focus and confirm. Each has its own switch.

## Renders

To make the PNG files again, open `mock.html#export=N` (N from 1 to 13) in a headless Chromium with a 1920 x 1080 window and take a screenshot.
