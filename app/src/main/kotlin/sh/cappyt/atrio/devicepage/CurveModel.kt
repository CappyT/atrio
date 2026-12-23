package sh.cappyt.atrio.devicepage

import sh.cappyt.atrio.device.FanCurve
import sh.cappyt.atrio.driver.EqualizerRules
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

/** The two curves that the page can edit. [lowest] and [highest] are the ends of a column. */
enum class CurveKind(val control: Control, val default: List<Int>, val lowest: Int, val highest: Int) {
    Fan(Control.FanCurve, FanCurve.Default.shares, 0, 100),
    Equalizer(Control.EqualizerCurve, List(EqualizerRules.Frequencies.size) { 0 }, -EqualizerRules.MaxGain, EqualizerRules.MaxGain),
}

/**
 * An open curve: its [values], one for each column, and the column with the focus. [grabbed] holds the values from the
 * start of a touch.
 */
data class CurveState(val kind: CurveKind, val values: List<Int>, val column: Int = 0, val grabbed: List<Int>? = null)

/** [state] is null when the curve closes. */
data class CurveHandled(val state: CurveState?, val outcome: Outcome)

fun CurveState.moved(steps: Int): CurveState = copy(
    values = when (kind) {
        CurveKind.Fan -> FanCurve(values).moved(column, steps).shares
        CurveKind.Equalizer -> values.mapIndexed { index, value ->
            if (index == column) (value + steps).coerceIn(kind.lowest, kind.highest) else value
        }
    },
)

/**
 * A touch in [column] at [share] of its height, 0 at the bottom. Each place of one gesture counts from the curve at its
 * [first] touch, so a finger that passes a low place does not pull the other points down with it.
 */
fun CurveState.touched(column: Int, share: Float, first: Boolean): CurveState {
    val from = if (first) values else grabbed ?: values
    val at = copy(values = from, column = column.coerceIn(values.indices), grabbed = from)
    val asked = kind.lowest + (kind.highest - kind.lowest) * share.coerceIn(0f, 1f)
    val step = if (kind == CurveKind.Fan) FanCurve.STEP else 1
    return at.moved(Math.round((asked - at.values[at.column]) / step))
}

/** Left and right choose a column, up and down change it, Y restores the default and Back closes the curve. */
fun handleCurve(action: Action, state: CurveState): CurveHandled {
    fun to(next: CurveState) = CurveHandled(next, if (next == state) Outcome.Silent else Outcome.Moved)
    return when (action) {
        Action.MoveLeft -> to(state.copy(column = (state.column - 1).coerceAtLeast(0)))
        Action.MoveRight -> to(state.copy(column = (state.column + 1).coerceAtMost(state.values.lastIndex)))
        Action.MoveUp -> to(state.moved(1))
        Action.MoveDown -> to(state.moved(-1))
        Action.Secondary -> {
            val next = state.copy(values = state.kind.default)
            CurveHandled(next, if (next == state) Outcome.Silent else Outcome.Confirmed)
        }
        Action.Back -> CurveHandled(null, Outcome.Closed)
        else -> CurveHandled(state, Outcome.Silent)
    }
}
