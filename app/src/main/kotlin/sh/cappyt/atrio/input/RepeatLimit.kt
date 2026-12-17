package sh.cappyt.atrio.input

/** Limits moves to 8 a second, whatever the rate of the repeat events of the platform. */
class RepeatLimit(private val intervalMs: Long = 125) {
    private var lastMs: Long? = null

    /** True when a move may run at [nowMs]. The first call after a reset passes at once. */
    fun allow(nowMs: Long): Boolean {
        val last = lastMs
        if (last != null && nowMs - last < intervalMs) return false
        lastMs = nowMs
        return true
    }

    fun reset() {
        lastMs = null
    }
}
