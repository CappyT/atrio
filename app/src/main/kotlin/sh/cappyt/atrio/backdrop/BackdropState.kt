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

/** What the landscape gives to the interface: the Accent and Plate of its palette. The defaults are the dusk values of the mock. */
data class LandscapeColors(val accent: Color = Palette.MockAccent, val plate: Color = Palette.MockPlate)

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

    /** The argument of [HomeVeil]: null over the landscape, the brightest colour of the system wallpaper over it. */
    val veilInput: Flow<Color?> = combine(showsWallpaper, system) { wallpaper, fromSystem ->
        if (wallpaper) veilInput(fromSystem) else null
    }.distinctUntilChanged()
}
