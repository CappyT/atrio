package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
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

    /** A text row of the home screen, in dp from the top of a screen of 832 x 468 dp, with the contrast that its text needs. */
    private class TextRow(val name: String, val top: Int, val bottom: Int, val ratio: Double)

    private val rows = listOf(
        TextRow("clock", 24, 83, LARGE_TEXT_CONTRAST),
        TextRow("readings", 30, 50, TEXT_CONTRAST),
        TextRow("date", 93, 116, TEXT_CONTRAST),
        TextRow("app name", 216, 248, LARGE_TEXT_CONTRAST),
        TextRow("last-opened line", 254, 272, TEXT_CONTRAST),
        TextRow("legend", 424, 448, TEXT_CONTRAST),
    )

    private val unitsPerDp = MESH_WIDTH / 832

    /** The sky and ridge tints of the polygons that cross each row. The sun, the clouds and the pines do not count. */
    private val tints = rows.associateWith { row ->
        landscapeMesh().filter { it.tint is Tint.Sky || it.tint is Tint.Ridge }.filter { polygon ->
            val ys = polygon.points.filterIndexed { index, _ -> index % 2 == 1 }
            ys.max() >= row.top * unitsPerDp && ys.min() <= row.bottom * unitsPerDp
        }.map { it.tint }.distinct()
    }

    /** The lowest contrast of Paper text in [row]: over the mock veil at each dp, over the brightest colour of the row. */
    private fun contrastIn(row: TextRow, palette: LandscapePalette): Double {
        val brightest = tints.getValue(row).map(palette::fill).maxBy(::luminance)
        return (row.top..row.bottom).minOf { contrast(Palette.Paper, veiled(brightest, mockVeilAlpha(it / 468f))) }
    }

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
    }

    @Test
    fun everyTextRowHasASkyOrRidgeColour() {
        for (row in rows) assertTrue(tints.getValue(row).isNotEmpty(), row.name)
    }

    @Test
    fun textIsReadableAtEachTextRowUnderTheMockVeil() {
        for ((name, palette) in named) {
            for (row in rows) {
                val lowest = contrastIn(row, palette)
                assertTrue(lowest >= row.ratio, "$name, ${row.name}: $lowest")
            }
        }
    }

    @Test
    fun textIsReadableAtEachTextRowAtEveryMinute() {
        for (minute in 0 until 24 * 60) {
            val palette = paletteAt(LocalTime.ofSecondOfDay(minute * 60L))
            for (row in rows) {
                val lowest = contrastIn(row, palette)
                assertTrue(lowest >= row.ratio, "minute $minute, ${row.name}: $lowest")
            }
        }
    }

    @Test
    fun printsTheLowestContrastOfEachPalette() {
        for ((name, palette) in named) {
            println("$name: " + rows.joinToString { "${it.name} %.2f".format(Locale.ROOT, contrastIn(it, palette)) })
        }
        val day = (0 until 24 * 60).map { paletteAt(LocalTime.ofSecondOfDay(it * 60L)) }
        println("every minute: " + rows.joinToString { row -> "${row.name} %.2f".format(Locale.ROOT, day.minOf { contrastIn(row, it) }) })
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
