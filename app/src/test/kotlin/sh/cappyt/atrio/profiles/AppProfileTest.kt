package sh.cappyt.atrio.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import sh.cappyt.atrio.device.ClockLimits

class AppProfileTest {
    private fun profile(vararg values: Pair<ProfileValue, Int>) = AppProfile(mapOf(*values))

    @Test
    fun writeOrderStartsWithTheStyleAndHoldsEachValueOnce() {
        assertEquals(
            listOf(
                ProfileValue.ControllerStyle,
                ProfileValue.TriggerMode,
                ProfileValue.Performance,
                ProfileValue.CpuLimit,
                ProfileValue.GpuLimit,
                ProfileValue.FanMode,
                ProfileValue.FanSpeed,
                ProfileValue.RefreshRate,
            ),
            ProfileValue.writeOrder,
        )
        assertEquals(ProfileValue.entries.toSet(), ProfileValue.writeOrder.toSet())
    }

    @Test
    fun theOrderOfTheEnumIsTheOrderOfTheSummary() {
        assertEquals(
            listOf("performance", "fan_mode", "fan_speed", "refresh_rate", "controller_style", "trigger_mode", "cpu_limit", "gpu_limit"),
            ProfileValue.entries.map { it.key },
        )
    }

    @Test
    fun anEmptyProfileIsNotValid() {
        assertFalse(AppProfile(emptyMap()).isValid)
    }

    @Test
    fun oneValueIsValid() {
        assertTrue(profile(ProfileValue.Performance to 2).isValid)
    }

    @Test
    fun aFanSpeedWithTheCustomFanModeIsValid() {
        assertTrue(profile(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 40).isValid)
    }

    @Test
    fun aFanSpeedWithAnotherFanModeIsNotValid() {
        assertFalse(profile(ProfileValue.FanMode to 5, ProfileValue.FanSpeed to 40).isValid)
    }

    @Test
    fun aFanSpeedWithNoFanModeIsNotValid() {
        assertFalse(profile(ProfileValue.FanSpeed to 40).isValid)
    }

    @Test
    fun eachValueTakesOnlyItsNumbers() {
        assertTrue((0..2).all(ProfileValue.Performance::takes))
        assertFalse(ProfileValue.Performance.takes(3))
        assertEquals(listOf(0, 1, 4, 5, 6), (-1..8).filter(ProfileValue.FanMode::takes))
        assertEquals((0..100 step 5).toList(), (-5..105).filter(ProfileValue.FanSpeed::takes))
        assertTrue(ProfileValue.RefreshRate.takes(60) && ProfileValue.RefreshRate.takes(90))
        assertFalse(ProfileValue.RefreshRate.takes(0))
        assertEquals(listOf(0, 1), (-1..2).filter(ProfileValue.ControllerStyle::takes))
        assertEquals(listOf(0, 1, 2), (-1..3).filter(ProfileValue.TriggerMode::takes))
        assertEquals(ClockLimits.CpuValues, (-1..9).filter(ProfileValue.CpuLimit::takes))
        assertEquals(ClockLimits.GpuValues, (-1..9).filter(ProfileValue.GpuLimit::takes))
    }
}
