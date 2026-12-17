package sh.cappyt.atrio

import androidx.annotation.StringRes
import kotlin.math.roundToInt
import sh.cappyt.atrio.device.ModeValue

/** The text of a fan mode, or null for a mode with no name: the row then shows the number. */
@StringRes
fun fanModeText(mode: ModeValue): Int? = when (mode.name) {
    "off" -> R.string.hub_fan_off
    "quiet" -> R.string.hub_fan_quiet
    "smart" -> R.string.hub_fan_smart
    "sport" -> R.string.hub_fan_sport
    "custom" -> R.string.hub_fan_custom
    else -> null
}

@StringRes
fun performanceModeText(mode: ModeValue): Int? = when (mode.name) {
    "standard" -> R.string.hub_performance_standard
    "performance" -> R.string.hub_performance_performance
    "high_performance" -> R.string.hub_performance_high
    else -> null
}

fun wholeDegrees(temperature: Double): Int = temperature.roundToInt()
