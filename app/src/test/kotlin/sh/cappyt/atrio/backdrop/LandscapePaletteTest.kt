package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.design.Palette

class LandscapePaletteTest {
    private val named = mapOf("dawn" to Dawn, "day" to Day, "dusk" to Dusk, "night" to Night)

    private fun at(hour: Int, minute: Int = 0) = paletteAt(LocalTime.of(hour, minute))

    private fun scene(palette: LandscapePalette) =
        palette.sky + palette.sun + palette.cloud + palette.pine + palette.ridges.flatMap { listOf(it.light, it.dark) }

    private fun colors(palette: LandscapePalette) = scene(palette) + palette.accent + palette.plate

    private fun channels(color: Color) = listOf(color.red, color.green, color.blue)

    @Test
    fun eachTimeOfDayHoldsItsPalette() {
        assertEquals(Night, at(3))
        assertEquals(Dawn, at(6, 30))
        assertEquals(Day, at(12))
        assertEquals(Dusk, at(19))
        assertEquals(Night, at(23))
        assertEquals(Night, at(0))
        assertEquals(Night, at(5))
        assertEquals(Day, at(9))
        assertEquals(Day, at(17))
        assertEquals(Night, at(22))
    }

    @Test
    fun halfPastEightInTheEveningIsHalfwayFromDuskToNight() {
        val expected = colors(Dusk).zip(colors(Night)) { dusk, night -> mix(dusk, night, 0.5) }
        assertEquals(expected, colors(at(20, 30)))
    }

    @Test
    fun betweenTwoTimesOfDayEachColourIsBetweenTheirValues() {
        val dusk = colors(Dusk).flatMap(::channels)
        val night = colors(Night).flatMap(::channels)
        colors(at(21)).flatMap(::channels).forEachIndexed { index, value ->
            assertTrue(value in minOf(dusk[index], night[index])..maxOf(dusk[index], night[index]), "channel $index")
        }
        assertTrue(at(21) != Dusk && at(21) != Night)
    }

    @Test
    fun paletteHasEveryColour() {
        for ((name, palette) in named) {
            assertEquals(5, palette.sky.size, name)
            assertEquals(3, palette.ridges.size, name)
        }
    }

    @Test
    fun accentAndPlateOfEachPaletteMeetTheContrastRules() {
        for ((name, palette) in named) {
            assertTrue(contrast(palette.accent, Palette.Ink) >= TEXT_CONTRAST, "accent of $name")
            assertEquals(palette.accent, accentFrom(palette.accent), "accent of $name")
            assertTrue(contrast(Palette.Paper, palette.plate) >= PLATE_CONTRAST, "plate of $name")
        }
    }

    @Test
    fun accentAndPlateMeetTheContrastRulesAtEveryMinute() {
        for (minute in 0 until 24 * 60) {
            val palette = paletteAt(LocalTime.ofSecondOfDay(minute * 60L))
            assertTrue(contrast(palette.accent, Palette.Ink) >= TEXT_CONTRAST, "accent at minute $minute")
            assertTrue(contrast(Palette.Paper, palette.plate) >= PLATE_CONTRAST, "plate at minute $minute")
        }
    }

    @Test
    fun duskGivesTheMockColoursToTheInterface() {
        assertEquals(Palette.MockAccent, Dusk.colors.accent)
        assertEquals(Palette.MockPlate, Dusk.colors.plate)
        assertEquals(Dusk.sun, Dusk.colors.brightest)
    }

    @Test
    fun brightestColourIsTheOneWithTheMostLuminance() {
        for ((name, palette) in named) {
            assertEquals(scene(palette).maxOf(::luminance), luminance(palette.colors.brightest), name)
        }
    }

    // The night is for an AMOLED screen in a dark room: the sky and the ridges stay near black.
    @Test
    fun nightIsDark() {
        for (color in Night.sky + Night.ridges.flatMap { listOf(it.light, it.dark) } + Night.pine) {
            assertTrue(luminance(color) <= 0.02, "$color")
        }
    }

    @Test
    fun paletteFlowStartsWithThePaletteOfTheClock() = runTest {
        assertEquals(Day, landscapePalettes { LocalDateTime.of(2026, 1, 1, 12, 0, 30) }.first())
        assertEquals(Dusk.colors, landscapeColors(landscapePalettes { LocalDateTime.of(2026, 1, 1, 19, 0) }).first())
    }
}
