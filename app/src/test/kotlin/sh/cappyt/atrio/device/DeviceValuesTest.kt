package sh.cappyt.atrio.device

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.TestTimeSource

@OptIn(ExperimentalTime::class)
class DeviceValuesTest {
    @Test
    fun fanModesHaveStableNames() {
        val names = listOf(0, 1, 4, 5, 6).map { VendorModes.Fan.of(it).name }
        assertEquals(listOf("off", "quiet", "smart", "sport", "custom"), names)
    }

    @Test
    fun performanceModesHaveStableNames() {
        val names = listOf(0, 1, 2).map { VendorModes.Performance.of(it).name }
        assertEquals(listOf("standard", "performance", "high_performance"), names)
    }

    @Test
    fun unknownValueKeepsItsNumberAndHasNoName() {
        assertEquals(ModeValue(7, null), VendorModes.Fan.of(7))
        assertEquals(ModeValue(3, null), VendorModes.Performance.of(3))
    }

    @Test
    fun temperatureIsTheMeanInDegrees() {
        assertEquals(37.5, meanTemperature(listOf("36000\n", "39000\n"))!!, 1e-9)
    }

    @Test
    fun temperatureSkipsTextThatIsNotANumber() {
        assertEquals(40.0, meanTemperature(listOf("40000", "", "Invalid argument"))!!, 1e-9)
        assertNull(meanTemperature(listOf("", "x")))
        assertNull(meanTemperature(emptyList()))
    }

    @Test
    fun batteryLevelIsAPercentOfTheScale() {
        assertEquals(Battery(50, true), battery(100, 200, true))
        assertEquals(Battery(87, false), battery(87, 100, false))
        assertNull(battery(-1, 100, false))
        assertNull(battery(50, 0, false))
    }

    private fun zone(root: File, name: String, type: String, temp: String?) {
        val dir = File(root, name).also { it.mkdirs() }
        File(dir, "type").writeText("$type\n")
        if (temp != null) File(dir, "temp").writeText("$temp\n")
    }

    @Test
    fun cpuTemperatureUsesOnlyZonesWhoseTypeContainsCpu() {
        val root = Files.createTempDirectory("thermal").toFile()
        try {
            zone(root, "thermal_zone0", "cpu-0-0", "30000")
            zone(root, "thermal_zone1", "cpuss-1", "40000")
            zone(root, "thermal_zone2", "gpuss-0", "90000")
            zone(root, "thermal_zone3", "cpu-1-0", null)
            File(root, "cooling_device0").mkdirs()
            assertEquals(35.0, readCpuTemperature(root)!!, 1e-9)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun cpuTemperatureIsNullWithoutZones() {
        assertNull(readCpuTemperature(File("/nonexistent-atrio-thermal")))
    }

    @Test
    fun timerValueShowsTheLastReadForTenSeconds() {
        val clock = TestTimeSource()
        val value = TimerValue<Double>(clock)
        assertNull(value.current())
        value.record(40.0)
        clock += 10.seconds
        assertEquals(40.0, value.current())
        clock += 1.seconds
        assertNull(value.current())
    }

    @Test
    fun failedReadHidesTheValueAtOnce() {
        val clock = TestTimeSource()
        val value = TimerValue<Double>(clock)
        value.record(40.0)
        clock += 1.seconds
        value.record(null)
        assertNull(value.current())
    }

    @Test
    fun readAfterAFailedReadShowsAgain() {
        val clock = TestTimeSource()
        val value = TimerValue<Double>(clock)
        value.record(40.0)
        value.record(null)
        value.record(42.0)
        assertEquals(42.0, value.current())
    }

    @Test
    fun newReadRefreshesTheAge() {
        val clock = TestTimeSource()
        val value = TimerValue<Double>(clock)
        value.record(40.0)
        clock += 9.seconds
        value.record(41.0)
        clock += 9.seconds
        assertEquals(41.0, value.current())
    }
}
