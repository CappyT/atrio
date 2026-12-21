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

    private fun open(count: Int, focus: Int = 0, row: Int = 0) = state(count, focus).copy(panel = row)

    // The page as it runs: the store holds the levels, and each change of the levels gives a new app list.
    private class Page(private val installed: List<AppEntry>, var store: HubState = HubState()) {
        var state = LibraryState()
        val info = mutableListOf<String>()
        val profiles = mutableListOf<String>()

        init {
            load()
        }

        fun load() {
            val lists = joinLevels(installed, store)
            state = state.withApps(lists.library, lists.hidden.size)
        }

        fun act(action: Action): Outcome {
            val step = libraryAct(state, action)
            state = step.state
            when (val effect = step.effect) {
                is LibraryEffect.Pin -> store = store.pin(effect.component)
                is LibraryEffect.Hide -> store = store.hide(effect.component)
                is LibraryEffect.Profile -> profiles += effect.packageName
                is LibraryEffect.AppInfo -> info += effect.component
                is LibraryEffect.Start, null -> Unit
            }
            load()
            return step.outcome
        }

        fun select(option: LibraryOption): Outcome {
            act(Action.Options)
            repeat(option.ordinal) { act(Action.MoveDown) }
            return act(Action.Confirm)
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
    fun optionsOpensThePanelOnItsFirstRow() {
        assertEquals(LibraryStep(open(8, focus = 2), Outcome.Opened), libraryAct(state(8, focus = 2), Action.Options))
        assertEquals(listOf(LibraryOption.Pin, LibraryOption.Hide, LibraryOption.Profile, LibraryOption.AppInfo), LibraryOption.entries)
    }

    @Test
    fun upAndDownMoveBetweenTheRowsAndStopAtTheEnds() {
        assertEquals(LibraryStep(open(8, row = 1), Outcome.Moved), libraryAct(open(8), Action.MoveDown))
        assertEquals(LibraryStep(open(8, row = 3), Outcome.Moved), libraryAct(open(8, row = 2), Action.MoveDown))
        assertEquals(LibraryStep(open(8, row = 3), Outcome.Silent), libraryAct(open(8, row = 3), Action.MoveDown))
        assertEquals(LibraryStep(open(8, row = 2), Outcome.Moved), libraryAct(open(8, row = 3), Action.MoveUp))
        assertEquals(LibraryStep(open(8), Outcome.Silent), libraryAct(open(8), Action.MoveUp))
    }

    @Test
    fun eachRowClosesThePanelAndGivesItsEffect() {
        val effects = listOf(LibraryEffect.Pin("p2/.Main"), LibraryEffect.Hide("p2/.Main"), LibraryEffect.Profile("p2"), LibraryEffect.AppInfo("p2/.Main"))
        effects.forEachIndexed { row, effect ->
            assertEquals(
                LibraryStep(state(8, focus = 2), Outcome.Confirmed, effect),
                libraryAct(open(8, focus = 2, row = row), Action.Confirm),
            )
        }
    }

    @Test
    fun pinRowMovesTheFocusToTheNextApp() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        assertEquals(Outcome.Confirmed, page.select(LibraryOption.Pin))
        assertEquals(listOf("p3/.Main"), page.store.pinned)
        assertEquals("p4/.Main", page.state.focus)
        assertEquals(3, page.state.focusIndex)
        assertEquals(7, page.state.apps.size)
        assertNull(page.state.panel)
    }

    @Test
    fun pinnedAppIsTheLastPinnedApp() {
        val installed = apps(8)
        val page = Page(installed, HubState(pinned = listOf("p6/.Main", "p0/.Main")))
        page.state = page.state.focusOn("p3/.Main")
        page.select(LibraryOption.Pin)
        assertEquals(listOf("p6/.Main", "p0/.Main", "p3/.Main"), page.store.pinned)
    }

    @Test
    fun hideRowMovesTheFocusToTheNextAppAndCountsIt() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        assertEquals(Outcome.Confirmed, page.select(LibraryOption.Hide))
        assertEquals(setOf("p3/.Main"), page.store.hidden)
        assertEquals("p4/.Main", page.state.focus)
        assertEquals(1, page.state.hidden)
        assertEquals(7, page.state.apps.size)
    }

    @Test
    fun hideOfTheLastAppMovesTheFocusToTheNewLastApp() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p7/.Main")
        page.select(LibraryOption.Hide)
        assertEquals("p6/.Main", page.state.focus)
    }

    @Test
    fun appProfileRowChangesNoLevelAndNamesThePackage() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        assertEquals(Outcome.Confirmed, page.select(LibraryOption.Profile))
        assertEquals(listOf("p3"), page.profiles)
        assertEquals(HubState(), page.store)
        assertEquals(state(8, focus = 3), page.state)
    }

    @Test
    fun appInfoRowChangesNoLevel() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        assertEquals(Outcome.Confirmed, page.select(LibraryOption.AppInfo))
        assertEquals(listOf("p3/.Main"), page.info)
        assertEquals(HubState(), page.store)
        assertEquals(state(8, focus = 3), page.state)
    }

    @Test
    fun backClosesThePanelWithNoChange() {
        val page = Page(apps(8))
        page.state = page.state.focusOn("p3/.Main")
        page.act(Action.Options)
        page.act(Action.MoveDown)
        assertEquals(Outcome.Closed, page.act(Action.Back))
        assertEquals(state(8, focus = 3), page.state)
        assertEquals(HubState(), page.store)
        assertEquals(LibraryStep(state(8, focus = 3), Outcome.Closed), libraryAct(open(8, focus = 3, row = 1), Action.Back))
    }

    @Test
    fun openPanelTakesTheSecondaryActionAndDoesNothing() {
        for (action in listOf(Action.Secondary, Action.Options, Action.MoveLeft, Action.MoveRight, Action.Settings, Action.Library)) {
            assertEquals(LibraryStep(open(8, focus = 3, row = 1), Outcome.Silent), libraryAct(open(8, focus = 3, row = 1), action), "$action")
        }
    }

    @Test
    fun homeKeepsTheDefaultWhileThePanelIsOpen() {
        assertEquals(LibraryStep(open(8), Outcome.NotHandled), libraryAct(open(8), Action.Home))
    }

    @Test
    fun secondaryActionKeepsTheDefaultSoTheDevicePanelOpens() {
        assertEquals(LibraryStep(state(8, focus = 4), Outcome.NotHandled), libraryAct(state(8, focus = 4), Action.Secondary))
    }

    @Test
    fun panelClosesWhenItsAppLeavesTheLibrary() {
        val next = open(8, focus = 3, row = 2).withApps(apps(8) - apps(8)[3], 0)
        assertNull(next.panel)
        assertEquals("p4/.Main", next.focus)
        assertEquals(2, open(8, focus = 3, row = 2).withApps(apps(8).drop(1), 0).panel)
    }

    @Test
    fun pinOfTheOnlyAppLeavesNoFocus() {
        val page = Page(apps(1))
        page.select(LibraryOption.Pin)
        assertNull(page.state.focus)
        assertEquals(Outcome.NotHandled, page.act(Action.Options))
        assertEquals(Outcome.NotHandled, page.act(Action.Secondary))
        assertEquals(Outcome.NotHandled, page.act(Action.Confirm))
        assertEquals(Outcome.Silent, page.act(Action.MoveDown))
    }

    @Test
    fun longPressOpensTheOptionsOfItsPlate() {
        assertEquals(LibraryStep(open(8, focus = 5), Outcome.Opened), state(8).longPress("p5/.Main"))
        assertEquals(LibraryStep(state(8), Outcome.Silent), state(8).longPress("gone/.Main"))
        assertEquals(LibraryStep(open(8), Outcome.Silent), open(8).longPress("p5/.Main"))
    }

    @Test
    fun tapStartsItsPlate() {
        assertEquals(
            LibraryStep(state(8, focus = 5), Outcome.Confirmed, LibraryEffect.Start("p5/.Main")),
            state(8).tap("p5/.Main"),
        )
        assertEquals(LibraryStep(open(8), Outcome.Silent), open(8).tap("p5/.Main"))
    }

    @Test
    fun tapOnARowRunsIt() {
        assertEquals(LibraryStep(state(8), Outcome.Confirmed, LibraryEffect.Hide("p0/.Main")), open(8).tapOption(1))
        assertEquals(LibraryStep(state(8), Outcome.Confirmed, LibraryEffect.Profile("p0")), open(8).tapOption(2))
        assertEquals(LibraryStep(open(8), Outcome.Silent), open(8).tapOption(4))
        assertEquals(LibraryStep(state(8), Outcome.Silent), state(8).tapOption(0))
    }

    @Test
    fun movesInSixColumns() {
        val right = libraryAct(state(14), Action.MoveRight)
        assertEquals(LibraryStep(state(14, focus = 1), Outcome.Moved), right)
        val down = libraryAct(state(14, focus = 1), Action.MoveDown)
        assertEquals(LibraryStep(state(14, focus = 7), Outcome.Moved), down)
        val up = libraryAct(state(14, focus = 7), Action.MoveUp)
        assertEquals(LibraryStep(state(14, focus = 1), Outcome.Moved), up)
    }

    @Test
    fun moveStopsAtTheEdges() {
        assertEquals(LibraryStep(state(14), Outcome.Silent), libraryAct(state(14), Action.MoveLeft))
        assertEquals(LibraryStep(state(14), Outcome.Silent), libraryAct(state(14), Action.MoveUp))
        assertEquals(
            LibraryStep(state(14, focus = 5), Outcome.Silent),
            libraryAct(state(14, focus = 5), Action.MoveRight),
        )
        assertEquals(
            LibraryStep(state(14, focus = 13), Outcome.Silent),
            libraryAct(state(14, focus = 13), Action.MoveDown),
        )
    }

    @Test
    fun moveDownIntoAMissingCellGoesToTheLastApp() {
        val step = libraryAct(state(14, focus = 10), Action.MoveDown)
        assertEquals(LibraryStep(state(14, focus = 13), Outcome.Moved), step)
    }

    @Test
    fun confirmStartsTheAppInFocus() {
        assertEquals(
            LibraryStep(state(8, focus = 2), Outcome.Confirmed, LibraryEffect.Start("p2/.Main")),
            libraryAct(state(8, focus = 2), Action.Confirm),
        )
    }

    @Test
    fun backHomeSettingsAndLibraryKeepTheDefault() {
        for (action in listOf(Action.Back, Action.Home, Action.Settings, Action.Library)) {
            assertEquals(LibraryStep(state(8), Outcome.NotHandled), libraryAct(state(8), action))
        }
    }

    @Test
    fun legendNamesTheActionsThatWork() {
        assertEquals(
            listOf(LibraryLegend.Open, LibraryLegend.Options, LibraryLegend.Device, LibraryLegend.Home, LibraryLegend.Back),
            libraryLegend(state(3)),
        )
        assertEquals(listOf(LibraryLegend.Select, LibraryLegend.Close), libraryLegend(open(3)))
        assertEquals(
            listOf(LibraryLegend.Device, LibraryLegend.Home, LibraryLegend.Back),
            libraryLegend(LibraryState().withApps(emptyList(), 2)),
        )
        assertEquals(Action.Confirm, LibraryLegend.Select.action)
        assertEquals(Action.Back, LibraryLegend.Close.action)
        assertEquals(Action.Secondary, LibraryLegend.Device.action)
    }

    @Test
    fun focusOnIgnoresAnAppThatIsNotInTheLibrary() {
        assertEquals(state(3), state(3).focusOn("gone/.Main"))
    }
}
