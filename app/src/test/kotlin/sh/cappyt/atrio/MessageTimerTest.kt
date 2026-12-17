package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
}
