package sh.cappyt.atrio.device

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A colour as a hue in degrees from 0 to 360, a saturation and a value from 0 to 1. */
data class Hsv(val hue: Double, val saturation: Double, val value: Double)

/**
 * The colour of the stick LEDs as six lower case hex digits, and the places of the hue slider and of the saturation
 * slider. The code works on numbers only: no Android colour class.
 */
object StickColour {
    const val HuePlaces = 36
    const val HueStep = 10
    private const val HueTrackStops = 7
    const val SaturationPlaces = 21
    const val SaturationStep = 5

    private val digits = Regex("[0-9a-f]{6}")

    /** True for exactly six lower case hex digits: the only text that reaches the command of the colour. */
    fun isColour(text: String): Boolean = digits.matches(text)

    fun toHsv(colour: String): Hsv {
        require(isColour(colour)) { "not a colour: $colour" }
        val r = colour.substring(0, 2).toInt(16) / 255.0
        val g = colour.substring(2, 4).toInt(16) / 255.0
        val b = colour.substring(4, 6).toInt(16) / 255.0
        val high = max(r, max(g, b))
        val spread = high - min(r, min(g, b))
        val sector = when {
            spread == 0.0 -> 0.0
            high == r -> ((g - b) / spread).mod(6.0)
            high == g -> (b - r) / spread + 2
            else -> (r - g) / spread + 4
        }
        return Hsv(sector * 60, if (high == 0.0) 0.0 else spread / high, high)
    }

    fun fromHsv(hsv: Hsv): String {
        val chroma = hsv.value * hsv.saturation
        val sector = (hsv.hue / 60).mod(6.0)
        val x = chroma * (1 - abs(sector.mod(2.0) - 1))
        val (r, g, b) = when (sector.toInt()) {
            0 -> Triple(chroma, x, 0.0)
            1 -> Triple(x, chroma, 0.0)
            2 -> Triple(0.0, chroma, x)
            3 -> Triple(0.0, x, chroma)
            4 -> Triple(x, 0.0, chroma)
            else -> Triple(chroma, 0.0, x)
        }
        val base = hsv.value - chroma
        return listOf(r, g, b).joinToString("") { "%02x".format(((it + base) * 255).roundToInt()) }
    }

    /** The place of the hue that is nearest to [colour]. A grey has no hue and gives [lastHue]. */
    fun huePlace(colour: String, lastHue: Int = 0): Int {
        val hsv = toHsv(colour)
        return if (hsv.saturation == 0.0) lastHue else (hsv.hue / HueStep).roundToInt() % HuePlaces
    }

    /** The last hue place after [colour]: its own hue place when it has a saturation, else [previous]. */
    fun lastHue(colour: String, previous: Int): Int = huePlace(colour, previous)

    fun saturationPlace(colour: String): Int = (toHsv(colour).saturation * (SaturationPlaces - 1)).roundToInt()

    /** The colour of two places, at the value 1: the brightness slider sets how bright the LEDs are. */
    fun colour(huePlace: Int, saturationPlace: Int): String {
        require(huePlace in 0 until HuePlaces && saturationPlace in 0 until SaturationPlaces) { "no such places" }
        return fromHsv(Hsv(huePlace * HueStep.toDouble(), saturationPlace / (SaturationPlaces - 1).toDouble(), 1.0))
    }

    /** A move of the hue keeps the saturation place. A colour with no saturation gets the full saturation. */
    fun withHue(colour: String, huePlace: Int): String {
        val saturation = saturationPlace(colour).takeIf { it > 0 } ?: (SaturationPlaces - 1)
        return colour(huePlace, saturation)
    }

    fun withSaturation(colour: String, saturationPlace: Int, lastHue: Int = 0): String =
        colour(huePlace(colour, lastHue), saturationPlace)

    /** The stops of the hue track, from 0 to 350 degrees (the first and the last hue place) in seven even steps. */
    fun hueTrack(): List<String> =
        List(HueTrackStops) { fromHsv(Hsv(it * (HuePlaces - 1) * HueStep.toDouble() / (HueTrackStops - 1), 1.0, 1.0)) }

    /** The stops of the saturation track: white and the full colour of the hue of [colour], or of [lastHue] for a grey. */
    fun saturationTrack(colour: String, lastHue: Int = 0): List<String> =
        listOf("ffffff", colour(huePlace(colour, lastHue), SaturationPlaces - 1))
}
