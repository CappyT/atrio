package sh.cappyt.atrio.icons

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Side of every mask, in pixels. A mask holds one alpha byte per pixel, row by row. */
const val MASK_SIZE = 128

private const val TRANSPARENT_BELOW = 128
private const val NEAR = 24.0
private const val FAR = 96.0

/**
 * Turns ARGB pixels (not premultiplied) into an alpha mask of the same size.
 * With at least 5 % of the pixels under alpha 128 the mask is the alpha. Otherwise it is the RGB
 * distance from the mean colour of the four corners: 0 under 24, 255 over 96, linear between.
 */
fun silhouetteMask(pixels: IntArray, width: Int, height: Int): ByteArray {
    require(width > 0 && height > 0) { "empty image" }
    require(pixels.size == width * height) { "${pixels.size} pixels for ${width}x$height" }
    val transparent = pixels.count { it ushr 24 < TRANSPARENT_BELOW }
    if (transparent * 20L >= pixels.size) {
        return ByteArray(pixels.size) { (pixels[it] ushr 24).toByte() }
    }
    val corners = intArrayOf(0, width - 1, (height - 1) * width, height * width - 1).map { pixels[it] }
    val meanR = corners.sumOf { it shr 16 and 0xFF } / 4.0
    val meanG = corners.sumOf { it shr 8 and 0xFF } / 4.0
    val meanB = corners.sumOf { it and 0xFF } / 4.0
    return ByteArray(pixels.size) {
        val p = pixels[it]
        val dr = (p shr 16 and 0xFF) - meanR
        val dg = (p shr 8 and 0xFF) - meanG
        val db = (p and 0xFF) - meanB
        val distance = sqrt(dr * dr + dg * dg + db * db)
        ((distance - NEAR) / (FAR - NEAR) * 255).coerceIn(0.0, 255.0).roundToInt().toByte()
    }
}
