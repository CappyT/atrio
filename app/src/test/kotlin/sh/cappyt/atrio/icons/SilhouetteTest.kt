package sh.cappyt.atrio.icons

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SilhouetteTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
    private fun ByteArray.at(i: Int) = this[i].toInt() and 0xFF

    private val clear = argb(0, 0, 0, 0)
    private val white = argb(255, 255, 255, 255)

    /** An opaque black image of [side] x [side] pixels with [far] white pixels inside, away from the rim. */
    private fun blackWithWhite(far: Int, side: Int = 10): IntArray {
        val pixels = IntArray(side * side) { argb(255, 0, 0, 0) }
        var left = far
        for (y in 1 until side - 1) for (x in 1 until side - 1) if (left-- > 0) pixels[y * side + x] = white
        return pixels
    }

    @Test
    fun glyphOnPlateWithTransparentCornersGivesTheGlyph() {
        val side = 40
        val pixels = IntArray(side * side) { i ->
            val dx = i % side - 19.5
            val dy = i / side - 19.5
            if (dx * dx + dy * dy <= 19 * 19) argb(255, 200, 30, 30) else clear
        }
        for (y in 14 until 26) for (x in 14 until 26) pixels[y * side + x] = white
        val mask = silhouetteMask(pixels, side, side)
        assertEquals(0, mask.at(0))
        assertEquals(0, mask.at(3 * side + 20))
        assertEquals(0, mask.at(20 * side + 3))
        assertEquals(255, mask.at(20 * side + 20))
        assertEquals(255, mask.at(14 * side + 14))
    }

    @Test
    fun glyphOnFullBleedBackgroundGivesTheGlyph() {
        val side = 32
        val pixels = IntArray(side * side) { argb(255, 40, 80, 120) }
        for (y in 12 until 20) for (x in 12 until 20) pixels[y * side + x] = white
        val mask = silhouetteMask(pixels, side, side)
        assertEquals(0, mask.at(0))
        assertEquals(0, mask.at(side * side - 1))
        assertEquals(255, mask.at(16 * side + 16))
    }

    @Test
    fun flatShapeOnTransparentBackgroundGivesItsAlpha() {
        val side = 20
        val pixels = IntArray(side * side) { i ->
            val dx = i % side - 9.5
            val dy = i / side - 9.5
            if (dx * dx + dy * dy <= 49) argb(255, 20, 90, 200) else clear
        }
        pixels[10 * side + 3] = argb(100, 20, 90, 200)
        assertContentEquals(ByteArray(pixels.size) { (pixels[it] ushr 24).toByte() }, silhouetteMask(pixels, side, side))
    }

    @Test
    fun glyphOnGradientPlateGivesTheGlyph() {
        val side = 40
        val pixels = IntArray(side * side) { argb(255, 200 - (it % side) * 60 / (side - 1), 0, 0) }
        for (y in 16 until 24) for (x in 16 until 24) pixels[y * side + x] = white
        val mask = silhouetteMask(pixels, side, side)
        assertEquals(0, mask.at(5 * side))
        assertEquals(0, mask.at(5 * side + side - 1))
        assertEquals(0, mask.at(30 * side + 10))
        assertEquals(255, mask.at(20 * side + 20))
    }

    @Test
    fun fewFarPixelsAreNoGlyph() {
        assertContentEquals(ByteArray(100) { -1 }, silhouetteMask(blackWithWhite(far = 2), 10, 10))
    }

    @Test
    fun threePercentFarPixelsAreAGlyph() {
        val mask = silhouetteMask(blackWithWhite(far = 3), 10, 10)
        assertEquals(3, (0 until 100).count { mask.at(it) == 255 })
        assertEquals(0, mask.at(0))
    }

    @Test
    fun sixtyPercentFarPixelsAreAGlyph() {
        val mask = silhouetteMask(blackWithWhite(far = 60), 10, 10)
        assertEquals(60, (0 until 100).count { mask.at(it) == 255 })
        assertEquals(0, mask.at(0))
    }

    @Test
    fun overSixtyPercentFarPixelsAreNoGlyph() {
        assertContentEquals(ByteArray(100) { -1 }, silhouetteMask(blackWithWhite(far = 61), 10, 10))
    }

    @Test
    fun shapeStartsAtAlpha128() {
        val inside = blackWithWhite(far = 4).also { it[5 * 10 + 5] = argb(128, 255, 255, 255) }
        val outside = blackWithWhite(far = 4).also { it[5 * 10 + 5] = argb(127, 255, 255, 255) }
        assertEquals(255, silhouetteMask(inside, 10, 10).at(5 * 10 + 5))
        assertEquals(0, silhouetteMask(outside, 10, 10).at(5 * 10 + 5))
    }

    @Test
    fun farPixelsAtTheMinimumThresholdAreHalfLit() {
        val pixels = IntArray(100) { argb(255, 0, 0, 0) }
        for (i in 44..47) pixels[i] = argb(255, 40, 0, 0)
        val mask = silhouetteMask(pixels, 10, 10)
        assertEquals(128, mask.at(44))
        assertEquals(0, mask.at(0))
    }

    @Test
    fun rampIsLinearAroundTheThreshold() {
        val pixels = IntArray(100) { argb(255, 0, 0, 0) }
        for (i in 44..47) pixels[i] = argb(255, 50, 0, 0)
        assertEquals(207, silhouetteMask(pixels, 10, 10).at(44))
    }

    @Test
    fun distanceUnderTheMinimumThresholdIsNoGlyph() {
        val pixels = IntArray(100) { argb(255, 0, 0, 0) }
        for (i in 44..47) pixels[i] = argb(255, 39, 0, 0)
        assertContentEquals(ByteArray(100) { -1 }, silhouetteMask(pixels, 10, 10))
    }

    @Test
    fun imageThatIsNotSquareKeepsItsRows() {
        val width = 24
        val height = 8
        val pixels = IntArray(width * height) { argb(255, 40, 80, 120) }
        for (y in 2 until 6) for (x in 10 until 14) pixels[y * width + x] = white
        val mask = silhouetteMask(pixels, width, height)
        assertEquals(width * height, mask.size)
        for (y in 0 until height) for (x in 0 until width) {
            assertEquals(if (y in 2 until 6 && x in 10 until 14) 255 else 0, mask.at(y * width + x), "($x, $y)")
        }
    }

    @Test
    fun wideImageSitsInTheMiddleOfTheSquare() {
        assertContentEquals(intArrayOf(0, 32, 128, 96), fitInSquare(200, 100, 128))
    }

    @Test
    fun tallImageSitsInTheMiddleOfTheSquare() {
        assertContentEquals(intArrayOf(32, 0, 96, 128), fitInSquare(100, 200, 128))
    }

    @Test
    fun smallSquareImageFillsTheSquare() {
        assertContentEquals(intArrayOf(0, 0, 128, 128), fitInSquare(48, 48, 128))
    }

    @Test
    fun imageWithNoSizeFillsTheSquare() {
        assertContentEquals(intArrayOf(0, 0, 128, 128), fitInSquare(-1, -1, 128))
    }

    @Test
    fun emptyShapeGivesTheAlpha() {
        val pixels = IntArray(16) { argb(77, 1, 2, 3) }
        assertEquals(77, silhouetteMask(pixels, 4, 4).at(5))
    }

    @Test
    fun sizeMismatchFails() {
        assertFailsWith<IllegalArgumentException> { silhouetteMask(IntArray(5), 2, 2) }
    }
}
