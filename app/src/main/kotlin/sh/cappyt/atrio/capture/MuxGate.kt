package sh.cappyt.atrio.capture

/**
 * Holds the samples that come before the muxer starts, and gives them to [write] in order when the last
 * track is announced. The muxer starts only when each track has its format, and the first sample of a track can
 * come before that.
 */
class MuxGate<S>(
    private val tracks: Int,
    private val start: () -> Unit,
    private val write: (sample: S) -> Unit,
) {
    private val waiting = ArrayList<S>()
    private var announced = 0
    private var started = false

    @Synchronized
    fun announceTrack() {
        if (started || ++announced < tracks) return
        started = true
        start()
        waiting.forEach(write)
        waiting.clear()
    }

    @Synchronized
    fun add(sample: S) {
        if (started) write(sample) else waiting += sample
    }

    @Synchronized
    fun isStarted(): Boolean = started
}
