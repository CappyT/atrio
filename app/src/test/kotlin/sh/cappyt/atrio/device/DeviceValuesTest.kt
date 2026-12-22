package sh.cappyt.atrio.device

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.R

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
    fun eachNamedModeHasItsStringResource() {
        assertEquals(R.string.hub_fan_sport, VendorModes.Fan.text(5))
        assertEquals(R.string.hub_fan_off, VendorModes.Fan.text(0))
        assertEquals(R.string.hub_performance_high, VendorModes.Performance.text(2))
        assertNull(VendorModes.Fan.text(2))
        assertNull(VendorModes.Performance.text(3))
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

    private fun mean(source: String, vararg zones: Pair<String, String?>): Double? {
        val root = Files.createTempDirectory("thermal").toFile()
        try {
            zones.forEachIndexed { index, (type, temp) -> zone(root, "thermal_zone$index", type, temp) }
            return readCpuTemperature(root, source)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun theTemperatureIsTheMeanOfTheZonesInDegrees() {
        assertEquals(37.5, mean("cpu", "cpu-0" to "36000", "cpu-1" to "39000")!!, 1e-9)
        assertEquals(80.0, mean("gpu", "cpu-0" to "36000", "GPUSS-0" to "80000")!!, 1e-9)
    }

    @Test
    fun aZoneThatDoesNotGiveATemperatureIsSkipped() {
        assertEquals(40.0, mean("cpu", "cpu-0" to "40000", "cpu-1" to "", "cpu-2" to "Invalid argument", "cpu-3" to "999000")!!, 1e-9)
        assertNull(mean("cpu", "cpu-0" to "", "cpu-1" to "x"))
        assertNull(mean("cpu"))
    }

    @Test
    fun zonesWithOneTypeCountOnceAndASmallNumberIsDegrees() {
        assertEquals(50.0, mean("cpu", "cpu-0" to "40000", "cpu-0" to "40000", "cpu-1" to "60000")!!, 1e-9)
        assertEquals(45.0, mean("cpu", "cpu-0" to "45")!!, 1e-9)
    }

    @Test
    fun cpuTemperatureIsNullWithoutZones() {
        assertNull(readCpuTemperature(File("/nonexistent-atrio-thermal")))
    }
}
