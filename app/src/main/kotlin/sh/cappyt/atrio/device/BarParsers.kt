package sh.cappyt.atrio.device

import android.app.ActivityManager
import android.content.Context
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import sh.cappyt.atrio.root.RootResult

/** One root call gives the CPU line and the frame counter. The limit is the interval of the bar. */
internal const val BAR_COMMAND = "head -n 1 /proc/stat; service call SurfaceFlinger 1013"
internal val BAR_LIMIT: Duration = 1.seconds

private const val PARCEL_PREFIX = "Result: Parcel("
private const val BYTES_PER_GB = 1024.0 * 1024 * 1024

/** The counter of `service call SurfaceFlinger 1013`: the first 8 hex digits after the parcel prefix. */
fun parseFrameCounter(reply: String?): Long? {
    val text = reply?.trim()?.takeIf { it.startsWith(PARCEL_PREFIX) } ?: return null
    if ("rror" in text) return null
    val digits = text.substring(PARCEL_PREFIX.length).trimStart().take(8)
    if (digits.length < 8) return null
    return digits.toLongOrNull(16)
}

/** Frames per second from two counters. Null when the counter goes back or no time passed. */
fun frameRate(previous: Long, current: Long, elapsed: Duration): Int? {
    if (current < previous || elapsed <= Duration.ZERO) return null
    return ((current - previous) / elapsed.inWholeNanoseconds.toDouble() * 1e9).roundToInt()
}

/** The idle time (idle and iowait) and the total time of the first line of `/proc/stat`, in ticks. */
data class CpuTimes(val idle: Long, val total: Long)

/** Null when the line does not start with `cpu ` or has fewer than five numbers. The guest columns are already in user and nice. */
fun parseCpuTimes(line: String?): CpuTimes? {
    if (line == null || !line.startsWith("cpu ")) return null
    val ticks = line.substring(4).trim().split(Regex("\\s+")).map { it.toLongOrNull() ?: return null }
    if (ticks.size < 5) return null
    return CpuTimes(idle = ticks[3] + ticks[4], total = ticks.take(8).sum())
}

/** The load in percent between two reads. Null when the total did not grow. */
fun cpuLoad(previous: CpuTimes, current: CpuTimes): Int? {
    val total = current.total - previous.total
    if (total <= 0) return null
    val idle = (current.idle - previous.idle).coerceIn(0, total)
    return (100.0 * (total - idle) / total).roundToInt()
}

/** The lines of the reply: the CPU line, then the lines of the counter. Null for a line that is missing. */
fun splitBarReply(lines: List<String>): Pair<String?, String?> =
    lines.firstOrNull() to lines.drop(1).joinToString(" ").takeIf { it.isNotBlank() }

/** The memory in use in GB of 2^30 bytes. Null when a value is not possible. */
fun memoryUsedGb(total: Long, available: Long): Double? {
    if (total <= 0 || available < 0 || available > total) return null
    return (total - available) / BYTES_PER_GB
}

fun readMemoryUsed(context: Context): Double? {
    val info = ActivityManager.MemoryInfo()
    (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
    return memoryUsedGb(info.totalMem, info.availMem)
}

fun frameRateText(fps: Int): String = "$fps fps"

fun cpuLoadText(percent: Int): String = "$percent%"

fun memoryText(gb: Double, locale: Locale): String = String.format(locale, "%.1f GB", gb)

fun temperatureText(degrees: Double): String = "${degrees.roundToInt()}°"

/** The frame rate and the CPU load of one read. A reading that cannot be known is null. */
data class RootBarReadings(val frameRate: Int?, val cpuLoad: Int?)

/**
 * Turns the replies of [BAR_COMMAND] into the frame rate and the CPU load. Both need two reads, so the
 * first read gives null. A read that fails gives null and keeps the last good counters.
 */
class BarSampler(private val clock: TimeSource = TimeSource.Monotonic) {
    private val start = clock.markNow()
    private var frames: Pair<Long, Duration>? = null
    private var cpu: CpuTimes? = null

    fun now(): Duration = start.elapsedNow()

    /** [calledAt] is [now] before the call: the counter was read somewhere inside the call, so its middle is used. */
    fun sample(result: RootResult, calledAt: Duration = now()): RootBarReadings {
        val lines = (result as? RootResult.Output)?.lines ?: return RootBarReadings(null, null)
        val (cpuLine, frameLine) = splitBarReply(lines)
        val now = calledAt + (start.elapsedNow() - calledAt) / 2
        var fps: Int? = null
        parseFrameCounter(frameLine)?.let { counter ->
            frames?.let { (before, at) -> fps = frameRate(before, counter, now - at) }
            frames = counter to now
        }
        var load: Int? = null
        parseCpuTimes(cpuLine)?.let { times ->
            cpu?.let { load = cpuLoad(it, times) }
            cpu = times
        }
        return RootBarReadings(fps, load)
    }
}
