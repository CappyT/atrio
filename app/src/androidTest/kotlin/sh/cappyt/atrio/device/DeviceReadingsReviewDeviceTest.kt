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

    // home-screen, "Readings are available": a value that cannot be read is hidden at the read that fails, so a
    // temperature never stays on the screen after a failed read, also when the 10 s rule has not run out.
    @Test
    fun aFailedReadHidesTheTemperatureAtThatRead() {
        val started = oneGoodRead(TestTimeSource())
        assertEquals(40.0, started.state.value.cpuTemperature!!, 0.0)
        Thread.sleep(3_500)
        assertNull("a temperature is on the screen after a failed read", started.state.value.cpuTemperature)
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
