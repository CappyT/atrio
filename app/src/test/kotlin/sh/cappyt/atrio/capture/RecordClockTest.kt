package sh.cappyt.atrio.capture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecordClockTest {
    private val second = 1_000_000L
    private val origin = 7_000 * second

    @Test
    fun tenSecondsRecordedFivePausedTenRecordedEndNearTwentySeconds() {
        val clock = RecordClock(origin)
        val frame = second / 60
        var last = 0L
        var t = origin
        while (t < origin + 10 * second) {
            last = clock.shift(t)!!
            t += frame
        }
        clock.pause(origin + 10 * second)
        while (t < origin + 15 * second) {
            assertNull(clock.shift(t))
            t += frame
        }
        clock.resume(origin + 15 * second)
        while (t < origin + 25 * second) {
            last = clock.shift(t)!!
            t += frame
        }
        assertEquals(20 * second.toDouble(), last.toDouble(), 0.05 * second)
    }

    @Test
    fun theFirstFrameAfterAPauseFollowsTheLastFrameBeforeIt() {
        val clock = RecordClock(origin)
        val before = clock.shift(origin + 10 * second - 16_000)!!
        clock.pause(origin + 10 * second)
        clock.resume(origin + 15 * second)
        val after = clock.shift(origin + 15 * second)!!
        assertEquals(10 * second, after)
        assertTrue(after > before)
    }

    @Test
    fun aFrameInsideAClosedPauseIsDroppedEvenAfterTheResume() {
        val clock = RecordClock(origin)
        clock.pause(origin + 10 * second)
        clock.resume(origin + 15 * second)
        assertNull(clock.shift(origin + 12 * second))
        assertNull(clock.shift(origin + 10 * second))
        assertEquals(10 * second, clock.shift(origin + 15 * second))
    }

    @Test
    fun aTimeInsideAnOpenPauseIsDropped() {
        val clock = RecordClock(origin)
        clock.pause(origin + second)
        assertTrue(clock.isPaused(origin + 2 * second))
        assertFalse(clock.isPaused(origin + second / 2))
        assertNull(clock.shift(origin + 2 * second))
    }

    @Test
    fun twoPausesAddUp() {
        val clock = RecordClock(origin)
        clock.pause(origin + 2 * second)
        clock.resume(origin + 4 * second)
        clock.pause(origin + 6 * second)
        clock.resume(origin + 9 * second)
        assertEquals(5 * second, clock.shift(origin + 10 * second))
    }

    @Test
    fun aTimeBeforeTheOriginIsZero() {
        assertEquals(0L, RecordClock(origin).shift(origin - 5))
    }

    @Test
    fun theRecordedTimeStopsWhileThePauseLasts() {
        val clock = RecordClock(origin)
        assertEquals(10_000L, clock.recordedMillis(origin + 10 * second))
        clock.pause(origin + 10 * second)
        assertEquals(10_000L, clock.recordedMillis(origin + 12 * second))
        clock.resume(origin + 15 * second)
        assertEquals(10_000L, clock.recordedMillis(origin + 15 * second))
        assertEquals(20_000L, clock.recordedMillis(origin + 25 * second))
    }

    @Test
    fun aResumeWithNoPauseChangesNothing() {
        val clock = RecordClock(origin)
        clock.resume(origin + second)
        assertEquals(2 * second, clock.shift(origin + 2 * second))
    }
}
