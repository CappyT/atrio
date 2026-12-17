package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.input.Action

@OptIn(ExperimentalCoroutinesApi::class)
class StickDriverTest {
    private class Rig(scope: TestScope) {
        val runs = mutableListOf<Pair<Long, Action>>()
        val driver = StickDriver(scope.backgroundScope, { scope.currentTime }, { runs += scope.currentTime to it })
    }

    @Test
    fun aStickHeldPastTheThresholdRepeatsWithNoNewEvent() = runTest {
        val rig = Rig(this)
        rig.driver.update(1f, 0f)
        advanceTimeBy(1_000)
        runCurrent()
        val times = rig.runs.map { it.first }
        assertEquals(0L, times.first())
        assertEquals(true, times[1] in 400L..420L, "first repeat at $times")
        assertEquals(true, times.zipWithNext { a, b -> b - a }.drop(1).all { it in 125L..145L }, "repeats at $times")
        assertEquals(true, rig.runs.all { it.second == Action.MoveRight })
    }

    @Test
    fun aStickBelowTheThresholdRunsNothingAndStartsNoTimer() = runTest {
        val rig = Rig(this)
        rig.driver.update(0.5f, 0f)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(emptyList(), rig.runs)
    }

    @Test
    fun aReleaseStopsTheTimer() = runTest {
        val rig = Rig(this)
        rig.driver.update(0f, -1f)
        advanceTimeBy(500)
        val before = rig.runs.size
        rig.driver.update(0f, 0f)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(before, rig.runs.size)
        assertEquals(Action.MoveUp, rig.runs.first().second)
    }

    @Test
    fun stopReleasesTheStickAndANewPushRunsAtOnce() = runTest {
        val rig = Rig(this)
        rig.driver.update(1f, 0f)
        rig.driver.stop()
        advanceTimeBy(100)
        rig.driver.update(1f, 0f)
        assertEquals(2, rig.runs.size)
    }

    @Test
    fun aChangeOfDirectionRunsAtOnce() = runTest {
        val rig = Rig(this)
        rig.driver.update(1f, 0f)
        advanceTimeBy(50)
        rig.driver.update(0f, 1f)
        assertEquals(listOf(Action.MoveRight, Action.MoveDown), rig.runs.map { it.second })
    }
}
