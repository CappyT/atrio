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
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import sh.cappyt.atrio.design.Palette

const val TEXT_CONTRAST = 4.5
const val FULL_VEIL_ALPHA = 0.84f

/** The home screen has text from the top to this height. */
val HomeTopBandEnd = 96.dp

/** The home screen has text from this height to the bottom. */
val HomeBottomBandStart = 210.dp

private val BandReturn = 40.dp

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

/** The lowest veil alpha that gives Paper text a contrast of [TEXT_CONTRAST] over [backdrop]. */
fun veilAlphaFor(backdrop: Color): Float {
    fun readable(alpha: Float) = contrast(Palette.Paper, veiled(backdrop, alpha)) >= TEXT_CONTRAST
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
 * Alpha of the home veil at the height [y] of a screen [height] high, over a Backdrop whose brightest colour is [input].
 * Inside a text band it is the larger of the mock alpha and [veilAlphaFor]. Outside, it returns to the mock alpha.
 */
fun homeVeilAlpha(y: Dp, height: Dp, input: Color): Float = homeVeilAlpha(y, height, veilAlphaFor(input))

private fun homeVeilAlpha(y: Dp, height: Dp, textAlpha: Float): Float {
    val mock = mockVeilAlpha(y / height)
    val outside = if (y <= HomeTopBandEnd || y >= HomeBottomBandStart) 0.dp else min(y - HomeTopBandEnd, HomeBottomBandStart - y)
    val share = (1 - outside / BandReturn).coerceAtLeast(0f)
    return mock + (textAlpha - mock).coerceAtLeast(0f) * share
}

private fun min(a: Dp, b: Dp) = if (a < b) a else b

/** The veil of the home screen. [input] is the brightest colour of the Backdrop. */
@Composable
fun HomeVeil(input: Color, modifier: Modifier = Modifier) {
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val height = size.height.toDp()
            val textAlpha = veilAlphaFor(input)
            // One stop for each dp: the alpha is not linear in the return zones.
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
