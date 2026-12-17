package sh.cappyt.atrio

import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.RepeatLimit
import sh.cappyt.atrio.input.Stick

const val STICK_THRESHOLD = 0.5f

/**
 * Feeds the stick handler. The platform sends no event for a stick that does not move, so a timer calls the
 * handler again while the stick is past [STICK_THRESHOLD]. The handler decides when a repeat is due. A repeat passes
 * [limit], which the other controls share. A push or a change of direction is a new press, as a first key press is:
 * it resets the limit and runs.
 */
class StickDriver(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val run: (Action) -> Unit,
    private val limit: RepeatLimit = RepeatLimit(),
    private val stick: Stick = Stick(STICK_THRESHOLD),
    private val tickMs: Long = 10,
) {
    private var x = 0f
    private var y = 0f
    private var timer: Job? = null
    private var held: Action? = null

    /** The axis values of a motion event: [x] right is positive, [y] down is positive. */
    fun update(x: Float, y: Float) {
        this.x = x
        this.y = y
        step()
        if (abs(x) > STICK_THRESHOLD || abs(y) > STICK_THRESHOLD) {
            if (timer == null) timer = scope.launch { tick() }
        } else {
            held = null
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
        val time = now()
        val move = stick.update(x, y, time) ?: return
        if (move != held) limit.reset()
        held = move
        if (limit.allow(time)) run(move)
    }

    private fun cancelTimer() {
        timer?.cancel()
        timer = null
    }
}

/**
 * The left stick and the hat axes of the D-pad, one driver each. Both pass one [limit], so the two held together
 * move 8 times per second, not 16.
 */
class StickInput(
    scope: CoroutineScope,
    now: () -> Long,
    run: (Action) -> Unit,
    limit: RepeatLimit = RepeatLimit(),
) {
    private val stick = StickDriver(scope, now, run, limit)
    private val hat = StickDriver(scope, now, run, limit)

    fun update(stickX: Float, stickY: Float, hatX: Float, hatY: Float) {
        stick.update(stickX, stickY)
        hat.update(hatX, hatY)
    }

    /** Releases both controls. The activity calls it at pause. */
    fun stop() {
        stick.stop()
        hat.stop()
    }

    /**
     * Without the focus the window gets no more motion events: a release goes to the window that has it, so a
     * driver would repeat for ever. It starts again at the next motion event.
     */
    fun onWindowFocusChanged(hasFocus: Boolean) {
        if (!hasFocus) stop()
    }
}
