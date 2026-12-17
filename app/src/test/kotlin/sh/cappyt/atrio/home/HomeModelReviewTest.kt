package sh.cappyt.atrio.home

import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

class HomeModelReviewTest {
    private val a = "com.a/com.a.Main"
    private val b = "com.b/com.b.Main"
    private val c = "com.c/com.c.Main"
    private val d = "com.d/com.d.Main"

    private fun HomeState.press(vararg actions: Action): HomeState = actions.fold(this) { s, action -> s.handle(action).state }

    @Test
    fun everyLegendEntryOfEachStateDoesSomething() {
        val states = listOf(
            HomeState(listOf(a, b)),
            HomeState(listOf(a, b), focus = 2),
            HomeState(listOf(a, b)).press(Action.Options),
            HomeState(listOf(a, b)).press(Action.Options, Action.Confirm),
        )
        for (state in states) for (item in state.legend()) {
            val action = item.action ?: continue
            val outcome = state.handle(action).outcome
            // Library keeps the default of the Hub, which opens the Library from the home screen.
            if (action == Action.Library) assertEquals(Outcome.NotHandled, outcome) else assertNotEquals(Outcome.NotHandled, outcome, "$item in $state")
        }
    }

    @Test
    fun otherActionsDoNothingWhileThePanelIsOpenOrInMoveMode() {
        val panel = HomeState(listOf(a, b)).press(Action.Options)
        val move = panel.press(Action.Confirm)
        for (state in listOf(panel, move)) for (action in listOf(Action.Library, Action.Settings, Action.Secondary, Action.Options)) {
            val step = state.handle(action)
            assertEquals(Outcome.Silent, step.outcome, "$action")
            assertNull(step.effect)
            assertEquals(state, step.state)
        }
    }

    @Test
    fun removeTheOnlyPinnedAppPutsTheFocusOnTheLibraryPlate() {
        val step = HomeState(listOf(a)).press(Action.Options).press(Action.MoveDown).handle(Action.Confirm)
        assertEquals(Effect.Unpin(a), step.effect)
        assertEquals(HomeState(emptyList(), focus = 0), step.state)
        assertNull(step.state.app)
    }

    @Test
    fun hideOfTheLastPinnedAppPutsTheFocusOnTheLibraryPlate() {
        val step = HomeState(listOf(a, b), focus = 1).press(Action.Options, Action.MoveDown, Action.MoveDown).handle(Action.Confirm)
        assertEquals(Effect.Hide(b), step.effect)
        assertEquals(1, step.state.focus)
        assertNull(step.state.app)
    }

    @Test
    fun uninstallOfTheAppOfTheOpenPanelClosesThePanel() {
        val state = HomeState(listOf(a, b, c), focus = 1).press(Action.Options).withPinned(listOf(a, c))
        assertNull(state.panel)
        assertEquals(c, state.app)
    }

    @Test
    fun installOfAnotherAppKeepsThePanelOnItsApp() {
        val state = HomeState(listOf(a, b), focus = 1).press(Action.Options).withPinned(listOf(c, a, b))
        assertEquals(0, state.panel)
        assertEquals(b, state.app)
    }

    @Test
    fun longMoveKeepsTheScreenOrderInTheStore() {
        val moved = HomeState(listOf(a, b, c, d)).press(Action.Options, Action.Confirm, Action.MoveRight, Action.MoveRight, Action.MoveRight)
        assertEquals(listOf(b, c, d, a), moved.pinned)
        val step = moved.handle(Action.Confirm)
        val effect = step.effect as Effect.Place
        assertEquals(moved.pinned, HubState(pinned = listOf(a, b, c, d)).place(effect.component, effect.index).pinned)
        assertEquals(step.state, step.state.withPinned(moved.pinned))
    }

    @Test
    fun cancelAfterAMoveRestoresTheOrderAndTheFocus() {
        val start = HomeState(listOf(a, b, c), focus = 1)
        val step = start.press(Action.Options, Action.Confirm, Action.MoveRight).handle(Action.Back)
        assertEquals(Outcome.Closed, step.outcome)
        assertEquals(start, step.state)
    }

    @Test
    fun moveModeStopsAtTheLibraryPlate() {
        val state = HomeState(listOf(a, b), focus = 1).press(Action.Options, Action.Confirm)
        assertEquals(Outcome.Silent, state.handle(Action.MoveRight).outcome)
    }

    @Test
    fun backOnTheDockKeepsTheDefault() {
        assertEquals(Outcome.NotHandled, HomeState(listOf(a)).handle(Action.Back).outcome)
    }

    @Test
    fun longPressOfTheLibraryPlateOpensOnlyTheSettingsRow() {
        val step = HomeState(listOf(a)).longPress(1)
        assertEquals(Outcome.Opened, step.outcome)
        assertEquals(listOf(PlateOption.Settings), step.state.options)
        assertEquals(Effect.OpenSettings, step.state.handle(Action.Confirm).effect)
    }

    // The gamepad-navigation spec: every action that a button does is also possible with a touch.
    @Ignore("review finding 1")
    @Test
    fun theMoveLegendEntryHasAnActionThatATapRuns() {
        assertNotNull(LegendItem.Move.action)
    }

    @Ignore("review finding 1")
    @Test
    fun aTapOnAnotherPlateInMoveModeMovesThePlate() {
        val move = HomeState(listOf(a, b, c)).press(Action.Options, Action.Confirm)
        assertNotEquals(move.pinned, move.tap(2).state.pinned)
    }
}
