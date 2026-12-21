package sh.cappyt.atrio.home

import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusRow
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

/**
 * The state of the home screen. The dock holds the Pinned Apps in [pinned], as launch components, and then the
 * Library plate, at the index `pinned.size`.
 *
 * [panel] is the row in focus of the options panel, or null while the panel is closed. [moveFrom] is the place that
 * the plate in focus had when move mode started, or null outside move mode. In move mode [pinned] has the order on
 * the screen, which the store does not have yet.
 */
data class HomeState(
    val pinned: List<String> = emptyList(),
    val focus: Int = 0,
    val panel: Int? = null,
    val moveFrom: Int? = null,
) {
    /** The app in focus, or null when the Library plate has the focus. */
    val app: String? get() = pinned.getOrNull(focus)

    val options: List<PlateOption> get() = optionsFor(app != null)
}

enum class PlateOption { Move, Unpin, Hide, Profile, AppInfo, Settings }

/** The rows of the options panel. The Library plate has no panel: its options button opens the settings. */
fun optionsFor(app: Boolean): List<PlateOption> = if (app) PlateOption.entries else emptyList()

/** What the page does outside its own state after an action. */
sealed interface Effect {
    data class Start(val component: String) : Effect
    data object OpenLibrary : Effect
    data object OpenSettings : Effect
    data class Profile(val packageName: String) : Effect
    data class AppInfo(val component: String) : Effect
    data class Unpin(val component: String) : Effect
    data class Hide(val component: String) : Effect
    data class Place(val component: String, val index: Int) : Effect
}

/** The answer to an action: the new state, the outcome for the feedback, and the effect to run. */
data class Step(val state: HomeState, val outcome: Outcome, val effect: Effect? = null)

enum class LegendItem(val action: Action?) {
    Open(Action.Confirm),
    Options(Action.Options),
    Settings(Action.Options),
    Device(Action.Secondary),
    Library(Action.Library),
    Select(Action.Confirm),
    Close(Action.Back),
    Move(null),
    Keep(Action.Confirm),
    Cancel(Action.Back),
}

/** The legend names the actions that work in the current state. */
fun HomeState.legend(): List<LegendItem> = when {
    moveFrom != null -> listOf(LegendItem.Move, LegendItem.Keep, LegendItem.Cancel)
    panel != null -> listOf(LegendItem.Select, LegendItem.Close)
    app == null -> listOf(LegendItem.Open, LegendItem.Settings, LegendItem.Device)
    else -> listOf(LegendItem.Open, LegendItem.Options, LegendItem.Device, LegendItem.Library)
}

/**
 * The state after the Pinned Apps changed to [next]. The focus stays on the same plate. When its app is gone, the
 * focus goes to the plate that took its place. The order of the store ends move mode.
 */
fun HomeState.withPinned(next: List<String>): HomeState {
    if (next == pinned) return this
    val key = app
    val kept = if (key == null) next.size else next.indexOf(key)
    return HomeState(
        pinned = next,
        focus = if (kept >= 0) kept else minOf(focus, next.size),
        panel = panel.takeIf { kept >= 0 },
    )
}

/** The state with no panel and no move mode. A plate in move mode returns to its old place. */
fun HomeState.settled(): HomeState {
    val from = moveFrom ?: return copy(panel = null)
    val order = pinned.toMutableList()
    order.add(from, order.removeAt(focus))
    return HomeState(order, from)
}

/**
 * Where each plate starts its slide when the order changes from [before] to this state in move mode: its distance
 * from its new place, with a plus sign to the right. [plate] and [focused] are the widths of a plate and of the
 * plate in focus in the dock, and [gap] is the space between two plates. Empty outside move mode.
 */
fun HomeState.slideFrom(before: HomeState, plate: Float, focused: Float, gap: Float): Map<String, Float> {
    if (before.moveFrom == null || before.pinned == pinned) return emptyMap()
    // The focus stays on its plate in move mode, so each plate has one width before and after.
    val moved = app
    fun places(order: List<String>): Map<String, Float> {
        var left = 0f
        return order.associateWith { component -> left.also { left += (if (component == moved) focused else plate) + gap } }
    }
    val from = places(before.pinned)
    return buildMap {
        for ((component, place) in places(pinned)) {
            val start = from[component] ?: continue
            if (start != place) put(component, start - place)
        }
    }
}

fun HomeState.handle(action: Action): Step = when {
    // The Hub resets the stack, and the new home entry has no panel and no move.
    action == Action.Home -> Step(this, Outcome.NotHandled)
    moveFrom != null -> handleMove(action)
    panel != null -> handlePanel(action, panel)
    else -> handleDock(action)
}

/**
 * A tap on the plate at [index]: the focus goes to it, and it confirms. In move mode the plate in focus goes to
 * [index], which must be a Pinned App: the Library plate has no place to move to.
 */
fun HomeState.tap(index: Int): Step = when {
    moveFrom != null -> moveTo(index)
    index !in 0..pinned.size -> Step(this, Outcome.Silent)
    else -> copy(focus = index).handle(Action.Confirm)
}

/** A long press on the plate at [index]: the focus goes to it, and its options open. */
fun HomeState.longPress(index: Int): Step =
    if (moveFrom != null || index !in 0..pinned.size) Step(this, Outcome.Silent) else copy(focus = index).handle(Action.Options)

/** A tap on the row [row] of the options panel: the focus goes to it, and it confirms. */
fun HomeState.tapOption(row: Int): Step =
    if (panel == null || row !in options.indices) Step(this, Outcome.Silent) else copy(panel = row).handle(Action.Confirm)

/** The Pinned Apps with [component] at [index]. The store moves an app one place at a time. */
fun HubState.place(component: String, index: Int): HubState {
    val from = pinned.indexOf(component)
    if (from < 0) return this
    var state = this
    repeat(maxOf(index - from, 0)) { state = state.moveRight(component) }
    repeat(maxOf(from - index, 0)) { state = state.moveLeft(component) }
    return state
}

private fun HomeState.handleDock(action: Action): Step = when (action) {
    Action.MoveLeft, Action.MoveRight -> {
        val moved = FocusRow.move(focus, pinned.size + 1, action)
        Step(copy(focus = moved.focus), if (moved.changed) Outcome.Moved else Outcome.Silent)
    }
    Action.Confirm -> app?.let { Step(this, Outcome.Confirmed, Effect.Start(it)) } ?: Step(this, Outcome.Opened, Effect.OpenLibrary)
    Action.Options -> if (app == null) Step(this, Outcome.Opened, Effect.OpenSettings) else Step(copy(panel = 0), Outcome.Opened)
    else -> Step(this, Outcome.NotHandled)
}

private fun HomeState.handlePanel(action: Action, row: Int): Step = when (action) {
    Action.MoveUp, Action.MoveDown -> {
        val to = FocusRow.clamp(if (action == Action.MoveUp) row - 1 else row + 1, options.size)
        Step(copy(panel = to), if (to != row) Outcome.Moved else Outcome.Silent)
    }
    Action.Confirm -> run(options[FocusRow.clamp(row, options.size)])
    Action.Back -> Step(copy(panel = null), Outcome.Closed)
    else -> Step(this, Outcome.Silent)
}

private fun HomeState.run(option: PlateOption): Step {
    val closed = copy(panel = null)
    val component = app
    return when {
        option == PlateOption.Settings -> Step(closed, Outcome.Opened, Effect.OpenSettings)
        component == null -> Step(closed, Outcome.Silent)
        option == PlateOption.Move -> Step(closed.copy(moveFrom = focus), Outcome.Opened)
        option == PlateOption.Profile -> Step(closed, Outcome.Confirmed, Effect.Profile(component.substringBefore('/')))
        option == PlateOption.AppInfo -> Step(closed, Outcome.Confirmed, Effect.AppInfo(component))
        // The app leaves the dock at once: the plate does not wait for the store.
        option == PlateOption.Unpin -> Step(closed.withPinned(pinned - component), Outcome.Confirmed, Effect.Unpin(component))
        else -> Step(closed.withPinned(pinned - component), Outcome.Confirmed, Effect.Hide(component))
    }
}

private fun HomeState.moveTo(index: Int): Step {
    if (index == focus || index !in pinned.indices) return Step(this, Outcome.Silent)
    val order = pinned.toMutableList()
    order.add(index, order.removeAt(focus))
    return Step(copy(pinned = order, focus = index), Outcome.Moved)
}

private fun HomeState.handleMove(action: Action): Step = when (action) {
    Action.MoveLeft, Action.MoveRight -> {
        val to = FocusRow.move(focus, pinned.size, action).focus
        if (to == focus) {
            Step(this, Outcome.Silent)
        } else {
            val order = pinned.toMutableList()
            order[focus] = order[to]
            order[to] = pinned[focus]
            Step(copy(pinned = order, focus = to), Outcome.Moved)
        }
    }
    Action.Confirm -> Step(
        copy(moveFrom = null),
        Outcome.Confirmed,
        app?.takeIf { focus != moveFrom }?.let { Effect.Place(it, focus) },
    )
    Action.Back -> Step(settled(), Outcome.Closed)
    else -> Step(this, Outcome.Silent)
}
