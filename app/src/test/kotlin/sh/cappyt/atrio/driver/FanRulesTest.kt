package sh.cappyt.atrio.driver

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import sh.cappyt.atrio.device.FanCurve

class FanRulesTest {
    private fun at(degrees: Double?): (String) -> Double? = { degrees }

    @Test
    fun theCurveIsTheOneOfTheVendor() {
        val expected = mapOf(
            -5.0 to 0, 24.9 to 0, 25.0 to 10_000, 45.0 to 10_000, 45.8 to 10_500, 55.0 to 16_000, 65.0 to 22_500,
            75.0 to 28_500, 85.0 to 35_000, 95.0 to 42_500, 105.0 to 50_000, 120.0 to 50_000,
        )
        for ((degrees, duty) in expected) assertEquals(duty, FanRules.smart(degrees), "at $degrees")
    }

    @Test
    fun aTemperatureThatDoesNotReadGivesSport() {
        assertEquals(25_000, FanRules.smart(null))
        assertEquals(25_000, FanRules.smart(Double.NaN))
        assertEquals(FanOrder(1, 25_000, 4_000), FanMachine(mode = 4).order(at(null)))
    }

    @Test
    fun eachModeHasItsDuty() {
        fun order(mode: Int?, speed: Int? = null) = FanMachine(mode, speed).order(at(55.0))
        assertEquals(FanOrder(0, 0, 10_000), order(0))
        assertEquals(FanOrder(1, 12_000, 10_000), order(1))
        assertEquals(FanOrder(1, 12_000, 10_000), order(null))
        assertEquals(FanOrder(1, 16_000, 4_000), order(4))
        assertEquals(FanOrder(1, 25_000, 10_000), order(5))
        assertEquals(FanOrder(1, 16_000, 4_000), order(9))
        assertEquals(FanOrder(1, 37_500, 10_000), order(6, 50))
    }

    @Test
    fun theCustomSpeedIsAShareOrARawDuty() {
        val expected = mapOf<Int?, Int>(0 to 25_000, 100 to 50_000, 101 to 101, 30_000 to 30_000, 90_000 to 50_000, -1 to 0, null to 25_000)
        for ((speed, duty) in expected) assertEquals(duty, FanRules.custom(speed), "for $speed")
    }

    @Test
    fun theSourceIsTheGpuOnlyWhenTheKeySaysSo() {
        val temperature = { zones: String -> if (zones == "gpu") 85.0 else 45.0 }
        assertEquals(10_000, FanMachine(4, source = null).order(temperature).duty)
        assertEquals(10_000, FanMachine(4, source = "CPU").order(temperature).duty)
        assertEquals(35_000, FanMachine(4, source = "GPU").order(temperature).duty)
    }

    @Test
    fun ninetyDegreesRunsTheFanInEveryMode() {
        for (mode in listOf(0, 1)) assertEquals(FanOrder(1, 25_000, 10_000), FanMachine(mode).order(at(90.0)))
        assertEquals(25_000, FanMachine(6, speed = 101).order(at(95.0)).duty)
        assertEquals(50_000, FanMachine(6, speed = 100).order(at(95.0)).duty)
        assertEquals(FanOrder(0, 0, 10_000), FanMachine(0).order(at(89.9)))
    }

    @Test
    fun theFanRestsOnlyWithTheScreenOffAndNoCharge() {
        assertEquals(FanOrder(0, 0, null), FanMachine(5, screenOn = false).order(at(40.0)))
        assertEquals(25_000, FanMachine(5, screenOn = false, charging = true).order(at(40.0)).duty)
    }

    @Test
    fun aChargeIsSmartUntilItsEndOrAChoiceOfTheOwner() {
        val charging = FanMachine(mode = 0).withCharging(true)
        assertEquals(16_000, charging.order(at(55.0)).duty)
        assertEquals(0, charging.withCharging(false).order(at(55.0)).duty)
        assertTrue(charging.withKeys(0, null, "GPU").smartForCharge)
        assertEquals(12_000, charging.withKeys(1, null, null).order(at(55.0)).duty)
        assertFalse(charging.withKeys(0, 40, null).smartForCharge)
        assertFalse(charging.withKeys(1, null, null).withCharging(true).smartForCharge)
        assertEquals(0, charging.copy(chargeSmart = false).order(at(55.0)).duty)
    }

    @Test
    fun anOwnCurveChangesSmartAndNothingElse() {
        val curve = FanCurve(listOf(20, 20, 20, 20, 70))
        assertEquals(listOf(0, 10_000, 10_000, 22_500, 35_000, 50_000), listOf(20.0, 45.0, 85.0, 95.0, 105.0, 106.0).map { FanRules.smart(it, curve) })
        assertEquals(12_000, FanMachine(1, curve = curve).order(at(60.0)).duty)
    }

    @Test
    fun aHotGpuRunsTheFanTooWithACurveThatDoesNot() {
        val curve = FanCurve(listOf(20, 20, 20, 20, 70))
        val gpuIsHot = { zones: String -> if (zones == "gpu") 90.0 else 50.0 }
        for (source in listOf("CPU", "GPU")) assertEquals(25_000, FanMachine(4, source = source, curve = curve).order(gpuIsHot).duty)
        assertEquals(FanOrder(1, 25_000, 10_000), FanMachine(0).order(gpuIsHot))
    }
}
