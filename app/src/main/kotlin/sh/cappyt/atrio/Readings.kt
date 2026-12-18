package sh.cappyt.atrio

import androidx.annotation.StringRes
import kotlin.math.roundToInt
import sh.cappyt.atrio.device.ModeValue
import sh.cappyt.atrio.device.VendorModes

/** The text of a fan mode, or null for a mode with no name: the row then shows the number. */
@StringRes
fun fanModeText(mode: ModeValue): Int? = VendorModes.Fan.text(mode.value)

@StringRes
fun performanceModeText(mode: ModeValue): Int? = VendorModes.Performance.text(mode.value)

fun wholeDegrees(temperature: Double): Int = temperature.roundToInt()
