package sh.cappyt.atrio.library

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class LibraryStateReviewTest {
    private val apps = List(8) { AppEntry("p$it/p$it.Main", "App $it") }

    private fun at(index: Int) = LibraryState().withApps(apps, 0).focusOn(apps[index].component)

    @Test
    fun pinOfTheLastAppPutsTheFocusOnTheNewLastApp() {
        val open = libraryAct(at(7), Action.Options).state
        val step = libraryAct(open, Action.Confirm)
        assertEquals(Outcome.Confirmed, step.outcome)
        assertEquals(LibraryEffect.Pin(apps[7].component), step.effect)
        assertEquals(apps[6].component, step.state.withApps(apps - apps[7], 0).focus)
    }

    @Test
    fun hideKeepsTheFocusIndexOnTheNextApp() {
        val open = libraryAct(at(3), Action.Options).state
        val step = libraryAct(libraryAct(open, Action.MoveDown).state, Action.Confirm)
        assertEquals(LibraryEffect.Hide(apps[3].component), step.effect)
        val next = step.state.withApps(apps - apps[3], 1)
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
    fun emptyLibraryHasNoFocusAndNoOpenAndNoOptions() {
        val state = at(0).withApps(emptyList(), 8)
        assertNull(state.focus)
        assertNull(state.focused)
        assertEquals(listOf(LibraryLegend.Device, LibraryLegend.Home, LibraryLegend.Back), libraryLegend(state))
        for (action in listOf(Action.Confirm, Action.Options, Action.Secondary, Action.Back, Action.Home)) {
            assertEquals(LibraryStep(state, Outcome.NotHandled), libraryAct(state, action), "$action")
        }
    }

    @Test
    fun firstAppAfterAnEmptyLibraryTakesTheFocus() {
        val state = LibraryState().withApps(emptyList(), 0).withApps(listOf(apps[2]), 0)
        assertEquals(apps[2].component, state.focus)
    }

    @Test
    fun moveDownIntoAMissingCellGoesToTheLastApp() {
        val step = libraryAct(at(4), Action.MoveDown)
        assertEquals(apps[7].component, step.state.focus)
        assertEquals(Outcome.Moved, step.outcome)
    }

    @Test
    fun theDeviceButtonGoesToTheHubAndChangesNoApp() {
        val state = at(2)
        assertEquals(LibraryStep(state, Outcome.NotHandled), libraryAct(state, Action.Secondary))
    }

    @Test
    fun withTheOptionsOpenTheDeviceButtonDoesNothingAndHomeGoesToTheHub() {
        val open = libraryAct(at(2), Action.Options).state
        assertEquals(LibraryStep(open, Outcome.Silent), libraryAct(open, Action.Secondary))
        assertEquals(Outcome.NotHandled, libraryAct(open, Action.Home).outcome)
        assertEquals(listOf(LibraryLegend.Select, LibraryLegend.Close), libraryLegend(open))
    }

    @Test
    fun legendOfAFullLibraryMatchesTheDesign() {
        assertEquals(
            listOf(LibraryLegend.Open, LibraryLegend.Options, LibraryLegend.Device, LibraryLegend.Home, LibraryLegend.Back),
            libraryLegend(at(0)),
        )
    }
}
