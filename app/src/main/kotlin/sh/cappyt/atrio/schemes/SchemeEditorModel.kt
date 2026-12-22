package sh.cappyt.atrio.schemes

import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

sealed interface SchemePage {
    data object List : SchemePage

    data class Element(val index: Int) : SchemePage

    /** The marker of the element has the focus. [x] and [y] are its place in work. */
    data class Place(val index: Int, val x: Int, val y: Int) : SchemePage
}

sealed interface SchemeRow {
    data object Switch : SchemeRow

    data class Item(val index: Int) : SchemeRow

    data object AddTap : SchemeRow

    data object AddSwipe : SchemeRow

    data object AddStick : SchemeRow

    data class BuiltIn(val index: Int) : SchemeRow

    data object Save : SchemeRow

    data object Remove : SchemeRow

    data object Input : SchemeRow

    data object Direction : SchemeRow

    data object Length : SchemeRow

    data object Size : SchemeRow

    data object Place : SchemeRow

    data object RemoveElement : SchemeRow
}

data class SchemeEditorState(
    val scheme: TouchScheme,
    val stored: Boolean,
    val builtIns: List<BuiltInScheme> = emptyList(),
    val page: SchemePage = SchemePage.List,
    val focus: SchemeRow = SchemeRow.Switch,
) {
    /** The rows of the page, in order. The page Place has none. */
    val rows: List<SchemeRow>
        get() = when (page) {
            SchemePage.List -> buildList {
                add(SchemeRow.Switch)
                scheme.elements.indices.forEach { add(SchemeRow.Item(it)) }
                add(SchemeRow.AddTap)
                add(SchemeRow.AddSwipe)
                add(SchemeRow.AddStick)
                builtIns.indices.forEach { add(SchemeRow.BuiltIn(it)) }
                add(SchemeRow.Save)
                if (stored) add(SchemeRow.Remove)
            }
            is SchemePage.Element -> buildList {
                add(SchemeRow.Input)
                when (scheme.elements[page.index].kind) {
                    ElementKind.Swipe -> {
                        add(SchemeRow.Direction)
                        add(SchemeRow.Length)
                    }
                    ElementKind.Stick -> add(SchemeRow.Size)
                    ElementKind.Tap, ElementKind.Other -> Unit
                }
                add(SchemeRow.Place)
                add(SchemeRow.RemoveElement)
            }
            is SchemePage.Place -> emptyList()
        }

    /** The element in work, or null on the page List. */
    val current: Int?
        get() = when (page) {
            SchemePage.List -> null
            is SchemePage.Element -> page.index
            is SchemePage.Place -> page.index
        }

    /** The elements as the markers show them: the element in work is at its place in work. */
    val shown: List<SchemeElement>
        get() = if (page is SchemePage.Place) replaced(page.index) { it.at(page.x, page.y) }.scheme.elements else scheme.elements

    fun enabled(row: SchemeRow): Boolean = when (row) {
        SchemeRow.AddTap, SchemeRow.AddSwipe -> freeInput(SchemeInputs.Keys) != null
        SchemeRow.AddStick -> freeInput(SchemeInputs.Sticks) != null
        SchemeRow.Save -> scheme.elements.isNotEmpty()
        else -> true
    }

    internal fun freeInput(all: List<String>): String? = all.firstOrNull { name -> scheme.elements.none { it.name == name } }

    internal fun replaced(index: Int, change: (SchemeElement) -> SchemeElement): SchemeEditorState =
        copy(scheme = scheme.copy(elements = scheme.elements.mapIndexed { i, item -> if (i == index) change(item) else item }))
}

sealed interface SchemeEffect {
    data class Save(val scheme: TouchScheme) : SchemeEffect

    data object Remove : SchemeEffect
}

data class SchemeHandled(val state: SchemeEditorState, val outcome: Outcome, val effect: SchemeEffect? = null)

object SchemeEditorModel {
    val Lengths = 20..300
    const val LengthStep = 10
    val StickRadii = 500..4500
    const val StickRadiusStep = 250
    private const val PLACE_STEP = 100

    fun start(work: TouchScheme?, stored: Boolean): SchemeEditorState = SchemeEditorState(work ?: TouchScheme.Empty, stored)

    /** The built-in schemes can come after the editor opened. The work, the page and the focus stay. */
    fun withBuiltIns(state: SchemeEditorState, builtIns: List<BuiltInScheme>): SchemeEditorState = state.copy(builtIns = builtIns)

    /**
     * The inputs that the element at [index] can take: the free ones and its own. A built-in scheme can hold an input
     * that the editor does not offer: it comes first.
     */
    fun inputs(state: SchemeEditorState, index: Int): List<String> {
        val element = state.scheme.elements[index]
        val all = if (element.isStick) SchemeInputs.Sticks else SchemeInputs.Keys
        val free = all.filter { name -> name == element.name || state.scheme.elements.none { it.name == name } }
        return if (element.name in free) free else listOf(element.name) + free
    }

    fun handle(state: SchemeEditorState, action: Action): SchemeHandled = when (state.page) {
        is SchemePage.Place -> place(state, state.page, action)
        else -> when (action) {
            Action.MoveUp -> move(state, -1)
            Action.MoveDown -> move(state, 1)
            Action.MoveLeft -> change(state, -1)
            Action.MoveRight -> change(state, 1)
            Action.Confirm -> confirm(state)
            Action.Back -> if (state.page is SchemePage.Element) {
                SchemeHandled(state.copy(page = SchemePage.List, focus = SchemeRow.Item(state.page.index)), Outcome.Closed)
            } else {
                SchemeHandled(state, Outcome.NotHandled)
            }
            else -> refused(state)
        }
    }

    /** A touch on the page Place: the marker goes to the finger. */
    fun touch(state: SchemeEditorState, x: Int, y: Int): SchemeEditorState {
        val page = state.page as? SchemePage.Place ?: return state
        return state.copy(page = page.copy(x = x.coerceIn(0, SchemeElement.Max), y = y.coerceIn(0, SchemeElement.Max)))
    }

    private fun refused(state: SchemeEditorState) = SchemeHandled(state, Outcome.Silent)

    private fun move(state: SchemeEditorState, direction: Int): SchemeHandled {
        val rows = state.rows
        val to = rows.getOrNull(rows.indexOf(state.focus) + direction) ?: return refused(state)
        return SchemeHandled(state.copy(focus = to), Outcome.Moved)
    }

    private fun change(state: SchemeEditorState, direction: Int): SchemeHandled {
        if (state.focus == SchemeRow.Switch) {
            val on = direction < 0
            if (state.scheme.on == on) return refused(state)
            return SchemeHandled(state.copy(scheme = state.scheme.copy(on = on)), Outcome.Confirmed)
        }
        val index = state.current ?: return refused(state)
        val element = state.scheme.elements[index]
        return when (state.focus) {
            SchemeRow.Input -> {
                val choices = inputs(state, index)
                val name = choices.getOrNull(choices.indexOf(element.name) + direction) ?: return refused(state)
                SchemeHandled(state.replaced(index) { it.copy(name = name) }, Outcome.Confirmed)
            }
            SchemeRow.Direction -> {
                val type = SchemeTypes.Swipes.getOrNull(SchemeTypes.Swipes.indexOf(element.type) + direction) ?: return refused(state)
                SchemeHandled(state.replaced(index) { it.copy(type = type) }, Outcome.Confirmed)
            }
            SchemeRow.Length -> slide(state, element.width, direction, Lengths, LengthStep) { value ->
                state.replaced(index) { it.copy(width = value) }
            }
            SchemeRow.Size -> slide(state, element.radius, direction, StickRadii, StickRadiusStep) { value ->
                state.replaced(index) { it.copy(radius = value) }
            }
            else -> refused(state)
        }
    }

    /** The next step in [direction]. A value between two steps goes to the one that is nearest in that direction. */
    private fun slide(
        state: SchemeEditorState,
        value: Int,
        direction: Int,
        range: IntRange,
        step: Int,
        set: (Int) -> SchemeEditorState,
    ): SchemeHandled {
        val next = if (direction > 0) Math.floorDiv(value, step) * step + step else Math.floorDiv(value - 1, step) * step
        val to = next.coerceIn(range)
        return if (to == value) refused(state) else SchemeHandled(set(to), Outcome.Moved)
    }

    private fun confirm(state: SchemeEditorState): SchemeHandled {
        val row = state.focus
        if (!state.enabled(row)) return refused(state)
        fun done(next: SchemeEditorState, effect: SchemeEffect? = null) = SchemeHandled(next, Outcome.Confirmed, effect)
        return when (row) {
            is SchemeRow.Item -> done(state.copy(page = SchemePage.Element(row.index), focus = SchemeRow.Input))
            SchemeRow.AddTap -> done(added(state, SchemeInputs.Keys, SchemeElement::tap))
            SchemeRow.AddSwipe -> done(added(state, SchemeInputs.Keys, SchemeElement::swipe))
            SchemeRow.AddStick -> done(added(state, SchemeInputs.Sticks, SchemeElement::stick))
            is SchemeRow.BuiltIn -> done(
                state.copy(
                    scheme = state.scheme.copy(elements = state.builtIns[row.index].scheme.elements),
                    focus = SchemeRow.Switch,
                ),
            )
            SchemeRow.Save -> done(state.copy(stored = true), SchemeEffect.Save(state.scheme))
            SchemeRow.Remove -> done(state, SchemeEffect.Remove)
            SchemeRow.Place -> {
                val index = checkNotNull(state.current)
                val element = state.scheme.elements[index]
                done(state.copy(page = SchemePage.Place(index, element.x, element.y)))
            }
            SchemeRow.RemoveElement -> {
                val index = checkNotNull(state.current)
                val left = state.scheme.elements.filterIndexed { i, _ -> i != index }
                val focus = if (index in left.indices) SchemeRow.Item(index) else SchemeRow.AddTap
                done(state.copy(scheme = state.scheme.copy(elements = left), page = SchemePage.List, focus = focus))
            }
            SchemeRow.Switch, SchemeRow.Input, SchemeRow.Direction, SchemeRow.Length, SchemeRow.Size -> refused(state)
        }
    }

    private fun added(state: SchemeEditorState, inputs: List<String>, make: (String) -> SchemeElement): SchemeEditorState {
        val elements = state.scheme.elements + make(checkNotNull(state.freeInput(inputs)))
        return state.copy(
            scheme = state.scheme.copy(elements = elements),
            page = SchemePage.Element(elements.lastIndex),
            focus = SchemeRow.Input,
        )
    }

    private fun place(state: SchemeEditorState, page: SchemePage.Place, action: Action): SchemeHandled {
        fun step(dx: Int, dy: Int): SchemeHandled {
            val next = touch(state, page.x + dx * PLACE_STEP, page.y + dy * PLACE_STEP)
            return if (next == state) refused(state) else SchemeHandled(next, Outcome.Moved)
        }
        val back = state.copy(page = SchemePage.Element(page.index), focus = SchemeRow.Place)
        return when (action) {
            Action.MoveUp -> step(0, -1)
            Action.MoveDown -> step(0, 1)
            Action.MoveLeft -> step(-1, 0)
            Action.MoveRight -> step(1, 0)
            Action.Confirm -> SchemeHandled(back.replaced(page.index) { it.at(page.x, page.y) }, Outcome.Confirmed)
            Action.Back -> SchemeHandled(back, Outcome.Closed)
            else -> refused(state)
        }
    }
}
