package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import sh.cappyt.atrio.design.ComponentColors
import sh.cappyt.atrio.design.Palette

const val PLATE_CONTRAST = 3.0

private const val STEP = 0.02f
private const val PLATE_SATURATION = 0.45f
private const val PLATE_LIGHTNESS = 0.42f

private class Hsl(val hue: Float, val saturation: Float, val lightness: Float) {
    fun color(saturation: Float = this.saturation, lightness: Float = this.lightness) =
        Color.hsl(hue, saturation, lightness.coerceIn(0f, 1f))
}

private fun hsl(color: Color): Hsl {
    val high = max(color.red, max(color.green, color.blue))
    val low = min(color.red, min(color.green, color.blue))
    val lightness = (high + low) / 2
    val delta = high - low
    if (delta == 0f) return Hsl(0f, 0f, lightness)
    val saturation = delta / (1 - abs(2 * lightness - 1))
    val sixth = when (high) {
        color.red -> ((color.green - color.blue) / delta).mod(6f)
        color.green -> (color.blue - color.red) / delta + 2
        else -> (color.red - color.green) / delta + 4
    }
    return Hsl((sixth * 60).coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), lightness)
}

/** The Accent for a Backdrop colour: the same hue, light enough for a contrast of [TEXT_CONTRAST] against Ink. */
fun accentFrom(color: Color): Color {
    val opaque = color.copy(alpha = 1f)
    if (contrast(opaque, Palette.Ink) >= TEXT_CONTRAST) return opaque
    val from = hsl(opaque)
    var lightness = from.lightness
    var accent: Color
    do {
        lightness += STEP
        accent = from.color(lightness = lightness)
    } while (contrast(accent, Palette.Ink) < TEXT_CONTRAST && lightness < 1f)
    return accent
}

/** The Plate for a Backdrop colour: the same hue, muted and dark enough for Paper at [PLATE_CONTRAST]. */
fun plateFrom(color: Color): Color {
    val from = hsl(color)
    val saturation = min(from.saturation, PLATE_SATURATION)
    var lightness = PLATE_LIGHTNESS
    var plate = from.color(saturation, lightness)
    while (contrast(Palette.Paper, plate) < PLATE_CONTRAST && lightness > 0f) {
        lightness -= STEP
        plate = from.color(saturation, lightness)
    }
    return plate
}

/** The colours of the components over the system wallpaper. Without [system] colours they are the mock values. */
fun componentColors(system: SystemColors?): ComponentColors =
    if (system == null) ComponentColors() else ComponentColors(accentFrom(system.primary), plateFrom(system.secondary ?: system.primary))

/** The input colour of the veil over the system wallpaper: white when the system reports no colours. */
fun veilInput(system: SystemColors?): Color = system?.brightest ?: Color.White
