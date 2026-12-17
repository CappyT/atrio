package sh.cappyt.atrio.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.apps.joinLevels
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

class LibraryStateTest {
    private fun apps(count: Int) = List(count) { AppEntry("p$it/.Main", "App %02d".format(it)) }

    private fun state(count: Int, focus: Int = 0, hidden: Int = 0) =
        LibraryState().withApps(apps(count), hidden).let { it.focusOn(it.apps[focus].component) }

    private class Calls {
        val log = mutableListOf<String>()
        var starts = true
        val effects = LibraryEffects(
            start = { log += "start $it"; starts },
            pin = { log += "pin $it" },
            hide = { log += "hide $it" },
            notInstalled = { log += "notInstalled" },
        )
    }

    // The page as it runs: the store holds the levels, and each change of the levels gives a new app list.
    private class Page(private val installed: List<AppEntry>, var store: HubState = HubState()) {
        var state = LibraryState()
        val effects = LibraryEffects(
            start = { true },
            pin = { component -> store = store.pin(component); load() },
            hide = { component -> store = store.hide(component); load() },
            notInstalled = {},
        )

        init {
            load()
        }

        fun load() {
            val lists = joinLevels(installed, store)
            state = state.withApps(lists.library, lists.hidden.size)
        }

        fun act(action: Action): Outcome {
            val step = libraryAct(state, action, effects)
            // Only a move changes the state of the step. A pin or a hide changes it through the new app list.
            if (step.outcome == Outcome.Moved) state = step.state
            return step.outcome
        }
    }

    @Test
    fun countsAreTheLibraryAndTheHiddenApps() {
        val installed = apps(20)
        val store = HubState(
            pinned = installed.take(5).map { it.component },
            hidden = installed.takeLast(6).mapTo(hashSetOf()) { it.component },
        )
        val page = Page(installed, store)
        assertEquals(9, page.state.apps.size)
        assertEquals(6, page.state.hidden)
        assertEquals(installed.subList(5, 14), page.state.apps)
    }

    @Test
    fun firstListPutsTheFocusOnTheFirstApp() {
        val loaded = LibraryState().withApps(apps(3), 0)
        assertEquals("p0/.Main", loaded.focus)
        assertEquals(0, loaded.focusIndex)
    }

    @Test
    fun savedFocusReturnsWithTheFirstList() {
        assertEquals("p2/.Main", LibraryState(focus = "p2/.Main").withApps(apps(3), 0).focus)
    }

    @Test
    fun emptyLibraryHasNoFocus() {
        val empty = LibraryState(focus = "p2/.Main").withApps(emptyList(), 4)
        assertNull(empty.focus)
        assertNull(empty.focused)
        assertEquals(4, empty.hidden)
    }

    @Test
    fun focusStaysOnItsAppWhenTheListChanges() {
        val before = state(8, focus = 5)
        val after = before.withApps(apps(8).drop(2), 0)
        assertEquals("p5/.Main", after.focus)
        assertEquals(3, after.focusIndex)
    }

    @Test
    fun pinMovesTheFocusToTheNextApp() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        assertEquals(Outcome.Confirmed, page.act(Action.Options))
        assertEquals(listOf("p3/.Main"), page.store.pinned)
        assertEquals("p4/.Main", page.state.focus)
        assertEquals(3, page.state.focusIndex)
        assertEquals(7, page.state.apps.size)
    }

    @Test
    fun pinnedAppIsTheLastPinnedApp() {
        val installed = apps(8)
        val page = Page(installed, HubState(pinned = listOf("p6/.Main", "p0/.Main")))
        page.state = page.state.focusOn("p3/.Main")
        page.act(Action.Options)
        assertEquals(listOf("p6/.Main", "p0/.Main", "p3/.Main"), page.store.pinned)
    }

    @Test
    fun hideMovesTheFocusToTheNextAppAndCountsIt() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        assertEquals(Outcome.Confirmed, page.act(Action.Secondary))
        assertEquals(setOf("p3/.Main"), page.store.hidden)
        assertEquals("p4/.Main", page.state.focus)
        assertEquals(1, page.state.hidden)
        assertEquals(7, page.state.apps.size)
    }

    @Test
    fun hideOfTheLastAppMovesTheFocusToTheNewLastApp() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p7/.Main")
        page.act(Action.Secondary)
        assertEquals("p6/.Main", page.state.focus)
    }

    @Test
    fun pinOfTheOnlyAppLeavesNoFocus() {
        val page = Page(apps(1))
        page.act(Action.Options)
        assertNull(page.state.focus)
        assertEquals(Outcome.NotHandled, page.act(Action.Options))
        assertEquals(Outcome.NotHandled, page.act(Action.Secondary))
        assertEquals(Outcome.NotHandled, page.act(Action.Confirm))
        assertEquals(Outcome.Silent, page.act(Action.MoveDown))
    }

    @Test
    fun movesInSixColumns() {
        val calls = Calls()
        val right = libraryAct(state(14), Action.MoveRight, calls.effects)
        assertEquals(LibraryStep(state(14, focus = 1), Outcome.Moved), right)
        val down = libraryAct(state(14, focus = 1), Action.MoveDown, calls.effects)
        assertEquals(LibraryStep(state(14, focus = 7), Outcome.Moved), down)
        val up = libraryAct(state(14, focus = 7), Action.MoveUp, calls.effects)
        assertEquals(LibraryStep(state(14, focus = 1), Outcome.Moved), up)
        assertEquals(emptyList(), calls.log)
    }

    @Test
    fun moveStopsAtTheEdges() {
        val calls = Calls()
        assertEquals(LibraryStep(state(14), Outcome.Silent), libraryAct(state(14), Action.MoveLeft, calls.effects))
        assertEquals(LibraryStep(state(14), Outcome.Silent), libraryAct(state(14), Action.MoveUp, calls.effects))
        assertEquals(
            LibraryStep(state(14, focus = 5), Outcome.Silent),
            libraryAct(state(14, focus = 5), Action.MoveRight, calls.effects),
        )
        assertEquals(
            LibraryStep(state(14, focus = 13), Outcome.Silent),
            libraryAct(state(14, focus = 13), Action.MoveDown, calls.effects),
        )
    }

    @Test
    fun moveDownIntoAMissingCellGoesToTheLastApp() {
        val step = libraryAct(state(14, focus = 10), Action.MoveDown, Calls().effects)
        assertEquals(LibraryStep(state(14, focus = 13), Outcome.Moved), step)
    }

    @Test
    fun confirmStartsTheAppInFocus() {
        val calls = Calls()
        val step = libraryAct(state(8, focus = 2), Action.Confirm, calls.effects)
        assertEquals(LibraryStep(state(8, focus = 2), Outcome.Confirmed), step)
        assertEquals(listOf("start p2/.Main"), calls.log)
    }

    @Test
    fun confirmOfAnAppThatDoesNotStartSaysSo() {
        val calls = Calls().apply { starts = false }
        val step = libraryAct(state(8, focus = 2), Action.Confirm, calls.effects)
        assertEquals(Outcome.Silent, step.outcome)
        assertEquals(listOf("start p2/.Main", "notInstalled"), calls.log)
    }

    @Test
    fun optionsPinsAndSecondaryHidesTheAppInFocus() {
        val calls = Calls()
        assertEquals(Outcome.Confirmed, libraryAct(state(8, focus = 2), Action.Options, calls.effects).outcome)
        assertEquals(Outcome.Confirmed, libraryAct(state(8, focus = 4), Action.Secondary, calls.effects).outcome)
        assertEquals(listOf("pin p2/.Main", "hide p4/.Main"), calls.log)
    }

    @Test
    fun backHomeSettingsAndLibraryKeepTheDefault() {
        val calls = Calls()
        for (action in listOf(Action.Back, Action.Home, Action.Settings, Action.Library)) {
            assertEquals(LibraryStep(state(8), Outcome.NotHandled), libraryAct(state(8), action, calls.effects))
        }
        assertEquals(emptyList(), calls.log)
    }

    @Test
    fun legendNamesTheActionsThatWork() {
        assertEquals(
            listOf(Action.Confirm, Action.Options, Action.Secondary, Action.Home, Action.Back),
            libraryLegend(state(3)),
        )
        assertEquals(listOf(Action.Home, Action.Back), libraryLegend(LibraryState().withApps(emptyList(), 2)))
    }

    @Test
    fun focusOnIgnoresAnAppThatIsNotInTheLibrary() {
        assertEquals(state(3), state(3).focusOn("gone/.Main"))
    }
}
