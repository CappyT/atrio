package sh.cappyt.atrio.panel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.commands.RunRequest
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class PanelModelTest {
    private val columns = 5

    private fun row(row: PanelRow) = PanelFocus.OnRow(row)

    private fun tile(index: Int) = PanelFocus.OnTile(index)

    private fun input(commands: Int = 0, rows: Map<PanelRow, Place> = emptyMap(), tiles: Map<FunctionTile, Place> = emptyMap()) =
        PanelInput(rows, tiles, List(commands) { 10 + it })

    private fun act(action: Action, focus: PanelFocus, input: PanelInput = input()) = handle(action, focus, input, columns)

    // Focus moves

    @Test
    fun theFocusStartsOnThePerformanceRow() {
        assertEquals(row(PanelRow.Performance), StartFocus)
    }

    @Test
    fun downMovesThroughTheRowsToTheFirstTile() {
        var focus = StartFocus
        val seen = mutableListOf<PanelFocus>()
        repeat(4) {
            val handled = act(Action.MoveDown, focus)
            assertEquals(Outcome.Moved, handled.outcome)
            assertNull(handled.effect)
            focus = handled.focus
            seen += focus
        }
        assertEquals(listOf(row(PanelRow.Fan), row(PanelRow.Brightness), row(PanelRow.Volume), tile(0)), seen)
    }

    @Test
    fun upFromTheFirstRowDoesNothing() {
        assertEquals(PanelHandled(StartFocus, Outcome.Silent), act(Action.MoveUp, StartFocus))
    }

    @Test
    fun upMovesToTheRowBefore() {
        assertEquals(PanelHandled(row(PanelRow.Brightness), Outcome.Moved), act(Action.MoveUp, row(PanelRow.Volume)))
    }

    @Test
    fun upFromTheFirstRowOfTilesGoesToTheVolumeRow() {
        for (index in 0..4) {
            assertEquals(PanelHandled(row(PanelRow.Volume), Outcome.Moved), act(Action.MoveUp, tile(index), input(commands = 7)))
        }
    }

    @Test
    fun upFromTheSecondRowOfTilesKeepsTheColumn() {
        assertEquals(PanelHandled(tile(3), Outcome.Moved), act(Action.MoveUp, tile(8), input(commands = 7)))
    }

    @Test
    fun downFromTheLastRowOfTilesDoesNothing() {
        assertEquals(PanelHandled(tile(1), Outcome.Silent), act(Action.MoveDown, tile(1)))
        assertEquals(PanelHandled(tile(7), Outcome.Silent), act(Action.MoveDown, tile(7), input(commands = 5)))
    }

    @Test
    fun downIntoAShortRowGoesToTheLastTile() {
        assertEquals(PanelHandled(tile(6), Outcome.Moved), act(Action.MoveDown, tile(4), input(commands = 2)))
    }

    @Test
    fun leftAndRightMoveBetweenTheTilesOfOneRow() {
        assertEquals(PanelHandled(tile(1), Outcome.Moved), act(Action.MoveRight, tile(0)))
        assertEquals(PanelHandled(tile(0), Outcome.Moved), act(Action.MoveLeft, tile(1)))
        assertEquals(PanelHandled(tile(0), Outcome.Silent), act(Action.MoveLeft, tile(0)))
        assertEquals(PanelHandled(tile(4), Outcome.Silent), act(Action.MoveRight, tile(4)))
        val two = input(commands = 7)
        assertEquals(PanelHandled(tile(4), Outcome.Silent), act(Action.MoveRight, tile(4), two))
        assertEquals(PanelHandled(tile(5), Outcome.Silent), act(Action.MoveLeft, tile(5), two))
    }

    @Test
    fun aTileThatIsGoneGivesTheFocusToTheLastTile() {
        assertEquals(PanelHandled(tile(3), Outcome.Moved), act(Action.MoveLeft, tile(9)))
    }

    // Rows of tiles

    @Test
    fun noCommandTileGivesOneFullRow() {
        assertEquals(listOf(0..4), tileRows(tileCount(0), columns))
    }

    @Test
    fun oneCommandTileStartsTheSecondRow() {
        assertEquals(listOf(0..4, 5..5), tileRows(tileCount(1), columns))
    }

    @Test
    fun fiveCommandTilesFillTwoRowsAndTheSixthStartsAThird() {
        assertEquals(listOf(0..4, 5..9), tileRows(tileCount(5), columns))
        assertEquals(listOf(0..4, 5..9, 10..10), tileRows(tileCount(6), columns))
    }

    @Test
    fun aRowThatIsNotFullHoldsTheTilesThatAreLeft() {
        assertEquals(listOf(0..4, 5..6), tileRows(tileCount(2), columns))
    }

    @Test
    fun theListItemOfTheFocusCountsTheRowsThenTheRowsOfTiles() {
        assertEquals(0, listIndex(row(PanelRow.Performance), columns))
        assertEquals(3, listIndex(row(PanelRow.Volume), columns))
        assertEquals(4, listIndex(tile(4), columns))
        assertEquals(5, listIndex(tile(5), columns))
    }

    // Steps

    @Test
    fun aStepMovesOnePlace() {
        assertEquals(2, stepTarget(Place(1, 2), 1))
        assertEquals(0, stepTarget(Place(1, 2), -1))
    }

    @Test
    fun aStepAtTheEndOfTheValuesChangesNothing() {
        assertNull(stepTarget(Place(2, 2), 1))
        assertNull(stepTarget(Place(0, 2), -1))
        assertNull(stepTarget(Place(20, 20), 1))
    }

    @Test
    fun aStepFromAValueOutsideTheTableSelectsTheFirstValue() {
        assertEquals(0, stepTarget(Place(null, 4), 1))
        assertEquals(0, stepTarget(Place(null, 4), -1))
    }

    @Test
    fun aControlWithNoValueTakesNoStep() {
        assertNull(stepTarget(Place(null, -1), 1))
    }

    @Test
    fun rightOnARowSetsTheNextPlace() {
        val rows = mapOf(PanelRow.Fan to Place(2, 4))
        assertEquals(
            PanelHandled(row(PanelRow.Fan), Outcome.Confirmed, PanelEffect.SetRow(PanelRow.Fan, 3)),
            act(Action.MoveRight, row(PanelRow.Fan), input(rows = rows)),
        )
        assertEquals(
            PanelHandled(row(PanelRow.Fan), Outcome.Confirmed, PanelEffect.SetRow(PanelRow.Fan, 1)),
            act(Action.MoveLeft, row(PanelRow.Fan), input(rows = rows)),
        )
    }

    @Test
    fun rightOnTheLastValueIsRefusedWithNoSound() {
        val rows = mapOf(PanelRow.Performance to Place(2, 2), PanelRow.Volume to Place(0, 15))
        assertEquals(PanelHandled(StartFocus, Outcome.Silent), act(Action.MoveRight, StartFocus, input(rows = rows)))
        assertEquals(PanelHandled(row(PanelRow.Volume), Outcome.Silent), act(Action.MoveLeft, row(PanelRow.Volume), input(rows = rows)))
    }

    @Test
    fun rightFromAValueOutsideTheTableSetsTheFirstPlace() {
        val rows = mapOf(PanelRow.Fan to Place(null, 4))
        assertEquals(
            PanelHandled(row(PanelRow.Fan), Outcome.Confirmed, PanelEffect.SetRow(PanelRow.Fan, 0)),
            act(Action.MoveRight, row(PanelRow.Fan), input(rows = rows)),
        )
    }

    @Test
    fun aStepOnAValueThatTheHubCannotReadGivesNoSound() {
        val rows = mapOf(PanelRow.Fan to Place(null, 4, readable = false))
        for (action in listOf(Action.MoveLeft, Action.MoveRight)) {
            assertEquals(PanelHandled(row(PanelRow.Fan), Outcome.Silent), act(action, row(PanelRow.Fan), input(rows = rows)))
        }
    }

    // Confirm

    @Test
    fun confirmOnARowDoesNothing() {
        val rows = mapOf(PanelRow.Performance to Place(0, 2))
        assertEquals(PanelHandled(StartFocus, Outcome.Silent), act(Action.Confirm, StartFocus, input(rows = rows)))
    }

    @Test
    fun confirmSwitchesAFunctionTile() {
        val off = input(tiles = mapOf(FunctionTile.Leds to Place(0, 1)))
        assertEquals(PanelHandled(tile(0), Outcome.Confirmed, PanelEffect.SetTile(FunctionTile.Leds, 1)), act(Action.Confirm, tile(0), off))
        val on = input(tiles = mapOf(FunctionTile.ChargeLimit to Place(1, 1)))
        assertEquals(PanelHandled(tile(2), Outcome.Confirmed, PanelEffect.SetTile(FunctionTile.ChargeLimit, 0)), act(Action.Confirm, tile(2), on))
    }

    @Test
    fun confirmSwitchesThePerformanceBarTile() {
        val bar = tile(3)
        val off = input(tiles = mapOf(FunctionTile.PerformanceBar to barPlace(false)))
        assertEquals(PanelHandled(bar, Outcome.Confirmed, PanelEffect.SetTile(FunctionTile.PerformanceBar, 1)), act(Action.Confirm, bar, off))
        val on = input(tiles = mapOf(FunctionTile.PerformanceBar to barPlace(true)))
        assertEquals(PanelHandled(bar, Outcome.Confirmed, PanelEffect.SetTile(FunctionTile.PerformanceBar, 0)), act(Action.Confirm, bar, on))
    }

    @Test
    fun thePerformanceBarTileFollowsTheChargeLimitTile() {
        assertEquals(3, FunctionTile.PerformanceBar.ordinal)
        assertEquals(listOf(Place(0, 1), Place(1, 1)), listOf(barPlace(false), barPlace(true)))
    }

    @Test
    fun confirmOnATileWithAnUnknownValueSelectsItsLastValue() {
        assertEquals(1, toggleTarget(Place(null, 1)))
    }

    @Test
    fun confirmOnATileWithOneValueDoesNothing() {
        val one = input(tiles = mapOf(FunctionTile.RefreshRate to Place(0, 0)))
        assertEquals(PanelHandled(tile(1), Outcome.Silent), act(Action.Confirm, tile(1), one))
    }

    @Test
    fun confirmRunsACommandTile() {
        assertEquals(PanelHandled(tile(6), Outcome.Silent, PanelEffect.Run(11)), act(Action.Confirm, tile(6), input(commands = 2)))
    }

    @Test
    fun theMouseTileAlwaysTurnsTheModeOffAndOnOnlyWhenItCanWork() {
        val mouse = tile(FunctionTile.Mouse.ordinal)
        fun press(on: Boolean, usable: Boolean) = act(Action.Confirm, mouse, input(tiles = mapOf(FunctionTile.Mouse to mousePlace(on, usable)))).effect
        assertEquals(PanelEffect.SetTile(FunctionTile.Mouse, 1), press(on = false, usable = true))
        assertEquals(PanelEffect.SetTile(FunctionTile.Mouse, 0), press(on = true, usable = true))
        assertEquals(PanelEffect.SetTile(FunctionTile.Mouse, 0), press(on = true, usable = false))
        assertNull(press(on = false, usable = false))
    }

    @Test
    fun onlyARunThatStartsGivesFeedback() {
        assertEquals(Outcome.Confirmed, runOutcome(RunRequest.Started))
        assertEquals(Outcome.Silent, runOutcome(RunRequest.Ignored))
        assertEquals(Outcome.Silent, runOutcome(RunRequest.OtherRuns))
    }

    // Other actions

    @Test
    fun theHostGetsBackTheSecondaryActionAndTheOptionsAction() {
        for (action in listOf(Action.Back, Action.Secondary, Action.Options)) {
            assertEquals(PanelHandled(StartFocus, Outcome.NotHandled), act(action, StartFocus))
        }
    }

    @Test
    fun eachOtherActionDoesNothingAndGivesNoSound() {
        for (action in listOf(Action.Library, Action.Home, Action.Settings)) {
            assertEquals(PanelHandled(tile(1), Outcome.Silent), act(action, tile(1)))
        }
    }

    @Test
    fun aKeyOnASliderWithNoValueIsSilent() {
        val rows = mapOf(PanelRow.Brightness to Place(null, 20))
        for (action in listOf(Action.MoveLeft, Action.MoveRight)) {
            assertEquals(
                PanelHandled(row(PanelRow.Brightness), Outcome.Silent),
                act(action, row(PanelRow.Brightness), input(rows = rows)),
            )
        }
    }
}
