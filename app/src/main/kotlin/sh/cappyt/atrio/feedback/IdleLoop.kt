package sh.cappyt.atrio.feedback

/**
 * The time rule of the silent loop that keeps the audio output awake. A touch starts the loop when it does not run
 * and moves its end to [holdMillis] after [now]. The loop stops when [expire] runs at or after that end. The caller runs
 * [expire] by a timer at the end that the last touch set. One thread uses the object.
 */
internal class IdleLoop(
    private val holdMillis: Long,
    private val now: () -> Long,
    private val start: () -> Unit,
    private val stop: () -> Unit,
) {
    private var endMs = 0L

    var running = false
        private set

    fun touch() {
        endMs = now() + holdMillis
        if (running) return
        running = true
        start()
    }

    fun expire() {
        if (running && now() >= endMs) cancel()
    }

    fun cancel() {
        if (!running) return
        running = false
        stop()
    }
}
