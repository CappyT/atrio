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

The glyphs in the mock are placeholders. The app shows the real icon of each app.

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

## Colour

| Token | Value | Use |
|---|---|---|
| Ink | `#14132B` | Veil, panels, text on light plates |
| Ink raised | `#2C2A55` | Rows and controls inside a panel |
| Paper | `#FFF6E9` | Text, focused plate, selected option |
| Plate | `#5A4A8E` | App plate that is not in focus |
| Accent | `#F7C98B` in the mock | Focus ring, slider fill, active tile. Taken from the Backdrop |

Plate and Accent follow the Backdrop. Ink and Paper are fixed.

## Type

Bricolage Grotesque, variable, SIL Open Font License ([fonts/](fonts/)). Weights: 500 for secondary text, 600 for labels, 650 to 750 for values and titles, 700 for the clock. Titles and the clock use negative tracking (-0.02 to -0.035 em).

## Focus

- The gamepad drives the interface. One element has the focus at every moment.
- An app plate in focus inverts (Paper plate, Ink glyph), grows from 72 to 108 dp and gets an Accent ring 3.5 dp wide with a 4 dp gap.
- A panel row in focus gets an Accent ring, and its value turns to a Paper pill.
- Left and right change the value of a row. Up and down move between rows.
- A legend at the bottom right names the button for each action on the screen.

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

To make the PNG files again, open `mock.html#export=N` (N from 1 to 5) in a headless Chromium with a 1920 x 1080 window and take a screenshot.
