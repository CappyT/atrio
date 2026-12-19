package sh.cappyt.atrio.overlay

import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

enum class OverlayPanel { Session, Device }

/** The rows of the session panel, from the top. */
enum class SessionRow { Resume, Screenshot, Record, CloseApp }

/** [focusKey] is the key of the Device Panel: a new value puts its focus on the performance row. */
data class OverlayState(
    val panel: OverlayPanel = OverlayPanel.Session,
    val row: SessionRow = SessionRow.Resume,
    val focusKey: Int = 0,
)

sealed interface OverlayEffect {
    data class Run(val row: SessionRow) : OverlayEffect
    data object Close : OverlayEffect
    data object CloseAndOpenDevicePage : OverlayEffect
}

data class OverlayHandled(val state: OverlayState, val outcome: Outcome, val effect: OverlayEffect? = null)

/** The label of the record row and the time of the recording, or null for no time. */
data class RecordRowText(val label: String, val time: String?)

/**
 * The answer of the Overlay to [action]. [device] is the handler that the Device Panel registers: it gets
 * the actions that move or confirm while the Device Panel is in focus.
 */
fun handleOverlay(action: Action, state: OverlayState, device: (Action) -> Outcome): OverlayHandled {
    val silent = OverlayHandled(state, Outcome.Silent)
    return when (action) {
        Action.Back, Action.Secondary -> OverlayHandled(state, Outcome.Closed, OverlayEffect.Close)
        Action.Settings -> silent
        else -> when (state.panel) {
            OverlayPanel.Session -> when (action) {
                Action.MoveUp, Action.MoveDown -> {
                    val to = SessionRow.entries.getOrNull(state.row.ordinal + if (action == Action.MoveUp) -1 else 1)
                    if (to == null) silent else OverlayHandled(state.copy(row = to), Outcome.Moved)
                }
                Action.Confirm ->
                    OverlayHandled(
                        state,
                        if (state.row == SessionRow.Resume) Outcome.Closed else Outcome.Confirmed,
                        OverlayEffect.Run(state.row),
                    )
                Action.Library ->
                    OverlayHandled(state.copy(panel = OverlayPanel.Device, focusKey = state.focusKey + 1), Outcome.Moved)
                else -> silent
            }
            OverlayPanel.Device -> when (action) {
                Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight, Action.Confirm ->
                    OverlayHandled(state, device(action))
                Action.Home ->
                    OverlayHandled(state.copy(panel = OverlayPanel.Session, row = SessionRow.Resume), Outcome.Moved)
                Action.Options -> OverlayHandled(state, Outcome.Opened, OverlayEffect.CloseAndOpenDevicePage)
                else -> silent
            }
        }
    }
}

/** The recorded time as `mm:ss`, and as `h:mm:ss` from one hour. */
fun recordClock(recordedMillis: Long): String {
    val seconds = recordedMillis / 1000
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    fun two(n: Long) = n.toString().padStart(2, '0')
    return if (h > 0) "$h:${two(m)}:${two(s)}" else "${two(m)}:${two(s)}"
}

fun recordRowText(recordedMillis: Long?, record: String, stop: String): RecordRowText =
    if (recordedMillis == null) RecordRowText(record, null) else RecordRowText(stop, recordClock(recordedMillis))
