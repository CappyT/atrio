package sh.cappyt.atrio

import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.input.Action

@OptIn(ExperimentalCoroutinesApi::class)
class StickDriverReviewTest {
    // HomeActivity gives the left stick and the hat axes of each motion event to two drivers that both call hub::act.
    // Each driver has its own repeat clock, so the D-pad and the stick held together move twice per repeat.
    @Ignore("review finding 6")
    @Test
    fun theStickAndTheHatHeldTogetherMoveAtMostEightTimesASecond() = runTest {
        val runs = mutableListOf<Pair<Long, Action>>()
        val run: (Action) -> Unit = { runs += currentTime to it }
        val stick = StickDriver(backgroundScope, { currentTime }, run)
        val hat = StickDriver(backgroundScope, { currentTime }, run)
        stick.update(1f, 0f)
        hat.update(1f, 0f)
        advanceTimeBy(2_000)
        runCurrent()
        // One driver alone: a move at once, one at 400 ms, then one each 125 ms: 14 in 2 s.
        assertTrue(runs.size <= 14, "${runs.size} moves in 2 s")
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
}
