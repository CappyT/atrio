package sh.cappyt.atrio.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

class HomeModelTest {
    private val apps = listOf("a/A", "b/B", "c/C")
    private val home = HomeState(apps)
    private val library = HomeState(apps, focus = 3)

    private fun HomeState.after(vararg actions: Action): HomeState = actions.fold(this) { state, action -> state.handle(action).state }

    private val moving = home.after(Action.Options, Action.Confirm)

    // Start

    @Test
    fun aNewEntryHasTheFirstPinnedAppInFocus() {
        assertEquals("a/A", home.app)
    }

    @Test
    fun withNoPinnedAppTheLibraryPlateHasTheFocus() {
        val empty = HomeState(emptyList())
        assertNull(empty.app)
        assertEquals(Step(empty, Outcome.Opened, Effect.OpenLibrary), empty.handle(Action.Confirm))
        assertEquals(Step(empty, Outcome.Silent), empty.handle(Action.MoveRight))
    }

    // Dock

    @Test
    fun rightAndLeftMoveTheFocusByOnePlate() {
        assertEquals(Step(home.copy(focus = 1), Outcome.Moved), home.handle(Action.MoveRight))
        assertEquals(Step(home, Outcome.Moved), home.copy(focus = 1).handle(Action.MoveLeft))
    }

    @Test
    fun theFocusReachesTheLibraryPlateAndStopsAtBothEnds() {
        assertEquals(library, home.after(Action.MoveRight, Action.MoveRight, Action.MoveRight))
        assertEquals(Step(library, Outcome.Silent), library.handle(Action.MoveRight))
        assertEquals(Step(home, Outcome.Silent), home.handle(Action.MoveLeft))
    }

    @Test
    fun confirmStartsTheAppInFocus() {
        val second = home.copy(focus = 1)
        assertEquals(Step(second, Outcome.Confirmed, Effect.Start("b/B")), second.handle(Action.Confirm))
    }

    @Test
    fun confirmOnTheLibraryPlateOpensTheLibrary() {
        assertEquals(Step(library, Outcome.Opened, Effect.OpenLibrary), library.handle(Action.Confirm))
    }

    @Test
    fun theDockLeavesTheSecondaryActionToTheHub() {
        assertEquals(Step(home, Outcome.NotHandled), home.handle(Action.Secondary))
        assertEquals(Step(library, Outcome.NotHandled), library.handle(Action.Secondary))
    }

    @Test
    fun theSecondaryActionDoesNothingInThePanelAndInMoveMode() {
        val open = home.copy(panel = 1)
        assertEquals(Step(open, Outcome.Silent), open.handle(Action.Secondary))
        assertEquals(Step(moving, Outcome.Silent), moving.handle(Action.Secondary))
    }

    @Test
    fun theDockLeavesTheOtherActionsToTheHub() {
        for (action in listOf(Action.MoveUp, Action.MoveDown, Action.Back, Action.Library, Action.Home, Action.Settings)) {
            assertEquals(Step(home, Outcome.NotHandled), home.handle(action), "$action")
        }
    }

    // Options

    @Test
    fun anAppHasSixOptionsAndTheLibraryPlateNone() {
        assertEquals(
            listOf(PlateOption.Move, PlateOption.Unpin, PlateOption.Hide, PlateOption.Profile, PlateOption.AppInfo, PlateOption.Settings),
            home.options,
        )
        assertEquals(emptyList(), library.options)
    }

    @Test
    fun optionsOpensThePanelOnItsFirstRow() {
        assertEquals(Step(home.copy(panel = 0), Outcome.Opened), home.handle(Action.Options))
    }

    @Test
    fun upAndDownMoveInThePanelAndStopAtBothEnds() {
        val open = home.copy(panel = 0)
        assertEquals(Step(open, Outcome.Silent), open.handle(Action.MoveUp))
        assertEquals(Step(open.copy(panel = 1), Outcome.Moved), open.handle(Action.MoveDown))
        val last = open.copy(panel = 5)
        assertEquals(Step(last, Outcome.Silent), last.handle(Action.MoveDown))
        assertEquals(Step(open.copy(panel = 4), Outcome.Moved), last.handle(Action.MoveUp))
        val one = library.copy(panel = 0)
        assertEquals(Step(one, Outcome.Silent), one.handle(Action.MoveDown))
    }

    @Test
    fun backClosesThePanel() {
        assertEquals(Step(home, Outcome.Closed), home.copy(panel = 2).handle(Action.Back))
    }

    @Test
    fun thePanelKeepsTheOtherActionsFromTheDock() {
        val open = home.copy(panel = 1)
        for (action in listOf(Action.MoveLeft, Action.MoveRight, Action.Options, Action.Secondary, Action.Library, Action.Settings)) {
            assertEquals(Step(open, Outcome.Silent), open.handle(action), "$action")
        }
        assertEquals(Step(open, Outcome.NotHandled), open.handle(Action.Home))
    }

    @Test
    fun theMoveRowStartsMoveMode() {
        val second = home.copy(focus = 1)
        assertEquals(Step(second.copy(moveFrom = 1), Outcome.Opened), second.copy(panel = 0).handle(Action.Confirm))
    }

    @Test
    fun theRemoveRowUnpinsTheAppAndTheNextPlateGetsTheFocus() {
        val step = home.copy(focus = 1, panel = 1).handle(Action.Confirm)
        assertEquals(Step(HomeState(listOf("a/A", "c/C"), focus = 1), Outcome.Confirmed, Effect.Unpin("b/B")), step)
        assertEquals("c/C", step.state.app)
    }

    @Test
    fun theHideRowHidesTheAppAndTheLastAppLeavesTheFocusOnTheLibraryPlate() {
        val step = home.copy(focus = 2, panel = 2).handle(Action.Confirm)
        assertEquals(Step(HomeState(listOf("a/A", "b/B"), focus = 2), Outcome.Confirmed, Effect.Hide("c/C")), step)
        assertNull(step.state.app)
    }

    @Test
    fun theProfileRowOpensTheProfileOfThePackage() {
        assertEquals(Step(home, Outcome.Confirmed, Effect.Profile("a")), home.copy(panel = 3).handle(Action.Confirm))
        assertEquals(Step(home.copy(focus = 1), Outcome.Confirmed, Effect.Profile("b")), home.copy(focus = 1, panel = 3).handle(Action.Confirm))
    }

    @Test
    fun theProfileRowComesBeforeTheInfoRow() {
        val options = home.options
        assertEquals(options.indexOf(PlateOption.Profile) + 1, options.indexOf(PlateOption.AppInfo))
    }

    @Test
    fun theInfoRowOpensTheAppInfo() {
        assertEquals(Step(home, Outcome.Confirmed, Effect.AppInfo("a/A")), home.copy(panel = 4).handle(Action.Confirm))
    }

    @Test
    fun theSettingsRowOpensTheSettingsForAnApp() {
        assertEquals(Step(home, Outcome.Opened, Effect.OpenSettings), home.copy(panel = 5).handle(Action.Confirm))
    }

    @Test
    fun optionsOnTheLibraryPlateOpensTheSettingsWithNoPanel() {
        assertEquals(Step(library, Outcome.Opened, Effect.OpenSettings), library.handle(Action.Options))
    }

    // Move mode

    @Test
    fun rightMovesThePlateByOnePlace() {
        val step = moving.handle(Action.MoveRight)
        assertEquals(Step(HomeState(listOf("b/B", "a/A", "c/C"), focus = 1, moveFrom = 0), Outcome.Moved), step)
        assertEquals(Step(moving, Outcome.Moved), step.state.handle(Action.MoveLeft))
    }

    @Test
    fun aPlateStopsAtTheFirstPlaceAndBeforeTheLibraryPlate() {
        assertEquals(Step(moving, Outcome.Silent), moving.handle(Action.MoveLeft))
        val last = moving.after(Action.MoveRight, Action.MoveRight)
        assertEquals(listOf("b/B", "c/C", "a/A"), last.pinned)
        assertEquals(Step(last, Outcome.Silent), last.handle(Action.MoveRight))
    }

    @Test
    fun confirmKeepsTheNewPlace() {
        val moved = moving.after(Action.MoveRight, Action.MoveRight)
        val step = moved.handle(Action.Confirm)
        assertEquals(Step(HomeState(listOf("b/B", "c/C", "a/A"), focus = 2), Outcome.Confirmed, Effect.Place("a/A", 2)), step)
    }

    @Test
    fun confirmAtTheOldPlaceWritesNothing() {
        assertEquals(Step(home, Outcome.Confirmed), moving.handle(Action.Confirm))
        assertEquals(Step(home, Outcome.Confirmed), moving.after(Action.MoveRight, Action.MoveLeft).handle(Action.Confirm))
    }

    @Test
    fun backRestoresTheOldPlace() {
        val moved = home.copy(focus = 2).after(Action.Options, Action.Confirm, Action.MoveLeft, Action.MoveLeft)
        assertEquals(listOf("c/C", "a/A", "b/B"), moved.pinned)
        assertEquals(Step(home.copy(focus = 2), Outcome.Closed), moved.handle(Action.Back))
    }

    @Test
    fun moveModeKeepsTheOtherActions() {
        for (action in listOf(Action.MoveUp, Action.MoveDown, Action.Options, Action.Secondary, Action.Library, Action.Settings)) {
            assertEquals(Step(moving, Outcome.Silent), moving.handle(action), "$action")
        }
        assertEquals(Step(moving, Outcome.NotHandled), moving.handle(Action.Home))
    }

    @Test
    fun placeMovesAnAppInTheStoreInBothDirections() {
        val stored = HubState(pinned = listOf("a/A", "b/B", "c/C", "d/D"))
        assertEquals(listOf("b/B", "c/C", "a/A", "d/D"), stored.place("a/A", 2).pinned)
        assertEquals(listOf("d/D", "a/A", "b/B", "c/C"), stored.place("d/D", 0).pinned)
        assertEquals(stored, stored.place("b/B", 1))
        assertEquals(stored, stored.place("x/X", 1))
        assertEquals(listOf("b/B", "c/C", "d/D", "a/A"), stored.place("a/A", 9).pinned)
    }

    @Test
    fun aKeptMoveGivesTheStoreTheOrderOfTheScreen() {
        val step = moving.after(Action.MoveRight, Action.MoveRight).handle(Action.Confirm)
        val place = step.effect as Effect.Place
        assertEquals(step.state.pinned, HubState(pinned = apps).place(place.component, place.index).pinned)
    }

    // Slide of move mode: a plate is 10 wide, the plate in focus 30, and the gap is 2.

    @Test
    fun aMoveStartsThePlateAndItsNeighbourAtTheirOldPlaces() {
        val moved = moving.after(Action.MoveRight)
        // "a/A" went from 0 to 12, and "b/B" from 32 to 0. "c/C" keeps its place.
        assertEquals(mapOf("a/A" to -12f, "b/B" to 32f), moved.slideFrom(moving, 10f, 30f, 2f))
        assertEquals(mapOf("a/A" to 12f, "b/B" to -32f), moving.slideFrom(moved, 10f, 30f, 2f))
    }

    @Test
    fun aCancelStartsEachPlateThatReturnsAtItsPlaceOfTheMove() {
        val moved = moving.after(Action.MoveRight, Action.MoveRight)
        val back = moved.handle(Action.Back).state
        assertEquals(mapOf("a/A" to 24f, "b/B" to -32f, "c/C" to -32f), back.slideFrom(moved, 10f, 30f, 2f))
    }

    @Test
    fun nothingSlidesOutsideMoveModeOrWithTheSameOrder() {
        assertEquals(emptyMap(), home.withPinned(listOf("b/B", "a/A", "c/C")).slideFrom(home, 10f, 30f, 2f))
        assertEquals(emptyMap(), moving.slideFrom(home, 10f, 30f, 2f))
        assertEquals(emptyMap(), moving.handle(Action.Confirm).state.slideFrom(moving, 10f, 30f, 2f))
    }

    // Legend

    @Test
    fun theLegendFollowsTheState() {
        assertEquals(listOf(LegendItem.Open, LegendItem.Options, LegendItem.Device, LegendItem.Library), home.legend())
        assertEquals(listOf(LegendItem.Open, LegendItem.Settings, LegendItem.Device), library.legend())
        assertEquals(listOf(LegendItem.Select, LegendItem.Close), home.copy(panel = 0).legend())
        assertEquals(listOf(LegendItem.Move, LegendItem.Keep, LegendItem.Cancel), moving.legend())
    }

    @Test
    fun eachLegendEntryHasTheActionThatItNames() {
        assertEquals(
            listOf(Action.Confirm, Action.Options, Action.Options, Action.Secondary, Action.Library, Action.Confirm, Action.Back, null, Action.Confirm, Action.Back),
            LegendItem.entries.map { it.action },
        )
    }

    // Change of the Pinned Apps

    @Test
    fun theFocusStaysOnTheSameAppWhenTheListChanges() {
        val second = home.copy(focus = 1, panel = 2)
        assertEquals(HomeState(listOf("x/X", "c/C", "b/B"), focus = 2, panel = 2), second.withPinned(listOf("x/X", "c/C", "b/B")))
    }

    @Test
    fun theFocusGoesToThePlateThatTookThePlaceOfAGoneApp() {
        assertEquals(HomeState(listOf("a/A", "c/C"), focus = 1), home.copy(focus = 1, panel = 2).withPinned(listOf("a/A", "c/C")))
        assertEquals(HomeState(listOf("a/A"), focus = 1), home.copy(focus = 2).withPinned(listOf("a/A")))
    }

    @Test
    fun theLibraryPlateKeepsTheFocusWhenTheListChanges() {
        assertEquals(HomeState(listOf("a/A", "b/B", "c/C", "d/D"), focus = 4), library.withPinned(apps + "d/D"))
        assertEquals(HomeState(listOf("a/A"), focus = 1), HomeState(emptyList()).withPinned(listOf("a/A")))
    }

    @Test
    fun theOrderOfTheStoreEndsMoveMode() {
        val moved = moving.after(Action.MoveRight)
        assertEquals(HomeState(listOf("a/A", "c/C"), focus = 0), moved.withPinned(listOf("a/A", "c/C")))
        assertEquals(moved, moved.withPinned(moved.pinned))
    }

    @Test
    fun settledClosesThePanelAndRestoresAMove() {
        assertEquals(home, home.copy(panel = 3).settled())
        assertEquals(home, moving.after(Action.MoveRight, Action.MoveRight).settled())
        assertEquals(home, home.settled())
    }

    // Touch

    @Test
    fun aTapPutsTheFocusOnThePlateAndConfirms() {
        assertEquals(Step(home.copy(focus = 2), Outcome.Confirmed, Effect.Start("c/C")), home.tap(2))
        assertEquals(Step(library, Outcome.Opened, Effect.OpenLibrary), home.tap(3))
        assertEquals(Step(home, Outcome.Silent), home.tap(4))
    }

    @Test
    fun aLongPressPutsTheFocusOnThePlateAndOpensItsOptions() {
        assertEquals(Step(home.copy(focus = 1, panel = 0), Outcome.Opened), home.longPress(1))
        assertEquals(Step(library, Outcome.Opened, Effect.OpenSettings), home.longPress(3))
    }

    @Test
    fun aTapOnAnotherPlateInMoveModeMovesThePlateThere() {
        val step = moving.tap(2)
        assertEquals(Step(moving.copy(pinned = listOf("b/B", "c/C", "a/A"), focus = 2), Outcome.Moved), step)
        assertEquals(Effect.Place("a/A", 2), step.state.handle(Action.Confirm).effect)
        assertEquals(home, step.state.handle(Action.Back).state)
    }

    @Test
    fun aTapInMoveModeOnTheMovingPlateOrTheLibraryPlateDoesNothing() {
        assertEquals(Step(moving, Outcome.Silent), moving.tap(0))
        assertEquals(Step(moving, Outcome.Silent), moving.tap(3))
        assertEquals(Step(moving, Outcome.Silent), moving.tap(9))
    }

    @Test
    fun aLongPressInMoveModeDoesNothing() {
        assertEquals(Step(moving, Outcome.Silent), moving.longPress(2))
    }

    @Test
    fun aTapOnARowOfThePanelRunsIt() {
        assertEquals(Step(home, Outcome.Confirmed, Effect.Profile("a")), home.copy(panel = 0).tapOption(3))
        assertEquals(Step(home, Outcome.Confirmed, Effect.AppInfo("a/A")), home.copy(panel = 0).tapOption(4))
        assertEquals(Step(home, Outcome.Silent), home.tapOption(3))
        assertEquals(Step(home.copy(panel = 0), Outcome.Silent), home.copy(panel = 0).tapOption(6))
    }
}
