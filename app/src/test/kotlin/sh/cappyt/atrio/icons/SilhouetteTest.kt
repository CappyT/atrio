package sh.cappyt.atrio.icons

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SilhouetteTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
    private fun ByteArray.at(i: Int) = this[i].toInt() and 0xFF

    // 10 x 10 = 100 pixels, so 5 % is 5 pixels.
    private fun image(transparent: Int): IntArray =
        IntArray(100) { if (it < transparent) argb(0, 0, 0, 0) else argb(200, 10, 20, 30) }

    @Test
    fun transparentImageGivesItsAlpha() {
        val pixels = IntArray(16) { argb(if (it % 2 == 0) 0 else 255, 255, 255, 255) }
        assertContentEquals(ByteArray(16) { if (it % 2 == 0) 0 else -1 }, silhouetteMask(pixels, 4, 4))
    }

    @Test
    fun alphaKeepsItsPartialValues() {
        val pixels = IntArray(100) { argb(if (it < 10) 0 else 77, 1, 2, 3) }
        assertEquals(77, silhouetteMask(pixels, 10, 10).at(50))
    }

    @Test
    fun fullBleedShapeOnFlatBackground() {
        val background = argb(255, 40, 80, 120)
        val pixels = IntArray(64) { background }
        pixels[27] = argb(255, 255, 255, 255)
        val mask = silhouetteMask(pixels, 8, 8)
        assertEquals(0, mask.at(0))
        assertEquals(0, mask.at(63))
        assertEquals(255, mask.at(27))
    }

    @Test
    fun cornersAreAveraged() {
        val pixels = IntArray(64) { argb(255, 0, 0, 0) }
        pixels[7] = argb(255, 200, 0, 0)
        // The mean corner colour is (50, 0, 0).
        pixels[30] = argb(255, 50, 0, 96)
        pixels[31] = argb(255, 50, 0, 24)
        val mask = silhouetteMask(pixels, 8, 8)
        assertEquals(255, mask.at(30))
        assertEquals(0, mask.at(31))
    }

    @Test
    fun fivePercentOfTransparentPixelsUsesTheAlpha() {
        val mask = silhouetteMask(image(transparent = 5), 10, 10)
        assertEquals(0, mask.at(0))
        assertEquals(200, mask.at(99))
    }

    @Test
    fun belowFivePercentUsesTheDistance() {
        val mask = silhouetteMask(image(transparent = 4), 10, 10)
        // The mean corner colour is (7.5, 15, 22.5). The alpha rule would give 200 at 99 and 0 at 0.
        assertEquals(0, mask.at(99))
        assertEquals(14, mask.at(0))
    }

    @Test
    fun alphaOf128IsNotTransparent() {
        val pixels = IntArray(100) { argb(if (it < 20) 127 else 128, 9, 9, 9) }
        assertEquals(127, silhouetteMask(pixels, 10, 10).at(0))
        val few = IntArray(100) { argb(128, 9, 9, 9) }.also { it[1] = argb(127, 9, 9, 9) }
        assertEquals(0, silhouetteMask(few, 10, 10).at(1))
    }

    private fun pixelAt(distance: Int): ByteArray {
        val pixels = IntArray(64) { argb(255, 0, 0, 0) }
        pixels[10] = argb(255, distance, 0, 0)
        return silhouetteMask(pixels, 8, 8)
    }

    @Test
    fun distanceUnder24GivesZero() {
        assertEquals(0, pixelAt(23).at(10))
        assertEquals(0, pixelAt(24).at(10))
    }

    @Test
    fun distanceOver96Gives255() {
        assertEquals(255, pixelAt(96).at(10))
        assertEquals(255, pixelAt(97).at(10))
        assertEquals(255, pixelAt(200).at(10))
    }

    @Test
    fun distanceBetweenIsLinear() {
        assertEquals(128, pixelAt(60).at(10))
        assertEquals(35, pixelAt(34).at(10))
    }

    @Test
    fun sizeMismatchFails() {
        assertFailsWith<IllegalArgumentException> { silhouetteMask(IntArray(5), 2, 2) }
    }
}
