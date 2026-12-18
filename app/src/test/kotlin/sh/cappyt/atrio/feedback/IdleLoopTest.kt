package sh.cappyt.atrio.feedback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdleLoopTest {
    private var time = 0L
    private val events = mutableListOf<String>()
    private val loop = IdleLoop(10_000, { time }, { events += "start" }, { events += "stop" })

    @Test
    fun aTouchStartsTheLoop() {
        loop.touch()
        assertTrue(loop.running)
        assertEquals(listOf("start"), events)
    }

    @Test
    fun aTouchInsideTheTimeKeepsTheLoopAndMovesItsEnd() {
        loop.touch()
        time = 8_000
        loop.touch()
        assertEquals(listOf("start"), events)
        time = 10_000
        loop.expire()
        assertTrue(loop.running, "the first end no longer counts")
        time = 17_999
        loop.expire()
        assertTrue(loop.running)
        time = 18_000
        loop.expire()
        assertFalse(loop.running)
        assertEquals(listOf("start", "stop"), events)
    }

    @Test
    fun theLoopStopsTenSecondsAfterTheLastTouch() {
        loop.touch()
        time = 9_999
        loop.expire()
        assertTrue(loop.running)
        time = 10_000
        loop.expire()
        assertFalse(loop.running)
        assertEquals(listOf("start", "stop"), events)
    }

    @Test
    fun aTouchAfterTheStopStartsTheLoopAgain() {
        loop.touch()
        time = 10_000
        loop.expire()
        time = 20_000
        loop.touch()
        assertEquals(listOf("start", "stop", "start"), events)
    }

    @Test
    fun cancelStopsTheLoopOnceAndAnExpireAfterItDoesNothing() {
        loop.touch()
        loop.cancel()
        loop.cancel()
        time = 50_000
        loop.expire()
        assertFalse(loop.running)
        assertEquals(listOf("start", "stop"), events)
    }

    @Test
    fun expireWithNoLoopDoesNothing() {
        loop.expire()
        assertEquals(emptyList<String>(), events)
    }
}
