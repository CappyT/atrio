package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

@OptIn(ExperimentalCoroutinesApi::class)
class PolledReadingsTest {
    private val state = MutableStateFlow(DeviceState())
    private val commands = mutableListOf<String>()
    private var counter = 1000L
    private var ticks = 0L
    private var fanReads = 0
    private var powerReads = 0
    private var rootResult: RootResult? = null

    private suspend fun root(command: String, limit: Duration): RootResult {
        commands += command
        rootResult?.let { return it }
        counter += 60
        ticks += 100
        val idle = ticks * 2 / 3
        return RootResult.Output(
            listOf("cpu  ${ticks - idle} 0 0 $idle 0 0 0 0", "Result: Parcel(%08x '....')".format(counter)),
            0,
        )
    }

    private fun TestScope.advance(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    private fun TestScope.polled() = PolledReadings(
        update = { transform -> state.update(transform) },
        readTemperature = { 41.0 },
        interval = 3.seconds,
        readFan = { fanReads++; 3000 },
        readPower = { powerReads++; -6.2 },
        barInterval = 1.seconds,
        readMemory = { 3.1 },
        readRoot = ::root,
        clock = testTimeSource,
    ).also { backgroundScope.launch { it.run() } }

    @Test
    fun noRootCallHappensWhileBarReadingsAreOff() = runTest {
        polled()
        advance(10.seconds)
        assertEquals(emptyList(), commands)
        assertNull(state.value.frameRate)
        assertNull(state.value.cpuLoad)
        assertNull(state.value.memoryUsed)
    }

    @Test
    fun oneRootCallHappensEachSecondWhileBarReadingsAreOn() = runTest {
        val polled = polled()
        polled.setBarReadings(true)
        runCurrent()
        assertEquals(1, commands.size)
        advance(1.seconds)
        assertEquals(2, commands.size)
        advance(2.seconds)
        assertEquals(4, commands.size)
        assertEquals(listOf(BAR_COMMAND), commands.distinct())
    }

    @Test
    fun theReadingsAppearAfterTheSecondRead() = runTest {
        val polled = polled()
        polled.setBarReadings(true)
        runCurrent()
        assertNull(state.value.frameRate)
        assertEquals(3.1, state.value.memoryUsed)
        advance(1.seconds)
        assertEquals(60, state.value.frameRate)
        assertEquals(33, state.value.cpuLoad)
    }

    @Test
    fun turningTheBarOffStopsTheCallsAndHidesTheReadings() = runTest {
        val polled = polled()
        polled.setBarReadings(true)
        advance(2.seconds)
        polled.setBarReadings(false)
        runCurrent()
        val calls = commands.size
        advance(5.seconds)
        assertEquals(calls, commands.size)
        assertNull(state.value.frameRate)
        assertNull(state.value.cpuLoad)
        assertNull(state.value.memoryUsed)
    }

    @Test
    fun aFailedRootCallHidesTheTwoReadingsAndKeepsTheOthers() = runTest {
        val polled = polled()
        rootResult = RootResult.Failure(RootFailure.Busy)
        polled.setBarReadings(true)
        advance(2.seconds)
        val now = state.value
        assertNull(now.frameRate)
        assertNull(now.cpuLoad)
        assertEquals(3.1, now.memoryUsed)
        assertEquals(41.0, now.cpuTemperature)
        assertEquals(-6.2, now.power)
    }

    @Test
    fun withOnlyTheBarOnThePowerIsReadEachSecondAndTheFanNever() = runTest {
        val polled = polled()
        polled.setBarReadings(true)
        runCurrent()
        assertEquals(1, powerReads)
        advance(1.seconds)
        assertEquals(2, powerReads)
        advance(2.seconds)
        assertEquals(4, powerReads)
        assertEquals(0, fanReads)
        assertNull(state.value.fanSpeed)
        assertEquals(-6.2, state.value.power)
    }

    @Test
    fun functionReadingsStillReadTheFanAndThePowerEachInterval() = runTest {
        val polled = polled()
        polled.setFunctionReadings(true)
        runCurrent()
        assertEquals(3000, state.value.fanSpeed)
        advance(3.seconds)
        assertEquals(2, fanReads)
        assertEquals(emptyList(), commands)
    }

    @Test
    fun turningTheBarOffKeepsThePowerOfTheFunctionReadings() = runTest {
        val polled = polled()
        polled.setFunctionReadings(true)
        polled.setBarReadings(true)
        runCurrent()
        polled.setBarReadings(false)
        runCurrent()
        assertEquals(-6.2, state.value.power)
        assertEquals(3000, state.value.fanSpeed)
    }
}
