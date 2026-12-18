package sh.cappyt.atrio.device

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The text of the battery power with one decimal in the format of [locale]. [watts] is negative while the
 * battery gives power. A charge shows "+" only when the rounded number is over zero.
 */
fun powerText(watts: Double, locale: Locale): String {
    val tenths = abs(watts * 10).roundToLong()
    val text = String.format(locale, "%.1f W", tenths / 10.0)
    return if (watts > 0 && tenths > 0) "+$text" else text
}
