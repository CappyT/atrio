package sh.cappyt.atrio.overlay

import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

enum class OverlayPanel { Session, Device }

/** The rows of the session panel that the service runs. */
enum class SessionRow { Resume, Screenshot, Record, CloseApp }

/** The rows of the session panel, from the top. Edit profile and touch scheme open an editor: the service runs nothing for them. */
enum class PanelRow {
    Resume,
    Screenshot,
    Record,
    EditProfile,
    TouchScheme,
    CloseApp,
    ;

    /** The row that the service runs, or null for a row that opens an editor. */
    val session: SessionRow?
        get() = when (this) {
            Resume -> SessionRow.Resume
            Screenshot -> SessionRow.Screenshot
            Record -> SessionRow.Record
            EditProfile, TouchScheme -> null
            CloseApp -> SessionRow.CloseApp
        }
}

/**
 * [focusKey] is the key of the Device Panel: a new value puts its focus on the performance row. With [editor] true the
 * profile editor shows in place of the session panel, and the session panel has no focus of its own. With [scheme] true
 * the scheme editor shows in place of both panels.
 */
data class OverlayState(
    val panel: OverlayPanel = OverlayPanel.Session,
    val row: PanelRow = PanelRow.Resume,
    val focusKey: Int = 0,
    val editor: Boolean = false,
    val scheme: Boolean = false,
)

sealed interface OverlayEffect {
    data class Run(val row: SessionRow) : OverlayEffect
    data object Close : OverlayEffect
    data object CloseAndOpenDevicePage : OverlayEffect
}

data class OverlayHandled(val state: OverlayState, val outcome: Outcome, val effect: OverlayEffect? = null)

/**
 * The answer of the Overlay to [action]. [device] is the handler that the Device Panel registers: it gets
 * the actions that move or confirm while the Device Panel is in focus. [editor] gets them while the profile editor
 * is in focus. A confirm on the edit profile row returns the state with [OverlayState.editor] true and no effect:
 * the host opens the editor. The touch scheme row does the same with [OverlayState.scheme], and [schemeEditor] then gets
 * each action: an action that it does not handle closes it.
 */
fun handleOverlay(
    action: Action,
    state: OverlayState,
    device: (Action) -> Outcome,
    editor: (Action) -> Outcome = { Outcome.NotHandled },
    schemeEditor: (Action) -> Outcome = { Outcome.NotHandled },
): OverlayHandled {
    if (state.scheme) {
        val outcome = schemeEditor(action)
        if (outcome != Outcome.NotHandled) return OverlayHandled(state, outcome)
        return OverlayHandled(state.copy(scheme = false, row = PanelRow.TouchScheme), Outcome.Closed)
    }
    val silent = OverlayHandled(state, Outcome.Silent)
    val toDevice = OverlayHandled(state.copy(panel = OverlayPanel.Device, focusKey = state.focusKey + 1), Outcome.Moved)
    return when (action) {
        Action.Back ->
            if (state.editor && state.panel == OverlayPanel.Session) {
                OverlayHandled(state.copy(editor = false, row = PanelRow.EditProfile), Outcome.Closed)
            } else {
                OverlayHandled(state, Outcome.Closed, OverlayEffect.Close)
            }
        Action.Secondary -> OverlayHandled(state, Outcome.Closed, OverlayEffect.Close)
        Action.Options -> OverlayHandled(state, Outcome.Opened, OverlayEffect.CloseAndOpenDevicePage)
        Action.Settings -> silent
        else -> when (state.panel) {
            OverlayPanel.Session -> if (state.editor) {
                when (action) {
                    Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight, Action.Confirm ->
                        OverlayHandled(state, editor(action))
                    Action.Library -> toDevice
                    else -> silent
                }
            } else {
                when (action) {
                    Action.MoveUp, Action.MoveDown -> {
                        val to = PanelRow.entries.getOrNull(state.row.ordinal + if (action == Action.MoveUp) -1 else 1)
                        if (to == null) silent else OverlayHandled(state.copy(row = to), Outcome.Moved)
                    }
                    Action.Confirm -> {
                        val run = state.row.session
                        when {
                            state.row == PanelRow.TouchScheme -> OverlayHandled(state.copy(scheme = true), Outcome.Confirmed)
                            run == null -> OverlayHandled(state.copy(editor = true), Outcome.Confirmed)
                            run == SessionRow.Resume -> OverlayHandled(state, Outcome.Closed, OverlayEffect.Run(run))
                            else -> OverlayHandled(state, Outcome.Confirmed, OverlayEffect.Run(run))
                        }
                    }
                    Action.Library -> toDevice
                    else -> silent
                }
            }
            OverlayPanel.Device -> when (action) {
                Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight, Action.Confirm ->
                    OverlayHandled(state, device(action))
                Action.Home -> OverlayHandled(
                    if (state.editor) state.copy(panel = OverlayPanel.Session) else state.copy(panel = OverlayPanel.Session, row = PanelRow.Resume),
                    Outcome.Moved,
                )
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

/** The label of the record row. The time of the recording shows in the readings bar. */
fun recordRowLabel(recordedMillis: Long?, record: String, stop: String): String = if (recordedMillis == null) record else stop
