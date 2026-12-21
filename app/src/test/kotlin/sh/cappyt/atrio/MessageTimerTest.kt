package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class MessageTimerTest {
    @Test
    fun aMessageShowsFor4Seconds() = runTest {
        val timer = MessageTimer(backgroundScope)
        assertNull(timer.text.value)
        timer.say("one")
        runCurrent()
        assertEquals("one", timer.text.value)
        advanceTimeBy(3_999)
        assertEquals("one", timer.text.value)
        advanceTimeBy(1)
        runCurrent()
        assertNull(timer.text.value)
    }

    @Test
    fun aNewMessageReplacesTheOneOnTheScreenAndRestartsTheTimer() = runTest {
        val timer = MessageTimer(backgroundScope)
        timer.say("one")
        advanceTimeBy(3_000)
        timer.say("two")
        assertEquals("two", timer.text.value)
        advanceTimeBy(3_999)
        assertEquals("two", timer.text.value)
        advanceTimeBy(1)
        runCurrent()
        assertNull(timer.text.value)
    }

    @Test
    fun theSameTextAgainRestartsTheTimer() = runTest {
        val timer = MessageTimer(backgroundScope)
        timer.say("one")
        advanceTimeBy(3_000)
        timer.say("one")
        advanceTimeBy(3_000)
        assertEquals("one", timer.text.value)
    }

    @Test
    fun aMessageWithItsOwnDurationShowsForThatTime() = runTest {
        val timer = MessageTimer(backgroundScope)
        timer.say("warning", 2.seconds)
        advanceTimeBy(1_999)
        assertEquals("warning", timer.text.value)
        advanceTimeBy(1)
        runCurrent()
        assertNull(timer.text.value)
        timer.say("normal")
        advanceTimeBy(3_999)
        assertEquals("normal", timer.text.value)
    }

    @Test
    fun clearRemovesTheMessageAndItsTimer() = runTest {
        val timer = MessageTimer(backgroundScope)
        timer.say("one")
        timer.clear()
        assertNull(timer.text.value)
        timer.say("two")
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals("two", timer.text.value)
    }
}
