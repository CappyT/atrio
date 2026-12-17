package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import sh.cappyt.atrio.design.Palette

class VeilTest {
    private val height = 468.dp
    private val heights = (0..468).map { it.dp }
    private val inputs = listOf(Color.White, Color.Black, Color(0xFFF7C98B), Color(0xFFFF0000), Color(0xFF10206A), Color(0xFF00FF00))

    private fun paperOver(backdrop: Color, alpha: Float) = contrast(Palette.Paper, veiled(backdrop, alpha))

    @Test
    fun contrastFollowsWcag() {
        assertEquals(21.0, contrast(Color.White, Color.Black), 1e-9)
        assertEquals(1.0, contrast(Palette.Ink, Palette.Ink), 1e-9)
        // #767676 is the WCAG reference grey for 4.5 to 1 on white.
        assertEquals(4.54, contrast(Color(0xFF767676), Color.White), 0.01)
    }

    @Test
    fun alphaGivesPaperTheTextContrast() {
        for (input in inputs) {
            assertTrue(paperOver(input, veilAlphaFor(input)) >= TEXT_CONTRAST, "$input")
            assertTrue(paperOver(input, veilAlphaFor(input, LARGE_TEXT_CONTRAST)) >= LARGE_TEXT_CONTRAST, "$input")
            assertTrue(veilAlphaFor(input, LARGE_TEXT_CONTRAST) <= veilAlphaFor(input), "$input")
        }
    }

    @Test
    fun alphaIsTheLowestThatWorks() {
        val alpha = veilAlphaFor(Color.White)
        assertEquals(0.60f, alpha, 0.005f)
        assertTrue(paperOver(Color.White, alpha - 0.001f) < TEXT_CONTRAST)
        assertEquals(0f, veilAlphaFor(Color.Black))
        assertEquals(0f, veilAlphaFor(Palette.Ink))
    }

    @Test
    fun paperIsReadableOnWhiteInEachTextBand() {
        val bands = heights.filter { it <= HomeTopBandEnd || it >= HomeBottomBandStart }
        assertEquals(117 + 259, bands.size)
        for (y in bands) {
            assertTrue(paperOver(Color.White, homeVeilAlpha(y, height, Color.White)) >= TEXT_CONTRAST, "$y")
        }
    }

    @Test
    fun paperIsReadableOnWhiteUnderTheFullVeil() {
        assertTrue(paperOver(Color.White, FULL_VEIL_ALPHA) >= TEXT_CONTRAST)
    }

    @Test
    fun veilIsNeverWeakerThanTheMock() {
        for (input in inputs) {
            for (y in heights) {
                assertTrue(homeVeilAlpha(y, height, input) >= mockVeilAlpha(y / height), "$input at $y")
            }
        }
    }

    @Test
    fun veilOverTheLandscapeIsTheMockVeil() {
        for (y in heights) assertEquals(mockVeilAlpha(y / height), homeVeilAlpha(y, height, null))
    }

    @Test
    fun darkBackdropKeepsTheMockVeil() {
        for (y in heights) assertEquals(mockVeilAlpha(y / height), homeVeilAlpha(y, height, Color.Black))
    }

    @Test
    fun mockVeilHasTheStopsOfTheMock() {
        assertEquals(0.80f, mockVeilAlpha(0f), 1e-6f)
        assertEquals(0.40f, mockVeilAlpha(0.15f), 1e-6f)
        assertEquals(0f, mockVeilAlpha(0.30f), 1e-6f)
        assertEquals(0f, mockVeilAlpha(0.35f), 1e-6f)
        assertEquals(0f, mockVeilAlpha(0.40f), 1e-6f)
        assertEquals(0.85f, mockVeilAlpha(0.76f), 1e-6f)
        assertEquals(0.90f, mockVeilAlpha(0.88f), 1e-6f)
        assertEquals(0.95f, mockVeilAlpha(1f), 1e-6f)
    }

    @Test
    fun wallpaperVeilFallsToTheMockInTheMiddleOfTheGap() {
        val text = veilAlphaFor(Color.White)
        assertEquals(text, homeVeilAlpha(HomeTopBandEnd, height, Color.White))
        assertEquals(text, homeVeilAlpha(HomeBottomBandStart, height, Color.White))
        assertEquals(mockVeilAlpha(163.dp / height), homeVeilAlpha(163.dp, height, Color.White))
        val gap = (116..210).map { homeVeilAlpha(it.dp, height, Color.White) }
        assertTrue(gap.take(48).zipWithNext().all { (a, b) -> b < a })
        assertTrue(gap.drop(47).zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun wallpaperVeilHasNoStep() {
        for (input in inputs) {
            val steps = heights.map { homeVeilAlpha(it, height, input) }.zipWithNext { a, b -> kotlin.math.abs(b - a) }
            assertTrue(steps.max() <= 0.02f, "$input ${steps.max()}")
        }
    }
}
