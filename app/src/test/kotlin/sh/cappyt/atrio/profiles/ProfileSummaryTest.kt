package sh.cappyt.atrio.profiles

import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileSummaryTest {
    private val fake: (ProfileValue, Int) -> String = { value, number -> "${value.key}:$number" }
    private val wrap: (String) -> String = { "Profile: $it" }

    @Test
    fun oneValue() {
        val profile = AppProfile(mapOf(ProfileValue.Performance to 2))
        assertEquals("Profile: performance:2", ProfileSummary.text(profile, fake, wrap))
    }

    @Test
    fun sixValuesFollowTheOrderOfTheValues() {
        val profile = AppProfile(
            mapOf(
                ProfileValue.TriggerMode to 1,
                ProfileValue.ControllerStyle to 1,
                ProfileValue.RefreshRate to 60,
                ProfileValue.FanSpeed to 40,
                ProfileValue.FanMode to 6,
                ProfileValue.Performance to 2,
            ),
        )
        assertEquals(
            "Profile: performance:2, fan_mode:6, fan_speed:40, refresh_rate:60, controller_style:1, trigger_mode:1",
            ProfileSummary.text(profile, fake, wrap),
        )
    }

    @Test
    fun theFanSpeedUsesTheTextFunction() {
        val text: (ProfileValue, Int) -> String = { value, number -> if (value == ProfileValue.FanSpeed) "fan $number%" else "x" }
        val profile = AppProfile(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 40))
        assertEquals("x, fan 40%", ProfileSummary.text(profile, text) { it })
    }
}
