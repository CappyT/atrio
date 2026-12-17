package sh.cappyt.atrio.device

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test

/**
 * The expected values come from adb as instrumentation arguments (`fan`, `performance`, `battery`, `cpuTemp`),
 * read in the same script that runs the test. A test skips when its argument is missing. [fanChangeShows]
 * needs a change of `fan_mode` from outside, at the two `READY` lines of the tag [TAG], so it runs only with `fanChange`.
 */
class DeviceReadingsDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()
    private var readings: DeviceReadings? = null

    @After
    fun stop() {
        readings?.stop()
    }

    private fun started(readings: DeviceReadings): DeviceReadings {
        this.readings = readings
        readings.start()
        return readings
    }

    private fun full(readings: DeviceReadings): DeviceState = runBlocking {
        withTimeout(5.seconds) {
            readings.state.first {
                it.battery != null && it.fanMode != null && it.performanceMode != null && it.cpuTemperature != null
            }
        }
    }

    @Test
    fun fanAndPerformanceEqualTheSettings() {
        val fan = args.getString("fan")
        val performance = args.getString("performance")
        assumeNotNull(fan, performance)
        val state = full(started(DeviceReadings(context)))
        assertEquals(fan!!.toInt(), state.fanMode!!.value)
        assertEquals(performance!!.toInt(), state.performanceMode!!.value)
    }

    @Test
    fun temperatureIsWithinThreeDegreesOfTheCpuZones() {
        val expected = args.getString("cpuTemp")
        assumeNotNull(expected)
        val state = full(started(DeviceReadings(context)))
        val delta = Math.abs(state.cpuTemperature!! - expected!!.toDouble())
        Log.i(TAG, "temperature ${state.cpuTemperature} adb $expected delta $delta")
        assertTrue("delta $delta", delta <= 3.0)
    }

    @Test
    fun batteryLevelEqualsDumpsys() {
        val expected = args.getString("battery")
        assumeNotNull(expected)
        val state = full(started(DeviceReadings(context)))
        assertEquals(expected!!.toInt(), state.battery!!.level)
    }

    @Test
    fun noReadHappensAfterStop() {
        val reads = AtomicInteger()
        val readings = started(DeviceReadings(context, interval = 100.milliseconds, readTemperature = {
            reads.incrementAndGet()
            40.0
        }))
        full(readings)
        readings.stop()
        val countAtStop = reads.get()
        val stateAtStop = readings.state.value
        runBlocking { delay(1.seconds) }
        assertEquals(countAtStop, reads.get())
        assertEquals(stateAtStop, readings.state.value)
    }

    @Test
    fun fanChangeShows() {
        assumeNotNull(args.getString("fanChange"))
        val first = args.getString("fan")!!.toInt()
        val readings = started(DeviceReadings(context))
        assertEquals(first, full(readings).fanMode!!.value)
        Log.i(TAG, "READY1")
        val start = System.nanoTime()
        runBlocking { withTimeout(3.seconds) { readings.state.first { it.fanMode?.value == 5 } } }
        Log.i(TAG, "fan_mode reading changed after ${(System.nanoTime() - start) / 1_000_000} ms")
        assertEquals("sport", readings.state.value.fanMode!!.name)
        readings.stop()
        Log.i(TAG, "READY2")
        runBlocking { delay(4.seconds) }
        assertEquals(5, readings.state.value.fanMode!!.value)
        assertNotNull(VendorSettings(context.contentResolver).readInt(VendorKeys.FanMode))
    }

    private companion object {
        const val TAG = "AtrioDeviceReadings"
    }
}
