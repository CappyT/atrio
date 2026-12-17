package sh.cappyt.atrio.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StickTest {
    @Test
    fun thresholdIsExclusive() {
        val s = Stick()
        assertNull(s.update(0.5f, 0f, 0))
        assertNull(s.update(0f, -0.5f, 10))
        assertEquals(Action.MoveRight, s.update(0.51f, 0f, 20))
    }

    @Test
    fun fourDirections() {
        assertEquals(Action.MoveRight, Stick().update(1f, 0f, 0))
        assertEquals(Action.MoveLeft, Stick().update(-1f, 0f, 0))
        assertEquals(Action.MoveDown, Stick().update(0f, 1f, 0))
        assertEquals(Action.MoveUp, Stick().update(0f, -1f, 0))
    }

    @Test
    fun firstRepeatAfter400ThenEvery125() {
        val s = Stick()
        assertEquals(Action.MoveRight, s.update(1f, 0f, 1000))
        assertNull(s.update(1f, 0f, 1399))
        assertEquals(Action.MoveRight, s.update(1f, 0f, 1400))
        assertNull(s.update(1f, 0f, 1524))
        assertEquals(Action.MoveRight, s.update(1f, 0f, 1525))
        assertNull(s.update(1f, 0f, 1649))
        assertEquals(Action.MoveRight, s.update(1f, 0f, 1650))
    }

    @Test
    fun returnToNeutralRestartsTheSequence() {
        val s = Stick()
        assertEquals(Action.MoveDown, s.update(0f, 1f, 0))
        assertNull(s.update(0f, 0.2f, 100))
        assertEquals(Action.MoveDown, s.update(0f, 1f, 150))
        assertNull(s.update(0f, 1f, 549))
        assertEquals(Action.MoveDown, s.update(0f, 1f, 550))
    }

    @Test
    fun diagonalPicksTheLargerAxis() {
        assertEquals(Action.MoveRight, Stick().update(0.9f, -0.6f, 0))
        assertEquals(Action.MoveUp, Stick().update(0.6f, -0.9f, 0))
    }

    @Test
    fun diagonalWithOneAxisUnderTheThresholdUsesTheOther() {
        assertEquals(Action.MoveLeft, Stick().update(-0.8f, 0.4f, 0))
    }

    @Test
    fun changeOfDirectionMovesAtOnce() {
        val s = Stick()
        assertEquals(Action.MoveRight, s.update(1f, 0f, 0))
        assertEquals(Action.MoveDown, s.update(0f, 1f, 50))
        assertNull(s.update(0f, 1f, 449))
        assertEquals(Action.MoveDown, s.update(0f, 1f, 450))
    }
}
