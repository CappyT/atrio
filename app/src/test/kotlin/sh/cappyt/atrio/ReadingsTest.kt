package sh.cappyt.atrio

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.device.VendorModes

class ReadingsTest {
    @Test
    fun eachNamedFanModeHasItsText() {
        val expected = mapOf(
            0 to R.string.hub_fan_off,
            1 to R.string.hub_fan_quiet,
            4 to R.string.hub_fan_smart,
            5 to R.string.hub_fan_sport,
            6 to R.string.hub_fan_custom,
        )
        for ((value, text) in expected) assertEquals(text, fanModeText(VendorModes.Fan.of(value)))
    }

    @Test
    fun eachNamedPerformanceModeHasItsText() {
        assertEquals(R.string.hub_performance_standard, performanceModeText(VendorModes.Performance.of(0)))
        assertEquals(R.string.hub_performance_performance, performanceModeText(VendorModes.Performance.of(1)))
        assertEquals(R.string.hub_performance_high, performanceModeText(VendorModes.Performance.of(2)))
    }

    @Test
    fun aModeWithNoNameHasNoText() {
        assertNull(fanModeText(VendorModes.Fan.of(9)))
        assertNull(performanceModeText(VendorModes.Performance.of(7)))
    }

    @Test
    fun temperatureIsRoundedToWholeDegrees() {
        assertEquals(41, wholeDegrees(40.5))
        assertEquals(40, wholeDegrees(40.49))
        assertEquals(0, wholeDegrees(0.2))
    }

    @Test
    fun englishAndItalianDefineTheSameStrings() {
        fun names(path: String) = Regex("""<string name="([a-z0-9_]+)"""")
            .findAll(File(path).readText()).map { it.groupValues[1] }.toSet()
        val english = names("src/main/res/values/strings_hub.xml")
        val italian = names("src/main/res/values-it/strings_hub.xml")
        assertEquals(english, italian)
        assertEquals(true, english.size >= 10)
    }
}
