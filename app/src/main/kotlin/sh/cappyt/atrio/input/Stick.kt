package sh.cappyt.atrio.input

/** Turns the left stick into move actions: the first at once, the next after 400 ms and then every 125 ms. */
class Stick(
    private val threshold: Float = 0.5f,
    private val firstRepeatMs: Long = 400,
    private val repeatMs: Long = 125,
) {
    private var held: Action? = null
    private var nextAtMs = 0L

    /** The move to run at [nowMs] for the axis values [x] (right is positive) and [y] (down is positive), or null. */
    fun update(x: Float, y: Float, nowMs: Long): Action? {
        val direction = direction(x, y)
        if (direction == null) {
            held = null
            return null
        }
        if (direction != held) {
            held = direction
            nextAtMs = nowMs + firstRepeatMs
            return direction
        }
        if (nowMs < nextAtMs) return null
        nextAtMs = nowMs + repeatMs
        return direction
    }

    private fun direction(x: Float, y: Float): Action? {
        val ax = kotlin.math.abs(x)
        val ay = kotlin.math.abs(y)
        if (maxOf(ax, ay) <= threshold) return null
        return if (ax >= ay) {
            if (x > 0) Action.MoveRight else Action.MoveLeft
        } else {
            if (y > 0) Action.MoveDown else Action.MoveUp
        }
    }
}
