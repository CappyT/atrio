package sh.cappyt.atrio

import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Stick

const val STICK_THRESHOLD = 0.5f

/**
 * Feeds the stick handler. The platform sends no event for a stick that does not move, so a timer calls the
 * handler again while the stick is past [STICK_THRESHOLD]. The handler decides when a repeat is due.
 */
class StickDriver(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val run: (Action) -> Unit,
    private val stick: Stick = Stick(STICK_THRESHOLD),
    private val tickMs: Long = 20,
) {
    private var x = 0f
    private var y = 0f
    private var timer: Job? = null

    /** The axis values of a motion event: [x] right is positive, [y] down is positive. */
    fun update(x: Float, y: Float) {
        this.x = x
        this.y = y
        step()
        if (abs(x) > STICK_THRESHOLD || abs(y) > STICK_THRESHOLD) {
            if (timer == null) timer = scope.launch { tick() }
        } else {
            cancelTimer()
        }
    }

    /** Releases the stick and stops the timer. */
    fun stop() = update(0f, 0f)

    private suspend fun tick() {
        while (true) {
            delay(tickMs)
            step()
        }
    }

    private fun step() {
        stick.update(x, y, now())?.let(run)
    }

    private fun cancelTimer() {
        timer?.cancel()
        timer = null
    }
}
