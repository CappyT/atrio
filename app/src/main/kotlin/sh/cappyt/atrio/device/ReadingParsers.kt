package sh.cappyt.atrio.device

import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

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

/** A value that a timer reads. A failed read hides the value at once, and a value older than [maxAge] is hidden. */
class TimerValue<T : Any>(private val clock: TimeSource = TimeSource.Monotonic, private val maxAge: Duration = 10.seconds) {
    private var value: T? = null
    private var readAt: TimeMark? = null

    fun record(read: T?) {
        if (read == null) {
            value = null
            readAt = null
            return
        }
        value = read
        readAt = clock.markNow()
    }

    fun current(): T? {
        val mark = readAt ?: return null
        return if (mark.elapsedNow() > maxAge) null else value
    }
}
