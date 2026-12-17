package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import sh.cappyt.atrio.design.ComponentColors
import sh.cappyt.atrio.design.Palette

const val BACKDROP_LANDSCAPE = "landscape"
const val BACKDROP_WALLPAPER = "wallpaper"

/**
 * What the landscape gives to the interface: the Accent and Plate of its palette, and its brightest colour under
 * the text bands. The defaults are the dusk values of the mock.
 */
data class LandscapeColors(
    val accent: Color = Palette.MockAccent,
    val plate: Color = Palette.MockPlate,
    val brightest: Color = Color(0xFFF7C98B),
)

/**
 * The Backdrop in use. [mode] is [BACKDROP_LANDSCAPE] or [BACKDROP_WALLPAPER], [system] the colours of the system
 * wallpaper, and [landscape] the colours of the landscape at the current time.
 */
class BackdropState(
    mode: Flow<String>,
    system: Flow<SystemColors?>,
    landscape: Flow<LandscapeColors> = flowOf(LandscapeColors()),
) {
    /** True when the window shows the system wallpaper, false when the Hub draws the landscape. */
    val showsWallpaper: Flow<Boolean> = mode.map { it == BACKDROP_WALLPAPER }.distinctUntilChanged()

    val colors: Flow<ComponentColors> = combine(showsWallpaper, system, landscape) { wallpaper, fromSystem, fromLandscape ->
        if (wallpaper) componentColors(fromSystem) else ComponentColors(fromLandscape.accent, fromLandscape.plate)
    }.distinctUntilChanged()

    /** The brightest colour of the Backdrop: the input of [HomeVeil]. */
    val veilInput: Flow<Color> = combine(showsWallpaper, system, landscape) { wallpaper, fromSystem, fromLandscape ->
        if (wallpaper) veilInput(fromSystem) else fromLandscape.brightest
    }.distinctUntilChanged()
}
