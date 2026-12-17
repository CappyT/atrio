package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.input.Action

class KeyPressesTest {
    @Test
    fun aFirstPressRunsForEveryAction() {
        val presses = KeyPresses()
        for (action in Action.entries) assertEquals(true, presses.shouldRun(action, 0, 0), "$action")
    }

    @Test
    fun aRepeatOfAnActionThatIsNotAMoveNeverRuns() {
        val presses = KeyPresses()
        presses.shouldRun(Action.Confirm, 0, 0)
        for (n in 1..5) assertEquals(false, presses.shouldRun(Action.Confirm, n, n * 500L))
    }

    @Test
    fun aRepeatOfAMoveRunsAtMostEvery125Ms() {
        val presses = KeyPresses()
        assertEquals(true, presses.shouldRun(Action.MoveRight, 0, 1000))
        assertEquals(false, presses.shouldRun(Action.MoveRight, 1, 1050))
        assertEquals(false, presses.shouldRun(Action.MoveRight, 2, 1124))
        assertEquals(true, presses.shouldRun(Action.MoveRight, 3, 1125))
        assertEquals(false, presses.shouldRun(Action.MoveRight, 4, 1200))
        assertEquals(true, presses.shouldRun(Action.MoveRight, 5, 1250))
    }

    @Test
    fun aNewPressOfAMoveRunsAtOnce() {
        val presses = KeyPresses()
        presses.shouldRun(Action.MoveDown, 0, 1000)
        assertEquals(true, presses.shouldRun(Action.MoveDown, 0, 1010))
        assertEquals(false, presses.shouldRun(Action.MoveDown, 1, 1100))
    }

    @Test
    fun theLimitCountsFromThePressForTheFirstRepeat() {
        val presses = KeyPresses()
        presses.shouldRun(Action.MoveUp, 0, 1000)
        assertEquals(false, presses.shouldRun(Action.MoveUp, 1, 1100))
        assertEquals(true, presses.shouldRun(Action.MoveUp, 2, 1130))
    }
}
