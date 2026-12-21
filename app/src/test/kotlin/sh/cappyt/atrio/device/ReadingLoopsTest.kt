package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import sh.cappyt.atrio.root.RootResult

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingLoopsTest {
    private var observing = 0
    private var rootCalls = 0

    private fun TestScope.loops() = ReadingLoops(
        scope = backgroundScope,
        polled = PolledReadings(
            update = {},
            readTemperature = { 41.0 },
            interval = 3.seconds,
            readFan = { 3000 },
            readPower = { -6.2 },
            barInterval = 1.seconds,
            readMemory = { 3.1 },
            readRoot = { _: String, _: Duration -> rootCalls++; RootResult.Output(emptyList(), 0) },
            clock = testTimeSource,
        ),
    ) {
        launch {
            observing++
            try {
                awaitCancellation()
            } finally {
                observing--
            }
        }
    }

    private fun TestScope.advance(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    @Test
    fun theBarAloneRunsTheBarReadingsAndNoEventSource() = runTest {
        val loops = loops()
        loops.sync(open = false, barShown = true)
        advance(3.seconds)
        assertEquals(0, observing)
        assertEquals(true, rootCalls > 0)
    }

    @Test
    fun theOpenOverlayRunsTheEventSourcesAndTheyStopAtTheClose() = runTest {
        val loops = loops()
        loops.sync(open = false, barShown = true)
        loops.sync(open = true, barShown = false)
        advance(1.seconds)
        assertEquals(1, observing)
        loops.sync(open = false, barShown = true)
        advance(1.seconds)
        assertEquals(0, observing)
        val calls = rootCalls
        advance(3.seconds)
        assertEquals(true, rootCalls > calls)
    }

    @Test
    fun nothingRunsWithNeitherTheOverlayNorTheBar() = runTest {
        val loops = loops()
        loops.sync(open = true, barShown = true)
        advance(1.seconds)
        loops.sync(open = false, barShown = false)
        advance(1.seconds)
        val calls = rootCalls
        advance(5.seconds)
        assertEquals(0, observing)
        assertEquals(calls, rootCalls)
    }
}
