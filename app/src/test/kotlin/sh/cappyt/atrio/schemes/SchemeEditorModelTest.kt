package sh.cappyt.atrio.schemes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class SchemeEditorModelTest {
    private val stick = SchemeElement.stick(SchemeInputs.LeftStick)
    private val tapA = SchemeElement.tap("A")
    private val swipeB = SchemeElement.swipe("B")

    private fun state(vararg elements: SchemeElement, stored: Boolean = false) =
        SchemeEditorModel.start(TouchScheme(elements.toList()), stored)

    private fun SchemeEditorState.on(row: SchemeRow) = copy(focus = row)

    private fun SchemeEditorState.press(vararg actions: Action) =
        actions.fold(this) { state, action -> SchemeEditorModel.handle(state, action).state }

    private fun outcome(state: SchemeEditorState, action: Action) = SchemeEditorModel.handle(state, action).outcome

    @Test
    fun aNewSchemeIsOnAndCannotBeSavedYet() {
        val start = SchemeEditorModel.start(null, stored = false)
        assertTrue(start.scheme.on)
        assertEquals(SchemeRow.Switch, start.focus)
        assertFalse(start.enabled(SchemeRow.Save))
        assertEquals(Outcome.Silent, outcome(start.on(SchemeRow.Save), Action.Confirm))
        assertFalse(SchemeRow.Remove in start.rows)
    }

    @Test
    fun theListShowsEachRowInOrder() {
        val built = listOf(BuiltInScheme("Arena", TouchScheme(listOf(stick))))
        val rows = SchemeEditorModel.withBuiltIns(state(tapA, swipeB, stored = true), built).rows
        assertEquals(
            listOf(
                SchemeRow.Switch, SchemeRow.Item(0), SchemeRow.Item(1), SchemeRow.AddTap, SchemeRow.AddSwipe, SchemeRow.AddStick,
                SchemeRow.BuiltIn(0), SchemeRow.Save, SchemeRow.Remove,
            ),
            rows,
        )
    }

    @Test
    fun theFocusStopsAtBothEnds() {
        val start = state(tapA)
        assertEquals(Outcome.Silent, outcome(start, Action.MoveUp))
        assertEquals(SchemeRow.Item(0), start.press(Action.MoveDown).focus)
        assertEquals(Outcome.Silent, outcome(start.on(SchemeRow.Save), Action.MoveDown))
    }

    @Test
    fun theSwitchTurnsOffToTheRightAndOnToTheLeft() {
        val off = state(tapA).press(Action.MoveRight)
        assertFalse(off.scheme.on)
        assertEquals(Outcome.Silent, outcome(off, Action.MoveRight))
        assertTrue(off.press(Action.MoveLeft).scheme.on)
    }

    @Test
    fun addTakesTheFirstFreeInputAndOpensTheElement() {
        val added = state(tapA).on(SchemeRow.AddSwipe).press(Action.Confirm)
        assertEquals(listOf(tapA, swipeB), added.scheme.elements)
        assertEquals(SchemePage.Element(1), added.page)
        assertEquals(SchemeRow.Input, added.focus)
        assertEquals(50, added.scheme.elements[1].width)
    }

    @Test
    fun aThirdStickIsRefused() {
        val both = state(stick, SchemeElement.stick(SchemeInputs.RightStick)).on(SchemeRow.AddStick)
        assertFalse(both.enabled(SchemeRow.AddStick))
        assertEquals(Outcome.Silent, outcome(both, Action.Confirm))
        assertTrue(both.enabled(SchemeRow.AddTap))
    }

    @Test
    fun theInputSkipsTheOnesThatAreTakenAndDoesNotWrap() {
        val open = state(tapA, swipeB).on(SchemeRow.Item(0)).press(Action.Confirm)
        assertEquals("X", open.press(Action.MoveRight).scheme.elements[0].name)
        assertEquals(Outcome.Silent, outcome(open, Action.MoveLeft))
    }

    @Test
    fun twoElementsWithOneInputKeepItUntilTheOwnerChangesOne() {
        val open = state(tapA, tapA.copy(type = 4003)).on(SchemeRow.Item(1)).press(Action.Confirm)
        assertEquals("A", SchemeEditorModel.inputs(open, 1).first())
        val changed = open.press(Action.MoveRight)
        assertEquals(listOf("A", "B"), changed.scheme.elements.map { it.name })
        assertEquals(Outcome.Silent, outcome(changed, Action.MoveLeft))
    }

    @Test
    fun anInputThatTheEditorDoesNotOfferComesFirst() {
        val open = state(SchemeElement.tap("HOME")).on(SchemeRow.Item(0)).press(Action.Confirm)
        assertEquals(listOf("HOME", "A"), SchemeEditorModel.inputs(open, 0).take(2))
        assertEquals("A", open.press(Action.MoveRight).scheme.elements[0].name)
    }

    @Test
    fun eachKindHasItsRows() {
        fun rows(element: SchemeElement) = state(element).on(SchemeRow.Item(0)).press(Action.Confirm).rows
        assertEquals(listOf(SchemeRow.Input, SchemeRow.Place, SchemeRow.RemoveElement), rows(tapA))
        assertEquals(
            listOf(SchemeRow.Input, SchemeRow.Direction, SchemeRow.Length, SchemeRow.Place, SchemeRow.RemoveElement),
            rows(swipeB),
        )
        assertEquals(listOf(SchemeRow.Input, SchemeRow.Size, SchemeRow.Place, SchemeRow.RemoveElement), rows(stick))
        assertEquals(rows(tapA), rows(SchemeElement(isStick = false, name = "Y", type = 5003)))
    }

    @Test
    fun theDirectionFollowsTheFourTypes() {
        val open = state(swipeB).on(SchemeRow.Item(0)).press(Action.Confirm).on(SchemeRow.Direction)
        assertEquals(SchemeTypes.SwipeRight, open.press(Action.MoveRight, Action.MoveRight, Action.MoveRight).scheme.elements[0].type)
        assertEquals(Outcome.Silent, outcome(open, Action.MoveLeft))
    }

    @Test
    fun aSliderGoesToTheNextStepAndStopsAtItsEnds() {
        fun size(radius: Int, action: Action) =
            state(stick.copy(radius = radius)).on(SchemeRow.Item(0)).press(Action.Confirm).on(SchemeRow.Size).press(action)
                .scheme.elements[0].radius
        assertEquals(2000, size(1879, Action.MoveRight))
        assertEquals(1750, size(1879, Action.MoveLeft))
        assertEquals(1500, size(1750, Action.MoveLeft))
        assertEquals(4500, size(4500, Action.MoveRight))
        assertEquals(500, size(500, Action.MoveLeft))
        assertEquals(500, size(0, Action.MoveRight))

        val length = state(swipeB).on(SchemeRow.Item(0)).press(Action.Confirm).on(SchemeRow.Length)
        assertEquals(60, length.press(Action.MoveRight).scheme.elements[0].width)
        assertEquals(40, length.press(Action.MoveLeft).scheme.elements[0].width)
    }

    @Test
    fun placeMovesTheMarkerAndOnlyConfirmKeepsIt() {
        val placing = state(tapA).on(SchemeRow.Item(0)).press(Action.Confirm).on(SchemeRow.Place).press(Action.Confirm)
        assertEquals(SchemePage.Place(0, 5000, 5000), placing.page)
        val moved = placing.press(Action.MoveRight, Action.MoveRight, Action.MoveUp)
        assertEquals(5200 to 4900, moved.shown[0].let { it.x to it.y })
        assertEquals(tapA, moved.scheme.elements[0])

        val kept = moved.press(Action.Confirm)
        assertEquals(5200 to 4900, kept.scheme.elements[0].let { it.x to it.y })
        assertEquals(SchemePage.Element(0) to SchemeRow.Place, kept.page to kept.focus)

        val left = moved.press(Action.Back)
        assertEquals(tapA, left.scheme.elements[0])
        assertEquals(SchemePage.Element(0) to SchemeRow.Place, left.page to left.focus)
    }

    @Test
    fun theMarkerStopsAtTheEdgeOfTheScreen() {
        val placing = state(tapA.at(9950, 0)).on(SchemeRow.Item(0)).press(Action.Confirm).on(SchemeRow.Place).press(Action.Confirm)
        val edge = placing.press(Action.MoveRight)
        assertEquals(SchemePage.Place(0, 9999, 0), edge.page)
        assertEquals(Outcome.Silent, outcome(edge, Action.MoveRight))
        assertEquals(Outcome.Silent, outcome(edge, Action.MoveUp))
        assertEquals(SchemePage.Place(0, 0, 9999), SchemeEditorModel.touch(edge, -4, 12000).page)
        assertEquals(state(tapA), SchemeEditorModel.touch(state(tapA), 1, 1))
    }

    @Test
    fun removeElementReturnsToTheSameRowOrToAddTap() {
        val first = state(tapA, swipeB).on(SchemeRow.Item(0)).press(Action.Confirm).on(SchemeRow.RemoveElement).press(Action.Confirm)
        assertEquals(listOf(swipeB), first.scheme.elements)
        assertEquals(SchemePage.List to SchemeRow.Item(0), first.page to first.focus)
        val last = first.press(Action.Confirm).on(SchemeRow.RemoveElement).press(Action.Confirm)
        assertEquals(SchemeRow.AddTap, last.focus)
    }

    @Test
    fun aBuiltInSchemeReplacesTheElementsAndKeepsTheSwitch() {
        val other = SchemeElement(isStick = false, name = "R1", type = 5003, radius = 2000)
        val off = SchemeEditorModel.withBuiltIns(state(tapA).press(Action.MoveRight), listOf(BuiltInScheme("Arena", TouchScheme(listOf(other)))))
        val handled = SchemeEditorModel.handle(off.on(SchemeRow.BuiltIn(0)), Action.Confirm)
        assertEquals(TouchScheme(listOf(other), on = false), handled.state.scheme)
        assertEquals(SchemeRow.Switch, handled.state.focus)
        assertNull(handled.effect)
    }

    @Test
    fun theLateBuiltInRowsKeepTheFocusAndThePage() {
        val open = state(tapA).on(SchemeRow.Save)
        val late = SchemeEditorModel.withBuiltIns(open, listOf(BuiltInScheme("Arena", TouchScheme(listOf(stick)))))
        assertEquals(SchemeRow.Save, late.focus)
        assertEquals(open.scheme, late.scheme)
    }

    @Test
    fun saveStaysAndRemoveAsksTheHost() {
        val saved = SchemeEditorModel.handle(state(tapA).on(SchemeRow.Save), Action.Confirm)
        assertEquals(SchemeEffect.Save(TouchScheme(listOf(tapA))), saved.effect)
        assertEquals(SchemeRow.Save, saved.state.focus)
        assertTrue(SchemeRow.Remove in saved.state.rows)
        assertEquals(SchemeEffect.Remove, SchemeEditorModel.handle(saved.state.on(SchemeRow.Remove), Action.Confirm).effect)
    }

    @Test
    fun backLeavesTheElementThenTheEditor() {
        val open = state(tapA, swipeB).on(SchemeRow.Item(1)).press(Action.Confirm)
        val list = SchemeEditorModel.handle(open, Action.Back)
        assertEquals(Outcome.Closed, list.outcome)
        assertEquals(SchemePage.List to SchemeRow.Item(1), list.state.page to list.state.focus)
        assertEquals(Outcome.NotHandled, outcome(list.state, Action.Back))
    }

    @Test
    fun theOtherButtonsDoNothing() {
        val open = state(tapA)
        for (action in listOf(Action.Options, Action.Secondary, Action.Library, Action.Home, Action.Settings)) {
            assertEquals(SchemeHandled(open, Outcome.Silent), SchemeEditorModel.handle(open, action))
        }
    }
}
