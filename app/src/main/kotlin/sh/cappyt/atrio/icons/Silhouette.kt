package sh.cappyt.atrio.icons

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Side of every mask, in pixels. A mask holds one alpha byte per pixel, row by row. */
const val MASK_SIZE = 128

private const val SHAPE_FROM_ALPHA = 128
private const val MIN_THRESHOLD = 40.0
private const val MIN_FAR_SHARE = 3
private const val MAX_FAR_SHARE = 60
private const val RAMP = 16.0
private const val MAX_DISTANCE = 442

/** What the rule found in an image: the [mask], and the numbers behind it. [far] is null when the shape is empty. */
internal class SilhouetteReading(
    val mask: ByteArray,
    val shapeSize: Int,
    val far: Int?,
    val threshold: Double,
    val glyphOnPlate: Boolean,
)

/**
 * Turns ARGB pixels (not premultiplied) into an alpha mask of the same size.
 * The shape is the set of pixels with alpha 128 or more. The distance of a shape pixel is its RGB
 * distance from the mean colour of the rim of the shape. The Otsu threshold on the distances, at least
 * 40, splits near from far. With far pixels between 3 % and 60 % of the shape the icon is a glyph on a
 * plate, and the mask is the far pixels: 0 at the threshold minus 16, 255 at the threshold plus 16.
 * Otherwise the shape is the glyph and the mask is the alpha.
 */
fun silhouetteMask(pixels: IntArray, width: Int, height: Int): ByteArray = readSilhouette(pixels, width, height).mask

internal fun readSilhouette(pixels: IntArray, width: Int, height: Int): SilhouetteReading {
    require(width > 0 && height > 0) { "empty image" }
    require(pixels.size == width * height) { "${pixels.size} pixels for ${width}x$height" }
    val alpha = ByteArray(pixels.size) { (pixels[it] ushr 24).toByte() }
    val inShape = BooleanArray(pixels.size) { pixels[it] ushr 24 >= SHAPE_FROM_ALPHA }
    val edge = rimColour(pixels, inShape, width, height) ?: return SilhouetteReading(alpha, 0, null, 0.0, false)
    val distances = DoubleArray(pixels.size) { if (inShape[it]) distance(pixels[it], edge) else 0.0 }

    val histogram = IntArray(MAX_DISTANCE + 1)
    var shapeSize = 0
    for (i in pixels.indices) if (inShape[i]) {
        histogram[distances[i].toInt()]++
        shapeSize++
    }
    val threshold = max(otsu(histogram), MIN_THRESHOLD)
    val far = pixels.indices.count { inShape[it] && distances[it] >= threshold }
    if (far * 100L < shapeSize * MIN_FAR_SHARE || far * 100L > shapeSize * MAX_FAR_SHARE) {
        return SilhouetteReading(alpha, shapeSize, far, threshold, false)
    }
    val mask = ByteArray(pixels.size) {
        if (!inShape[it]) 0 else ((distances[it] - (threshold - RAMP)) / (2 * RAMP) * 255).coerceIn(0.0, 255.0).roundToInt().toByte()
    }
    return SilhouetteReading(mask, shapeSize, far, threshold, true)
}

/** The mean colour of the rim, or null when the shape is empty. The rim is each shape pixel at the border of the image or next to a pixel outside the shape. */
private fun rimColour(pixels: IntArray, inShape: BooleanArray, width: Int, height: Int): DoubleArray? {
    val sum = DoubleArray(3)
    var count = 0
    for (y in 0 until height) for (x in 0 until width) {
        val i = y * width + x
        if (!inShape[i]) continue
        val rim = x == 0 || y == 0 || x == width - 1 || y == height - 1 ||
            !inShape[i - 1] || !inShape[i + 1] || !inShape[i - width] || !inShape[i + width]
        if (!rim) continue
        sum[0] += (pixels[i] shr 16 and 0xFF).toDouble()
        sum[1] += (pixels[i] shr 8 and 0xFF).toDouble()
        sum[2] += (pixels[i] and 0xFF).toDouble()
        count++
    }
    return if (count == 0) null else DoubleArray(3) { sum[it] / count }
}

private fun distance(pixel: Int, edge: DoubleArray): Double {
    val dr = (pixel shr 16 and 0xFF) - edge[0]
    val dg = (pixel shr 8 and 0xFF) - edge[1]
    val db = (pixel and 0xFF) - edge[2]
    return sqrt(dr * dr + dg * dg + db * db)
}

/**
 * The threshold of the method of Otsu on a histogram of whole distances: pixels at or above it are far.
 * When several thresholds split equally well, the one in the middle of the gap wins.
 */
private fun otsu(histogram: IntArray): Double {
    val total = histogram.sum().toDouble()
    val weighted = histogram.indices.sumOf { it.toDouble() * histogram[it] }
    var nearCount = 0.0
    var nearSum = 0.0
    var best = -1.0
    var first = 0
    var last = 0
    for (bin in 0 until histogram.lastIndex) {
        nearCount += histogram[bin]
        nearSum += bin.toDouble() * histogram[bin]
        val farCount = total - nearCount
        if (nearCount == 0.0) continue
        if (farCount == 0.0) break
        val gap = nearSum / nearCount - (weighted - nearSum) / farCount
        val variance = nearCount * farCount * gap * gap
        if (variance > best) {
            best = variance
            first = bin
        }
        if (variance == best) last = bin
    }
    return (first + last) / 2 + 1.0
}

/**
 * The box of an image of [width] x [height] fitted into a square of [size] pixels: it keeps the aspect
 * ratio and sits in the middle. Returns left, top, right and bottom.
 */
internal fun fitInSquare(width: Int, height: Int, size: Int): IntArray {
    if (width <= 0 || height <= 0) return intArrayOf(0, 0, size, size)
    val scale = size.toFloat() / max(width, height)
    val fittedWidth = max(1, (width * scale).roundToInt())
    val fittedHeight = max(1, (height * scale).roundToInt())
    val left = (size - fittedWidth) / 2
    val top = (size - fittedHeight) / 2
    return intArrayOf(left, top, left + fittedWidth, top + fittedHeight)
}
