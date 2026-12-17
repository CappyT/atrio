package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.design.ComponentColors
import sh.cappyt.atrio.design.Palette

class BackdropColorsTest {
    private val red = Color(0xFFFF0000)
    private val darkBlue = Color(0xFF10206A)
    private val inputs = listOf(
        Color.White, Color.Black, red, darkBlue,
        Color(0xFF00FF00), Color(0xFF0000FF), Color(0xFFFFFF00), Color(0xFF808080), Palette.Ink, Palette.MockAccent, Palette.MockPlate,
    )

    private fun channels(color: Color) = listOf(color.red, color.green, color.blue)

    @Test
    fun accentReachesTheTextContrastOnInk() {
        for (input in inputs) {
            assertTrue(contrast(accentFrom(input), Palette.Ink) >= TEXT_CONTRAST, "$input")
        }
    }

    @Test
    fun paperReachesThePlateContrastOnThePlate() {
        for (input in inputs) {
            assertTrue(contrast(Palette.Paper, plateFrom(input)) >= PLATE_CONTRAST, "$input")
        }
    }

    @Test
    fun accentKeepsAColourThatIsLightEnough() {
        assertEquals(Palette.MockAccent, accentFrom(Palette.MockAccent))
        assertEquals(Color.White, accentFrom(Color.White))
    }

    @Test
    fun accentKeepsTheHueAndRaisesTheLightnessInSteps() {
        // Dark blue is hsl(229, 74 %, 24 %): the rule only raises the lightness.
        val accent = accentFrom(darkBlue)
        assertTrue(accent.blue > accent.green && accent.green > accent.red, "$accent")
        assertTrue(channels(accent).zip(channels(darkBlue)).all { (after, before) -> after > before })
        // One step less is too dark.
        val high = channels(accent).max()
        val low = channels(accent).min()
        val lightness = (high + low) / 2
        val saturation = (high - low) / (1 - kotlin.math.abs(2 * lightness - 1))
        assertTrue(contrast(Color.hsl(229.3f, saturation, lightness - 0.02f), Palette.Ink) < TEXT_CONTRAST)
    }

    @Test
    fun plateIsMutedAndAtMostFortyTwoPercentLight() {
        for (input in inputs) {
            // A colour keeps 8 bits for each channel: the bounds get one step of slack.
            val plate = channels(plateFrom(input))
            val lightness = (plate.max() + plate.min()) / 2
            assertTrue(lightness <= 0.42f + 1f / 255, "$input")
            val chroma = plate.max() - plate.min()
            assertTrue(chroma <= 0.45f * (1 - kotlin.math.abs(2 * lightness - 1)) + 2f / 255, "$input")
        }
        // Grey has no saturation to cap: the plate of white is a grey of 42 % or less.
        val grey = channels(plateFrom(Color.White))
        assertEquals(grey.max(), grey.min(), 1f / 255)
        // Red keeps its hue.
        val fromRed = plateFrom(red)
        assertTrue(fromRed.red > fromRed.green && fromRed.green == fromRed.blue)
    }

    @Test
    fun noSystemColoursGiveTheMockValues() {
        assertEquals(ComponentColors(Color(0xFFF7C98B), Color(0xFF5A4A8E)), componentColors(null))
        assertEquals(Color.White, veilInput(null))
    }

    @Test
    fun primaryGivesTheAccentAndSecondaryThePlate() {
        val both = componentColors(SystemColors(red, darkBlue, red))
        assertEquals(ComponentColors(accentFrom(red), plateFrom(darkBlue)), both)
        val one = componentColors(SystemColors(red, null, red))
        assertEquals(ComponentColors(accentFrom(red), plateFrom(red)), one)
    }

    @Test
    fun landscapeModeUsesTheLandscapeColours() = runTest {
        val state = BackdropState(flowOf(BACKDROP_LANDSCAPE), flowOf(SystemColors(red, null, Color.White)))
        assertEquals(false, state.showsWallpaper.first())
        assertEquals(ComponentColors(Color(0xFFF7C98B), Color(0xFF5A4A8E)), state.colors.first())
        assertEquals(Color(0xFFF7C98B), state.veilInput.first())
    }

    @Test
    fun wallpaperModeUsesTheSystemColours() = runTest {
        val system = MutableStateFlow<SystemColors?>(SystemColors(red, darkBlue, Color(0xFFEEDDCC)))
        val state = BackdropState(flowOf(BACKDROP_WALLPAPER), system)
        assertEquals(true, state.showsWallpaper.first())
        assertEquals(ComponentColors(accentFrom(red), plateFrom(darkBlue)), state.colors.first())
        assertEquals(Color(0xFFEEDDCC), state.veilInput.first())
        system.value = null
        assertEquals(ComponentColors(), state.colors.first())
        assertEquals(Color.White, state.veilInput.first())
    }

    @Test
    fun printsTheValuesOfTheReport() {
        println("veil alpha over white ${veilAlphaFor(Color.White)}, over dusk sky ${veilAlphaFor(Color(0xFFF7C98B))}")
    }
}
