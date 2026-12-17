package sh.cappyt.atrio.icons

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlyphBoxTest {
    private val side = RULE_SIZE

    private fun image(width: Int = side, height: Int = side, lit: (Int, Int) -> Boolean) =
        ByteArray(width * height) { if (lit(it % width, it / width)) -1 else 0 }

    /** The box of the pixels at 128 or more: left, top, right (exclusive), bottom (exclusive). */
    private fun box(mask: ByteArray): IntArray {
        var left = MASK_SIZE
        var top = MASK_SIZE
        var right = 0
        var bottom = 0
        for (i in mask.indices) if (mask[i].toInt() and 0xFF >= 128) {
            left = minOf(left, i % MASK_SIZE)
            right = maxOf(right, i % MASK_SIZE + 1)
            top = minOf(top, i / MASK_SIZE)
            bottom = maxOf(bottom, i / MASK_SIZE + 1)
        }
        return intArrayOf(left, top, right, bottom)
    }

    private fun assertNear(expected: Double, actual: Int, tolerance: Double = 1.0) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, got $actual")

    private fun glyph(mask: ByteArray, width: Int = side, height: Int = side) =
        assertNotNull(glyphMask(mask, width, height)).also { assertEquals(MASK_SIZE * MASK_SIZE, it.size) }

    @Test
    fun smallGlyphInALargeImageGrowsToEightyPercent() {
        val (left, top, right, bottom) = box(glyph(image { x, y -> x in 180 until 220 && y in 180 until 220 }))
        assertNear(102.4, right - left)
        assertNear(102.4, bottom - top)
        assertNear(64.0, (left + right) / 2, 0.5)
        assertNear(64.0, (top + bottom) / 2, 0.5)
    }

    @Test
    fun glyphThatFillsTheImageShrinksToEightyPercent() {
        val (left, top, right, bottom) = box(glyph(image { _, _ -> true }))
        assertEquals(13, left)
        assertEquals(13, top)
        assertNear(102.4, right - left)
        assertNear(102.4, bottom - top)
    }

    @Test
    fun wideGlyphKeepsItsAspectRatio() {
        val (left, top, right, bottom) = box(glyph(image { x, y -> x in 20 until 360 && y in 150 until 230 }))
        assertNear(102.4, right - left)
        assertNear(102.4 * 80 / 340, bottom - top)
        assertNear(64.0, (top + bottom) / 2, 0.5)
    }

    @Test
    fun tallGlyphKeepsItsAspectRatio() {
        val (left, top, right, bottom) = box(glyph(image { x, y -> x in 160 until 240 && y in 20 until 360 }))
        assertNear(102.4, bottom - top)
        assertNear(102.4 * 80 / 340, right - left)
        assertNear(64.0, (left + right) / 2, 0.5)
    }

    @Test
    fun glyphOffCentreMovesToTheMiddle() {
        val (left, top, right, bottom) = box(glyph(image { x, y -> x in 300 until 380 && y in 4 until 84 }))
        assertNear(102.4, right - left)
        assertNear(102.4, bottom - top)
        assertNear(64.0, (left + right) / 2, 0.5)
        assertNear(64.0, (top + bottom) / 2, 0.5)
    }

    @Test
    fun imageThatIsNotSquareGivesTheSameBox() {
        val mask = glyph(image(200, 100) { x, y -> x in 10 until 50 && y in 20 until 60 }, 200, 100)
        val (left, top, right, bottom) = box(mask)
        assertNear(102.4, right - left)
        assertNear(102.4, bottom - top)
    }

    @Test
    fun imageWithNoLitPixelGivesNoMask() {
        assertNull(glyphMask(ByteArray(side * side), side, side))
        assertNull(glyphMask(ByteArray(side * side) { 127 }, side, side))
    }

    @Test
    fun aSinglePixelAt128IsALitPixel() {
        val mask = ByteArray(side * side).also { it[10 * side + 10] = 128.toByte() }
        assertNotNull(glyphMask(mask, side, side))
    }

    @Test
    fun edgesStaySmoothAndInsideTheMask() {
        val mask = glyph(image { x, y -> (x - 192) * (x - 192) + (y - 192) * (y - 192) <= 40 * 40 })
        val values = mask.map { it.toInt() and 0xFF }
        assertTrue(values.any { it in 1..254 }, "a soft edge has middle values")
        assertEquals(255, values[64 * MASK_SIZE + 64])
        assertEquals(0, values[0])
    }

    @Test
    fun sizeMismatchFails() {
        assertFailsWith<IllegalArgumentException> { glyphMask(ByteArray(5), 2, 2) }
    }
}
