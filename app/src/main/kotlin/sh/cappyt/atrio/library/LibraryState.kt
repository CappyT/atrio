package sh.cappyt.atrio.library

import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusGrid
import sh.cappyt.atrio.input.Outcome

const val LIBRARY_COLUMNS = 6

/** What the Library page shows: its apps in name order, the count of Hidden Apps, and the component in focus. */
data class LibraryState(
    val apps: List<AppEntry> = emptyList(),
    val hidden: Int = 0,
    val focus: String? = null,
) {
    val focusIndex: Int get() = apps.indexOfFirst { it.component == focus }.coerceAtLeast(0)

    val focused: AppEntry? get() = apps.getOrNull(focusIndex)

    /**
     * The state with a new app list. The focus stays on its app when that app is still there. When it is not,
     * the focus goes to the app that now has its place, or to the last app.
     */
    fun withApps(apps: List<AppEntry>, hidden: Int): LibraryState {
        val kept = apps.any { it.component == focus }
        val next = if (kept) focus else apps.getOrNull(FocusGrid.clamp(focusIndex, apps.size))?.component
        return LibraryState(apps, hidden, next)
    }

    /** The state with the focus on [component], when the Library has that app. */
    fun focusOn(component: String): LibraryState =
        if (apps.any { it.component == component }) copy(focus = component) else this
}

/** What the page does to the rest of the Hub. [start] returns false when the app does not start, and [notInstalled] then runs. */
class LibraryEffects(
    val start: (String) -> Boolean,
    val pin: (String) -> Unit,
    val hide: (String) -> Unit,
    val notInstalled: () -> Unit,
)

data class LibraryStep(val state: LibraryState, val outcome: Outcome)

/** The answer of the Library page to [action]. Back, home and settings keep the default of the Hub. */
fun libraryAct(state: LibraryState, action: Action, effects: LibraryEffects): LibraryStep {
    val app = state.focused
    return when (action) {
        Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight -> {
            val move = FocusGrid.move(state.focusIndex, LIBRARY_COLUMNS, state.apps.size, action)
            val next = state.apps.getOrNull(move.focus)?.component
            LibraryStep(state.copy(focus = next), if (next != state.focus) Outcome.Moved else Outcome.Silent)
        }
        Action.Confirm -> when {
            app == null -> LibraryStep(state, Outcome.NotHandled)
            effects.start(app.component) -> LibraryStep(state, Outcome.Confirmed)
            else -> {
                effects.notInstalled()
                LibraryStep(state, Outcome.Silent)
            }
        }
        Action.Options -> act(state, app, effects.pin)
        Action.Secondary -> act(state, app, effects.hide)
        else -> LibraryStep(state, Outcome.NotHandled)
    }
}

/** The actions of the legend, in its order. Open, pin and hide need an app in focus. */
fun libraryLegend(state: LibraryState): List<Action> =
    (if (state.focused != null) listOf(Action.Confirm, Action.Options, Action.Secondary) else emptyList()) +
        listOf(Action.Home, Action.Back)

private fun act(state: LibraryState, app: AppEntry?, effect: (String) -> Unit): LibraryStep {
    if (app == null) return LibraryStep(state, Outcome.NotHandled)
    effect(app.component)
    return LibraryStep(state, Outcome.Confirmed)
}
