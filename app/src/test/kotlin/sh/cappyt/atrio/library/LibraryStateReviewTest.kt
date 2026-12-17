package sh.cappyt.atrio.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class LibraryStateReviewTest {
    private val apps = List(8) { AppEntry("p$it/p$it.Main", "App $it") }

    private val log = mutableListOf<String>()
    private var starts = true
    private val effects = LibraryEffects(
        start = { log += "start $it"; starts },
        pin = { log += "pin $it" },
        hide = { log += "hide $it" },
        notInstalled = { log += "notInstalled" },
    )

    private fun at(index: Int) = LibraryState().withApps(apps, 0).focusOn(apps[index].component)

    @Test
    fun pinOfTheLastAppPutsTheFocusOnTheNewLastApp() {
        val state = at(7)
        assertEquals(Outcome.Confirmed, libraryAct(state, Action.Options, effects).outcome)
        assertEquals(listOf("pin ${apps[7].component}"), log)
        assertEquals(apps[6].component, state.withApps(apps - apps[7], 0).focus)
    }

    @Test
    fun hideKeepsTheFocusIndexOnTheNextApp() {
        val state = at(3)
        libraryAct(state, Action.Secondary, effects)
        val next = state.withApps(apps - apps[3], 1)
        assertEquals(apps[4].component, next.focus)
        assertEquals(1, next.hidden)
    }

    @Test
    fun installOfAnAppBeforeTheFocusKeepsTheFocusOnItsApp() {
        val state = at(5)
        val next = state.withApps(listOf(AppEntry("a/a.Main", "Aardvark")) + apps, 0)
        assertEquals(apps[5].component, next.focus)
        assertEquals(6, next.focusIndex)
    }

    @Test
    fun emptyLibraryHasNoFocusAndOnlyHomeAndBack() {
        val state = at(0).withApps(emptyList(), 8)
        assertNull(state.focus)
        assertNull(state.focused)
        assertEquals(listOf(Action.Home, Action.Back), libraryLegend(state))
        for (action in listOf(Action.Confirm, Action.Options, Action.Secondary, Action.Back, Action.Home)) {
            assertEquals(Outcome.NotHandled, libraryAct(state, action, effects).outcome, "$action")
        }
        assertEquals(emptyList(), log)
    }

    @Test
    fun firstAppAfterAnEmptyLibraryTakesTheFocus() {
        val state = LibraryState().withApps(emptyList(), 0).withApps(listOf(apps[2]), 0)
        assertEquals(apps[2].component, state.focus)
    }

    @Test
    fun moveDownIntoAMissingCellGoesToTheLastApp() {
        val step = libraryAct(at(4), Action.MoveDown, effects)
        assertEquals(apps[7].component, step.state.focus)
        assertEquals(Outcome.Moved, step.outcome)
    }

    @Test
    fun refusedStartSaysWhyAndIsSilent() {
        starts = false
        val step = libraryAct(at(1), Action.Confirm, effects)
        assertEquals(Outcome.Silent, step.outcome)
        assertEquals(listOf("start ${apps[1].component}", "notInstalled"), log)
    }

    @Test
    fun legendOfAFullLibraryMatchesTheDesign() {
        assertEquals(listOf(Action.Confirm, Action.Options, Action.Secondary, Action.Home, Action.Back), libraryLegend(at(0)))
    }
}
