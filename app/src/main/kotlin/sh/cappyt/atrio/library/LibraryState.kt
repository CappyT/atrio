package sh.cappyt.atrio.library

import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusGrid
import sh.cappyt.atrio.input.FocusRow
import sh.cappyt.atrio.input.Outcome

const val LIBRARY_COLUMNS = 6

/** The rows of the options panel, in their order. */
enum class LibraryOption { Pin, Hide, Profile, AppInfo }

/**
 * What the Library page shows: its apps in name order, the count of Hidden Apps, and the component in focus.
 * [panel] is the row in focus of the options panel, or null while the panel is closed.
 */
data class LibraryState(
    val apps: List<AppEntry> = emptyList(),
    val hidden: Int = 0,
    val focus: String? = null,
    val panel: Int? = null,
) {
    val focusIndex: Int get() = apps.indexOfFirst { it.component == focus }.coerceAtLeast(0)

    val focused: AppEntry? get() = apps.getOrNull(focusIndex)

    /**
     * The state with a new app list. The focus stays on its app when that app is still there. When it is not,
     * the focus goes to the app that now has its place, or to the last app, and the options panel closes.
     */
    fun withApps(apps: List<AppEntry>, hidden: Int): LibraryState {
        val kept = apps.any { it.component == focus }
        val next = if (kept) focus else apps.getOrNull(FocusGrid.clamp(focusIndex, apps.size))?.component
        return LibraryState(apps, hidden, next, panel.takeIf { kept })
    }

    /** The state with the focus on [component], when the Library has that app. */
    fun focusOn(component: String): LibraryState =
        if (apps.any { it.component == component }) copy(focus = component) else this
}

/** What the page does outside its own state after an action. */
sealed interface LibraryEffect {
    data class Start(val component: String) : LibraryEffect
    data class Pin(val component: String) : LibraryEffect
    data class Hide(val component: String) : LibraryEffect
    data class Profile(val packageName: String) : LibraryEffect
    data class AppInfo(val component: String) : LibraryEffect
}

/** The answer to an action: the new state, the outcome for the feedback, and the effect to run. */
data class LibraryStep(val state: LibraryState, val outcome: Outcome, val effect: LibraryEffect? = null)

/**
 * The answer of the Library page to [action]. Back, home and settings keep the default of the Hub, and so does the
 * secondary action, which opens the Device Panel. While the options panel is open, the page takes each action but home.
 */
fun libraryAct(state: LibraryState, action: Action): LibraryStep {
    val app = state.focused
    return when {
        // The Hub resets the stack, and the page leaves it.
        action == Action.Home -> LibraryStep(state, Outcome.NotHandled)
        state.panel != null && app != null -> panelAct(state, action, state.panel, app.component)
        else -> gridAct(state, action, app)
    }
}

/** A tap on the plate of [component]: the focus goes to it, and it confirms. */
fun LibraryState.tap(component: String): LibraryStep = touch(component, Action.Confirm)

/** A long press on the plate of [component]: the focus goes to it, and its options open. */
fun LibraryState.longPress(component: String): LibraryStep = touch(component, Action.Options)

/** A tap on the row [row] of the options panel: the focus goes to it, and it confirms. */
fun LibraryState.tapOption(row: Int): LibraryStep =
    if (panel == null || row !in LibraryOption.entries.indices) LibraryStep(this, Outcome.Silent) else libraryAct(copy(panel = row), Action.Confirm)

enum class LibraryLegend(val action: Action) {
    Open(Action.Confirm),
    Options(Action.Options),
    Device(Action.Secondary),
    Home(Action.Home),
    Back(Action.Back),
    Select(Action.Confirm),
    Close(Action.Back),
}

/** The legend names the actions that work in the current state. Open and options need an app in focus. */
fun libraryLegend(state: LibraryState): List<LibraryLegend> = when {
    state.focused == null -> listOf(LibraryLegend.Device, LibraryLegend.Home, LibraryLegend.Back)
    state.panel != null -> listOf(LibraryLegend.Select, LibraryLegend.Close)
    else -> listOf(LibraryLegend.Open, LibraryLegend.Options, LibraryLegend.Device, LibraryLegend.Home, LibraryLegend.Back)
}

private fun LibraryState.touch(component: String, action: Action): LibraryStep =
    if (panel != null || apps.none { it.component == component }) LibraryStep(this, Outcome.Silent) else libraryAct(copy(focus = component), action)

private fun gridAct(state: LibraryState, action: Action, app: AppEntry?): LibraryStep = when (action) {
    Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight -> {
        val move = FocusGrid.move(state.focusIndex, LIBRARY_COLUMNS, state.apps.size, action)
        val next = state.apps.getOrNull(move.focus)?.component
        LibraryStep(state.copy(focus = next), if (next != state.focus) Outcome.Moved else Outcome.Silent)
    }
    Action.Confirm -> if (app == null) LibraryStep(state, Outcome.NotHandled) else LibraryStep(state, Outcome.Confirmed, LibraryEffect.Start(app.component))
    Action.Options -> if (app == null) LibraryStep(state, Outcome.NotHandled) else LibraryStep(state.copy(panel = 0), Outcome.Opened)
    else -> LibraryStep(state, Outcome.NotHandled)
}

private fun panelAct(state: LibraryState, action: Action, row: Int, component: String): LibraryStep = when (action) {
    Action.MoveUp, Action.MoveDown -> {
        val to = FocusRow.clamp(if (action == Action.MoveUp) row - 1 else row + 1, LibraryOption.entries.size)
        LibraryStep(state.copy(panel = to), if (to != row) Outcome.Moved else Outcome.Silent)
    }
    Action.Confirm -> LibraryStep(
        state.copy(panel = null),
        Outcome.Confirmed,
        when (LibraryOption.entries[FocusRow.clamp(row, LibraryOption.entries.size)]) {
            LibraryOption.Pin -> LibraryEffect.Pin(component)
            LibraryOption.Hide -> LibraryEffect.Hide(component)
            LibraryOption.Profile -> LibraryEffect.Profile(component.substringBefore('/'))
            LibraryOption.AppInfo -> LibraryEffect.AppInfo(component)
        },
    )
    Action.Back -> LibraryStep(state.copy(panel = null), Outcome.Closed)
    else -> LibraryStep(state, Outcome.Silent)
}
