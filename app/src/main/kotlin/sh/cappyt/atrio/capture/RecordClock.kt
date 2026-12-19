package sh.cappyt.atrio.capture

/**
 * The timeline of one recording, in microseconds of one monotonic clock. A time inside a pause has no place in
 * the file, and each later time moves back by the paused time before it, so the file has no gap. A frame can
 * come out of the encoder after the resume with a time inside the pause: [shift] still drops it.
 */
class RecordClock(private val originUs: Long) {
    private class Pause(val start: Long, val end: Long) {
        operator fun contains(timeUs: Long) = timeUs >= start && timeUs < end
    }

    private val closed = ArrayList<Pause>()
    private var pausedSince: Long? = null

    @Synchronized
    fun pause(nowUs: Long) {
        if (pausedSince == null) pausedSince = nowUs
    }

    @Synchronized
    fun resume(nowUs: Long) {
        val since = pausedSince ?: return
        closed += Pause(since, nowUs)
        pausedSince = null
    }

    @Synchronized
    fun isPaused(timeUs: Long): Boolean = inPause(timeUs)

    /** The time in the file, or null when [timeUs] is inside a pause. */
    @Synchronized
    fun shift(timeUs: Long): Long? {
        if (inPause(timeUs)) return null
        val paused = closed.sumOf { if (it.end <= timeUs) it.end - it.start else 0L }
        return maxOf(0L, timeUs - originUs - paused)
    }

    @Synchronized
    fun recordedMillis(nowUs: Long): Long {
        val paused = closed.sumOf { it.end - it.start } + (pausedSince?.let { nowUs - it } ?: 0L)
        return maxOf(0L, nowUs - originUs - paused) / 1000
    }

    private fun inPause(timeUs: Long): Boolean =
        (pausedSince?.let { timeUs >= it } ?: false) || closed.any { timeUs in it }
}
