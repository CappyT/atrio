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
