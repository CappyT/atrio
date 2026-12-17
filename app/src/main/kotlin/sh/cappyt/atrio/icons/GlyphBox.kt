package sh.cappyt.atrio.icons

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Side of the image that each source is drawn at before the glyph box rule runs. */
const val RULE_SIZE = 384

private const val LIT_FROM = 128
private const val GLYPH_SHARE = 0.8

/**
 * The [MASK_SIZE] square mask of a [width] x [height] alpha [mask]. The glyph box is the bounding box
 * of the pixels at 128 or more. It is scaled with its aspect ratio, by an area average, so that its
 * longer side is 80 % of the mask, and it sits in the middle. Null when no pixel is lit.
 */
fun glyphMask(mask: ByteArray, width: Int, height: Int): ByteArray? {
    require(width > 0 && height > 0) { "empty mask" }
    require(mask.size == width * height) { "${mask.size} values for ${width}x$height" }
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) for (x in 0 until width) {
        if (mask[y * width + x].toInt() and 0xFF < LIT_FROM) continue
        left = min(left, x)
        right = max(right, x)
        top = min(top, y)
        bottom = max(bottom, y)
    }
    if (right < 0) return null

    val boxWidth = right - left + 1
    val boxHeight = bottom - top + 1
    val scale = MASK_SIZE * GLYPH_SHARE / max(boxWidth, boxHeight)
    val offsetX = (MASK_SIZE - boxWidth * scale) / 2
    val offsetY = (MASK_SIZE - boxHeight * scale) / 2
    val columns = footprints(MASK_SIZE, left, right + 1, scale, offsetX)
    val rows = footprints(MASK_SIZE, top, bottom + 1, scale, offsetY)
    val out = ByteArray(MASK_SIZE * MASK_SIZE)
    for (y in 0 until MASK_SIZE) {
        val row = rows[y] ?: continue
        for (x in 0 until MASK_SIZE) {
            val column = columns[x] ?: continue
            var sum = 0.0
            for ((sy, wy) in row) for ((sx, wx) in column) sum += (mask[sy * width + sx].toInt() and 0xFF) * wy * wx
            out[y * MASK_SIZE + x] = sum.roundToInt().coerceIn(0, 255).toByte()
        }
    }
    return out
}

/**
 * For each destination pixel, the source pixels it covers with their weights. The weights sum to the
 * share of the pixel that lies inside the box, so that the edge of the box is smooth.
 */
private fun footprints(size: Int, from: Int, to: Int, scale: Double, offset: Double): Array<List<Pair<Int, Double>>?> =
    Array(size) { d ->
        val start = max((d - offset) / scale + from, from.toDouble())
        val end = min((d + 1 - offset) / scale + from, to.toDouble())
        if (end <= start) return@Array null
        val span = 1 / scale
        (floor(start).toInt() until min(ceil(end).toInt(), to)).map { s ->
            s to (min(end, s + 1.0) - max(start, s.toDouble())) / span
        }
    }
