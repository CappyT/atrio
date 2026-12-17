package sh.cappyt.atrio.backdrop

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import sh.cappyt.atrio.design.Palette

const val TEXT_CONTRAST = 4.5

/** The contrast that large text needs: the clock and the name of the app in focus. */
const val LARGE_TEXT_CONTRAST = 3.0
const val FULL_VEIL_ALPHA = 0.84f

/** The home screen has text from the top to this height. */
val HomeTopBandEnd = 116.dp

/** The home screen has text from this height to the bottom. */
val HomeBottomBandStart = 210.dp

private val MockStops = listOf(0f to 0.80f, 0.30f to 0f, 0.40f to 0f, 0.76f to 0.85f, 1f to 0.95f)

private fun linear(channel: Float): Double {
    val c = channel.toDouble()
    return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

/** Relative luminance of WCAG 2. The alpha of [color] does not count. */
fun luminance(color: Color): Double =
    0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

/** Contrast ratio of WCAG 2 between two opaque colours, from 1 to 21. */
fun contrast(a: Color, b: Color): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

/** The colour of the screen where Ink with [alpha] covers [backdrop]. Android blends the encoded channel values. */
fun veiled(backdrop: Color, alpha: Float): Color = Color(
    red = backdrop.red + (Palette.Ink.red - backdrop.red) * alpha,
    green = backdrop.green + (Palette.Ink.green - backdrop.green) * alpha,
    blue = backdrop.blue + (Palette.Ink.blue - backdrop.blue) * alpha,
)

/** The lowest veil alpha that gives Paper text a contrast of [ratio] over [backdrop]. */
fun veilAlphaFor(backdrop: Color, ratio: Double = TEXT_CONTRAST): Float {
    fun readable(alpha: Float) = contrast(Palette.Paper, veiled(backdrop, alpha)) >= ratio
    if (readable(0f)) return 0f
    // The luminance under the veil is convex in the alpha, and full Ink is readable: one crossing exists.
    var low = 0f
    var high = 1f
    repeat(24) {
        val middle = (low + high) / 2
        if (readable(middle)) high = middle else low = middle
    }
    return high
}

/** Alpha of the home veil of the mock, at [fraction] of the screen height from the top. */
fun mockVeilAlpha(fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    val next = MockStops.indexOfFirst { it.first >= f }.coerceAtLeast(1)
    val (startAt, start) = MockStops[next - 1]
    val (endAt, end) = MockStops[next]
    return start + (end - start) * (f - startAt) / (endAt - startAt)
}

/**
 * Alpha of the home veil at the height [y] of a screen [height] high. Over the landscape, [wallpaper] is null and
 * the veil is the one of the mock. Over the system wallpaper, [wallpaper] is its brightest colour: inside a text band
 * the alpha is the larger of the mock alpha and [veilAlphaFor], and between the bands it falls to the mock alpha.
 */
fun homeVeilAlpha(y: Dp, height: Dp, wallpaper: Color?): Float = homeVeilAlpha(y, height, wallpaper?.let(::veilAlphaFor) ?: 0f)

private fun homeVeilAlpha(y: Dp, height: Dp, textAlpha: Float): Float = max(mockVeilAlpha(y / height), textAlpha * bandShare(y))

/** 1 in a text band. Between the bands it falls to 0 in the middle of the gap, with no slope at either end. */
private fun bandShare(y: Dp): Float {
    if (y <= HomeTopBandEnd || y >= HomeBottomBandStart) return 1f
    val middle = (HomeTopBandEnd + HomeBottomBandStart) / 2
    val t = abs((y - middle) / (middle - HomeTopBandEnd))
    return t * t * (3 - 2 * t)
}

/**
 * The veil of the home screen for the Backdrop in use: [wallpaper] is null over the landscape, and the brightest
 * colour of the system wallpaper over it.
 */
@Composable
fun HomeVeil(wallpaper: Color?, modifier: Modifier = Modifier) {
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val height = size.height.toDp()
            val textAlpha = wallpaper?.let(::veilAlphaFor) ?: 0f
            // One stop for each dp: the alpha is a curve between the text bands.
            val steps = ceil(height.value).toInt().coerceAtLeast(1)
            val stops = Array(steps + 1) {
                val fraction = it.toFloat() / steps
                fraction to Palette.Ink.copy(alpha = homeVeilAlpha(height * fraction, height, textAlpha))
            }
            val brush = Brush.verticalGradient(*stops)
            onDrawBehind { drawRect(brush) }
        },
    )
}

/** The veil of the Library and of the settings pages. It is strong enough for a white Backdrop. */
@Composable
fun FullVeil(modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxSize().drawBehind { drawRect(Palette.Ink, alpha = FULL_VEIL_ALPHA) })
}
