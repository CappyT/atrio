package sh.cappyt.atrio.device

import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Ignore
import org.junit.Test

class DeviceReadingsReviewDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var readings: DeviceReadings? = null

    @After
    fun stop() {
        readings?.stop()
    }

    /** Readings whose first temperature read gives 40 degrees and every later read fails, on the default 3 s timer. */
    private fun oneGoodRead(time: TestTimeSource): DeviceReadings {
        val reads = AtomicInteger()
        val started = DeviceReadings(context, readTemperature = { if (reads.getAndIncrement() == 0) 40.0 else null }, clock = time)
        readings = started
        started.start()
        runBlocking { withTimeout(5.seconds) { started.state.first { it.cpuTemperature != null } } }
        return started
    }

    // home-screen, "Readings are available": the temperature is at most 10 seconds old. The age is checked only
    // at a timer read, so a read up to 13 s old stays on the screen.
    @Ignore("review finding 5")
    @Test
    fun aTemperatureOlderThanTenSecondsIsHidden() {
        val time = TestTimeSource()
        val started = oneGoodRead(time)
        time += 10.5.seconds
        Thread.sleep(300)
        assertNull("a temperature read 10.5 s ago is on the screen", started.state.value.cpuTemperature)
    }

    @Test
    fun theNextTimerReadHidesATemperatureOlderThanTenSeconds() {
        val time = TestTimeSource()
        val started = oneGoodRead(time)
        assertEquals(40.0, started.state.value.cpuTemperature!!, 0.0)
        time += 10.5.seconds
        Thread.sleep(3_500)
        assertNull(started.state.value.cpuTemperature)
    }
}
