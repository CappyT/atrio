package sh.cappyt.atrio.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FocusRowTest {
    @Test
    fun movesRightAndLeft() {
        assertEquals(FocusResult(1, true), FocusRow.move(0, 3, Action.MoveRight))
        assertEquals(FocusResult(0, true), FocusRow.move(1, 3, Action.MoveLeft))
    }

    @Test
    fun stopsAtBothEnds() {
        assertEquals(FocusResult(2, false), FocusRow.move(2, 3, Action.MoveRight))
        assertEquals(FocusResult(0, false), FocusRow.move(0, 3, Action.MoveLeft))
    }

    @Test
    fun otherActionsDoNotMove() {
        for (a in listOf(Action.MoveUp, Action.MoveDown, Action.Confirm, Action.Back)) {
            assertEquals(FocusResult(1, false), FocusRow.move(1, 3, a))
        }
    }

    @Test
    fun emptyRowStaysAtZero() {
        assertEquals(FocusResult(0, false), FocusRow.move(0, 0, Action.MoveRight))
        assertEquals(FocusResult(0, false), FocusRow.move(0, 0, Action.MoveLeft))
        assertEquals(0, FocusRow.clamp(0, 0))
    }

    @Test
    fun clampAfterARemoval() {
        assertEquals(2, FocusRow.clamp(4, 3))
        assertEquals(1, FocusRow.clamp(1, 3))
        assertEquals(0, FocusRow.clamp(-1, 3))
        assertEquals(0, FocusRow.clamp(5, 0))
    }

    @Test
    fun staleIndexMovesAndReportsTheChange() {
        assertEquals(FocusResult(2, true), FocusRow.move(7, 3, Action.MoveRight))
    }
}

class FocusGridTest {
    // 3 columns, 8 items:  0 1 2 / 3 4 5 / 6 7 .
    private fun move(i: Int, a: Action, columns: Int = 3, count: Int = 8) = FocusGrid.move(i, columns, count, a)

    @Test
    fun eachDirection() {
        assertEquals(FocusResult(5, true), move(4, Action.MoveRight))
        assertEquals(FocusResult(3, true), move(4, Action.MoveLeft))
        assertEquals(FocusResult(1, true), move(4, Action.MoveUp))
        assertEquals(FocusResult(7, true), move(4, Action.MoveDown))
    }

    @Test
    fun stopsAtEveryEdge() {
        assertEquals(FocusResult(0, false), move(0, Action.MoveLeft))
        assertEquals(FocusResult(3, false), move(3, Action.MoveLeft))
        assertEquals(FocusResult(2, false), move(2, Action.MoveRight))
        assertEquals(FocusResult(5, false), move(5, Action.MoveRight))
        assertEquals(FocusResult(1, false), move(1, Action.MoveUp))
        assertEquals(FocusResult(7, false), move(7, Action.MoveDown))
    }

    @Test
    fun rightStopsAtTheLastItemOfAShortRow() {
        assertEquals(FocusResult(7, false), move(7, Action.MoveRight))
        assertEquals(FocusResult(7, true), move(6, Action.MoveRight))
    }

    @Test
    fun downIntoAMissingCellGoesToTheLastItem() {
        assertEquals(FocusResult(7, true), move(5, Action.MoveDown))
        assertEquals(FocusResult(7, true), move(2, Action.MoveDown).let { move(it.focus, Action.MoveDown) })
    }

    @Test
    fun upFromTheShortRowKeepsTheColumn() {
        assertEquals(FocusResult(4, true), move(7, Action.MoveUp))
    }

    @Test
    fun oneRow() {
        for (i in 0..3) {
            assertEquals(FocusResult(i, false), move(i, Action.MoveUp, 5, 4))
            assertEquals(FocusResult(i, false), move(i, Action.MoveDown, 5, 4))
        }
        assertEquals(FocusResult(1, true), move(0, Action.MoveRight, 5, 4))
        assertEquals(FocusResult(3, false), move(3, Action.MoveRight, 5, 4))
    }

    @Test
    fun oneColumn() {
        assertEquals(FocusResult(1, true), move(0, Action.MoveDown, 1, 3))
        assertEquals(FocusResult(1, true), move(2, Action.MoveUp, 1, 3))
        assertEquals(FocusResult(2, false), move(2, Action.MoveDown, 1, 3))
        assertEquals(FocusResult(1, false), move(1, Action.MoveLeft, 1, 3))
        assertEquals(FocusResult(1, false), move(1, Action.MoveRight, 1, 3))
    }

    @Test
    fun emptyGridAndClamp() {
        assertEquals(FocusResult(0, false), move(0, Action.MoveDown, 3, 0))
        assertEquals(4, FocusGrid.clamp(9, 5))
        assertEquals(FocusResult(4, true), FocusGrid.move(9, 3, 5, Action.Confirm))
    }
}

class FocusMenuTest {
    private val entries = 4
    private fun move(f: MenuFocus, a: Action, rows: Int = 3) = FocusMenu.move(f, entries, rows, a)

    @Test
    fun upAndDownMoveInTheMenuAndStopAtTheEnds() {
        assertEquals(FocusResult(MenuFocus(1), true), move(MenuFocus(0), Action.MoveDown))
        assertEquals(FocusResult(MenuFocus(0), true), move(MenuFocus(1), Action.MoveUp))
        assertEquals(FocusResult(MenuFocus(0), false), move(MenuFocus(0), Action.MoveUp))
        assertEquals(FocusResult(MenuFocus(3), false), move(MenuFocus(3), Action.MoveDown))
    }

    @Test
    fun newEntryStartsAtRowZero() {
        assertEquals(MenuFocus(2, false, 0), move(MenuFocus(1, false, 2), Action.MoveDown).focus)
    }

    @Test
    fun rightAndConfirmEnterTheContent() {
        assertEquals(FocusResult(MenuFocus(1, true, 0), true), move(MenuFocus(1), Action.MoveRight))
        assertEquals(FocusResult(MenuFocus(1, true, 2), true), move(MenuFocus(1, false, 2), Action.Confirm))
    }

    @Test
    fun emptyContentCannotBeEntered() {
        assertEquals(FocusResult(MenuFocus(1), false), move(MenuFocus(1), Action.MoveRight, 0))
        assertEquals(FocusResult(MenuFocus(1), false), move(MenuFocus(1), Action.Confirm, 0))
    }

    @Test
    fun upAndDownMoveBetweenRowsAndStopAtTheEnds() {
        val c = MenuFocus(1, true, 1)
        assertEquals(FocusResult(MenuFocus(1, true, 2), true), move(c, Action.MoveDown))
        assertEquals(FocusResult(MenuFocus(1, true, 0), true), move(c, Action.MoveUp))
        assertEquals(FocusResult(MenuFocus(1, true, 2), false), move(MenuFocus(1, true, 2), Action.MoveDown))
        assertEquals(FocusResult(MenuFocus(1, true, 0), false), move(MenuFocus(1, true, 0), Action.MoveUp))
    }

    @Test
    fun leftReturnsToTheMenuAndKeepsTheRow() {
        assertEquals(FocusResult(MenuFocus(1, false, 2), true), move(MenuFocus(1, true, 2), Action.MoveLeft))
    }

    @Test
    fun leftInTheMenuAndRightInTheContentDoNothing() {
        assertFalse(move(MenuFocus(1), Action.MoveLeft).changed)
        assertFalse(move(MenuFocus(1, true, 1), Action.MoveRight).changed)
    }

    @Test
    fun confirmInTheContentIsForTheCaller() {
        assertEquals(FocusResult(MenuFocus(1, true, 1), false), move(MenuFocus(1, true, 1), Action.Confirm))
    }

    @Test
    fun clampWhenTheContentShrinks() {
        assertEquals(MenuFocus(1, true, 1), FocusMenu.clamp(MenuFocus(1, true, 5), entries, 2))
        assertEquals(MenuFocus(1, false, 0), FocusMenu.clamp(MenuFocus(1, true, 5), entries, 0))
        assertEquals(MenuFocus(3, false, 0), FocusMenu.clamp(MenuFocus(9), entries, 2))
    }
}

class RepeatLimitTest {
    @Test
    fun firstPressPassesAtOnce() {
        assertTrue(RepeatLimit().allow(0))
    }

    @Test
    fun limitsToEightMovesPerSecond() {
        val limit = RepeatLimit()
        var passed = 0
        for (t in 0L until 1000L step 10L) if (limit.allow(t)) passed++
        assertEquals(8, passed)
    }

    @Test
    fun passesAfterTheInterval() {
        val limit = RepeatLimit()
        assertTrue(limit.allow(1000))
        assertFalse(limit.allow(1124))
        assertTrue(limit.allow(1125))
    }

    @Test
    fun resetLetsTheNextPressThrough() {
        val limit = RepeatLimit()
        limit.allow(1000)
        limit.reset()
        assertTrue(limit.allow(1001))
    }
}
