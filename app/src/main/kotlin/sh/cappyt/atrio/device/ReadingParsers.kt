package sh.cappyt.atrio.device

import java.io.File
import kotlin.time.Duration

data class Battery(val level: Int, val charging: Boolean)

/** Null when the broadcast has no level. */
fun battery(level: Int, scale: Int, charging: Boolean): Battery? {
    if (level < 0 || scale <= 0) return null
    return Battery((level * 100 / scale).coerceIn(0, 100), charging)
}

/** Mean of the zone temperatures in degrees. A thermal zone reports thousandths of a degree; other texts are skipped. */
fun meanTemperature(texts: List<String>): Double? {
    val milli = texts.mapNotNull { it.trim().toIntOrNull() }
    if (milli.isEmpty()) return null
    return milli.average() / 1000.0
}

/** The rule of the vendor fan loop: the mean of the zones whose type contains `cpu`. A zone that cannot be read is skipped. */
fun readCpuTemperature(thermal: File = File("/sys/class/thermal")): Double? {
    val zones = thermal.listFiles { f -> f.name.startsWith("thermal_zone") }.orEmpty()
    val texts = zones.mapNotNull { zone ->
        try {
            if ("cpu" in File(zone, "type").readText()) File(zone, "temp").readText() else null
        } catch (e: java.io.IOException) {
            null
        }
    }
    return meanTemperature(texts)
}

/** The fan speed in rpm. Null when the text is not a number or is negative. */
fun parseFanSpeed(text: String?): Int? = text?.trim()?.toIntOrNull()?.takeIf { it >= 0 }

/**
 * The power of the battery in watts from `current_now` (uA) and `voltage_now` (uV). The sign is the sign of
 * the current: negative while the battery gives power. Null when a text is not a number or the voltage is not over zero.
 */
fun batteryPower(currentText: String?, voltageText: String?): Double? {
    val current = currentText?.trim()?.toLongOrNull() ?: return null
    val voltage = voltageText?.trim()?.toLongOrNull()?.takeIf { it > 0 } ?: return null
    return current.toDouble() * voltage / 1e12
}

fun readFanSpeed(file: File = File("/sys/class/gpio5_pwm2/speed")): Int? =
    try {
        parseFanSpeed(file.readText())
    } catch (e: java.io.IOException) {
        null
    }

fun readBatteryPower(dir: File = File("/sys/class/power_supply/battery")): Double? =
    try {
        batteryPower(File(dir, "current_now").readText(), File(dir, "voltage_now").readText())
    } catch (e: java.io.IOException) {
        null
    }
