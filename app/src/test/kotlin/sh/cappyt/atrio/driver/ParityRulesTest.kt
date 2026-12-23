package sh.cappyt.atrio.driver

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import sh.cappyt.atrio.device.ButtonFunctions
import sh.cappyt.atrio.device.ExtraButton
import sh.cappyt.atrio.schemes.ParcelSink
import sh.cappyt.atrio.schemes.SchemeInputs

class ParityRulesTest {
    @Test
    fun eachButtonHasTheVendorListWithItsDefaultFirst() {
        assertEquals(listOf(98, 101, 4), ExtraButton.entries.map { it.codes.first() })
        val vendor = listOf(110, 187, 3, 109, 108, 4, 96, 97, 99, 100, 102, 104, 106, 103, 105, 107, 20, 19, 21, 22, 0)
        assertEquals(listOf(98) + vendor, ExtraButton.M1.codes)
        assertEquals(listOf(4) + (vendor - 4), ExtraButton.Back.codes)
        assertTrue(ButtonFunctions.Gamepad.values.all { it in SchemeInputs.Keys })
    }

    @Test
    fun theMouseSchemeHasTheValuesOfTheVendor() {
        val scheme = MouseScheme.scheme(MouseSettings())
        val (pointer, scroll) = scheme.elements
        assertEquals(listOf<Any>("LEFT_JOYSTICK", 3001, 50_007_500, 500_050, 2, 1500), listOf<Any>(pointer.name, pointer.type, pointer.touchCenter, pointer.sensitivity, pointer.mouseMode, pointer.radius))
        assertEquals(listOf<Any>("RIGHT_JOYSTICK", 3003, 25_005_000, 1_000_100, 0), listOf<Any>(scroll.name, scroll.type, scroll.touchCenter, scroll.sensitivity, scroll.mouseMode))
        val click = scheme.elements.single { it.name == "A" }
        assertEquals(listOf(3015, 42_003_800, 0, 850, 1500, 300), listOf(click.type, click.touchCenter, click.targetCode, click.radius, click.width, click.duration))
        assertEquals(listOf(4, 187, 3, 24, 25), listOf("B", "X", "Y", "R2", "L2").map { name -> scheme.elements.single { it.name == name }.targetCode })
        assertTrue(scheme.elements.all { it.hidden } && scheme.elements.filterNot { it.isStick }.all { it.followIndicator })
        assertFalse(scheme.elements.any { it.name == "HOME" })
    }

    @Test
    fun theMouseSettingsTakeOnlyTheirRangeAndTheOtherStickScrolls() {
        assertEquals(MouseSettings(), MouseSettings.of(null, "x", ""))
        assertEquals(MouseSettings(20, 100, true), MouseSettings.of("0", "900", "1"))
        assertEquals("RIGHT_JOYSTICK", MouseScheme.scheme(MouseSettings(rightStick = true)).elements.first().name)
    }

    private class Recorded(val values: MutableList<Any?> = mutableListOf()) : ParcelSink, ParcelSource {
        override fun string(value: String?) { values += value }
        override fun int(value: Int) { values += value }
        override fun long(value: Long) = error("no long")
        override fun float(value: Float) = error("no float")
        override fun flag(value: Boolean) { values += value }
        override fun string() = values.removeAt(0) as String?
        override fun int() = values.removeAt(0) as Int
        override fun flag() = values.removeAt(0) as Boolean
    }

    @Test
    fun theGyroConfigKeepsTheOrderOfTheVendorAndTheHiddenValues() {
        val config = GyroConfig(true, "L2", true, 60, 10, 2, 3, -4, 5)
        val parcel = Recorded().also(config::write)
        assertEquals(listOf<Any?>(true, "L2", 1, 60, 10, 2, 3, -4, 5), parcel.values.toList())
        assertEquals(config, GyroConfig.read(parcel))
        assertEquals(GyroConfig(false, "L1", false, 100, 35, 7, 8, 9, 10), GyroConfig(false, "HOME", false, 400, 99, 7, 8, 9, 10).safe())
    }

    /** The divisor of `SensorMonitor` of the Controller Driver. A negative one turns the direction around. */
    @Test
    fun noChoiceOfTheGyroTurnsTheDirectionAround() {
        for (s in GyroConfig.Sensitivities) for (d in GyroConfig.DeadZones) {
            assertTrue(3.0 / ((s + 20) / 50.0) - 0.03 * (d + 3) > 0.1, "sensitivity $s, dead zone $d")
        }
    }

    @Test
    fun aBandTakesTheGainOfTheNearestFrequency() {
        val bass = EqualizerRules.gains(2, null)
        fun level(hertz: Int) = EqualizerRules.level(bass, hertz, -1500, 1500)
        assertEquals(listOf(0, 750, 600, 0, -150), listOf(60, 230, 500, 910, 14_000).map(::level))
        assertEquals(1500, EqualizerRules.level(List(10) { 10 }, 16_000, -1500, 1500))
        assertEquals(-900, EqualizerRules.level(List(10) { -10 }, 1, -900, 1200))
    }

    @Test
    fun anOwnCurveThatDoesNotParseIsFlat() {
        val own = "1,2,3,4,5,-5,-4,-3,-2,10"
        assertEquals(listOf(1, 2, 3, 4, 5, -5, -4, -3, -2, 10), EqualizerRules.gains(7, own))
        for (text in listOf(null, "", "1,2", "$own,1", own.replace("10", "11"), own.replace("10", "x"))) {
            assertEquals(List(10) { 0 }, EqualizerRules.gains(7, text), "for $text")
        }
        assertEquals(List(10) { 0 }, EqualizerRules.gains(null, own))
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), EqualizerRules.Presets)
    }
}
