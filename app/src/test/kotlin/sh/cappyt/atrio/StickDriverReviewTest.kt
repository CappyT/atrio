package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.RepeatLimit

@OptIn(ExperimentalCoroutinesApi::class)
class StickDriverReviewTest {
    // HomeActivity gives the left stick and the hat axes of each motion event to two drivers that both call hub::act.
    // They pass one repeat limit, so the D-pad and the stick held together do not move twice per repeat.
    @Test
    fun theStickAndTheHatHeldTogetherMoveAtMostEightTimesASecond() = runTest {
        val runs = mutableListOf<Pair<Long, Action>>()
        val run: (Action) -> Unit = { runs += currentTime to it }
        val limit = RepeatLimit()
        val stick = StickDriver(backgroundScope, { currentTime }, run, limit)
        val hat = StickDriver(backgroundScope, { currentTime }, run, limit)
        stick.update(1f, 0f)
        hat.update(1f, 0f)
        advanceTimeBy(2_000)
        runCurrent()
        // One driver alone: a move at once, one at 400 ms, then one each 125 ms: 14 in 2 s. The second control adds
        // its own first press, which runs at once as a first key press does. Its repeats pass the shared limit.
        assertTrue(runs.size <= 15, "${runs.size} moves in 2 s")
        assertTrue(runs.drop(2).zipWithNext { a, b -> b.first - a.first }.all { it >= 125 }, "moves at ${runs.map { it.first }}")
    }

    // The mechanism of review finding 1: a driver repeats until its next update. When the window loses focus with
    // no pause (the notification shade), the release goes to another window and the driver never gets it.
    @Test
    fun aDriverWithNoReleaseRepeatsUntilItsNextUpdate() = runTest {
        val runs = mutableListOf<Long>()
        val driver = StickDriver(backgroundScope, { currentTime }, { runs += currentTime })
        driver.update(0f, 1f)
        advanceTimeBy(60_000)
        runCurrent()
        assertTrue(runs.size > 400, "${runs.size} moves in 60 s with no event")
        driver.stop()
        val stopped = runs.size
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(stopped, runs.size)
    }

    @Test
    fun aKeyRepeatAndTheStickShareOneLimit() = runTest {
        val limit = RepeatLimit()
        val runs = mutableListOf<Long>()
        val driver = StickDriver(backgroundScope, { currentTime }, { runs += currentTime }, limit)
        val presses = KeyPresses(limit)
        driver.update(0f, 1f)
        runCurrent()
        assertEquals(listOf(0L), runs)
        // A repeat of a held D-pad key 50 ms after the stick move does not pass.
        advanceTimeBy(50)
        assertEquals(false, presses.shouldRun(Action.MoveDown, 1, currentTime))
        advanceTimeBy(75)
        assertEquals(true, presses.shouldRun(Action.MoveDown, 2, currentTime))
        // The stick repeat is due at 400 ms.
        advanceTimeBy(275)
        runCurrent()
        assertEquals(listOf(0L, 400L), runs)
    }

    @Test
    fun bothDriversStopWhenTheWindowLosesItsFocus() = runTest {
        val runs = mutableListOf<Long>()
        val input = StickInput(backgroundScope, { currentTime }, { runs += currentTime })
        input.update(0f, 1f, 1f, 0f)
        advanceTimeBy(1_000)
        runCurrent()
        assertTrue(runs.isNotEmpty())
        input.onWindowFocusChanged(false)
        val stopped = runs.size
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(stopped, runs.size, "a driver moved after the focus loss")
    }

    @Test
    fun aGainOfFocusStartsNoDriverAndTheNextMotionEventDoes() = runTest {
        val runs = mutableListOf<Long>()
        val input = StickInput(backgroundScope, { currentTime }, { runs += currentTime })
        input.update(0f, 1f, 0f, 0f)
        input.onWindowFocusChanged(false)
        input.onWindowFocusChanged(true)
        val stopped = runs.size
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(stopped, runs.size)
        input.update(0f, 1f, 0f, 0f)
        advanceTimeBy(500)
        runCurrent()
        assertTrue(runs.size > stopped)
    }
}
