package sh.cappyt.atrio.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileCodecTest {
    private fun profile(vararg values: Pair<ProfileValue, Int>) = AppProfile(mapOf(*values))

    @Test
    fun eachValueHasItsName() {
        val names = mapOf(
            ProfileValue.Performance to "performance=2",
            ProfileValue.FanMode to "fan_mode=5",
            ProfileValue.RefreshRate to "refresh_rate=120",
            ProfileValue.ControllerStyle to "controller_style=1",
            ProfileValue.TriggerMode to "trigger_mode=0",
        )
        for ((value, text) in names) {
            val number = text.substringAfter('=').toInt()
            assertEquals(profile(value to number), ProfileCodec.profile(text), text)
            assertEquals(text, ProfileCodec.text(profile(value to number)), text)
        }
        assertEquals(
            profile(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 35),
            ProfileCodec.profile("fan_mode=6;fan_speed=35"),
        )
    }

    @Test
    fun theTextFollowsTheOrderOfTheEnum() {
        val profile = profile(ProfileValue.TriggerMode to 1, ProfileValue.Performance to 2, ProfileValue.FanMode to 5)
        assertEquals("performance=2;fan_mode=5;trigger_mode=1", ProfileCodec.text(profile))
    }

    @Test
    fun aPairWithAnUnknownNameIsDropped() {
        assertEquals(profile(ProfileValue.Performance to 2), ProfileCodec.profile("brightness=5;performance=2"))
    }

    @Test
    fun aPairWithANumberThatItsValueDoesNotTakeIsDropped() {
        assertEquals(
            profile(ProfileValue.Performance to 1),
            ProfileCodec.profile("performance=1;fan_mode=2;controller_style=2;trigger_mode=3"),
        )
        assertEquals(profile(ProfileValue.FanMode to 6), ProfileCodec.profile("fan_mode=6;fan_speed=42"))
    }

    @Test
    fun aPairThatIsNotANumberOrHasNoEqualsIsDropped() {
        assertEquals(profile(ProfileValue.Performance to 1), ProfileCodec.profile("performance=1;fan_mode=x;trigger_mode;;"))
    }

    @Test
    fun aRefreshRateOf90IsKept() {
        assertEquals(profile(ProfileValue.RefreshRate to 90), ProfileCodec.profile("refresh_rate=90"))
    }

    @Test
    fun aRefreshRateOutsideOneToThousandIsDropped() {
        assertNull(ProfileCodec.profile("refresh_rate=0"))
        assertNull(ProfileCodec.profile("refresh_rate=1001"))
    }

    @Test
    fun aProfileThatIsNotValidAfterTheDropIsNull() {
        assertNull(ProfileCodec.profile(""))
        assertNull(ProfileCodec.profile("brightness=5"))
        assertNull(ProfileCodec.profile("performance=7"))
        assertNull(ProfileCodec.profile("fan_speed=40"))
        assertNull(ProfileCodec.profile("fan_mode=5;fan_speed=40"))
    }

    @Test
    fun aProfileRoundTrips() {
        val profile = profile(
            ProfileValue.Performance to 2,
            ProfileValue.FanMode to 6,
            ProfileValue.FanSpeed to 100,
            ProfileValue.RefreshRate to 120,
            ProfileValue.ControllerStyle to 0,
            ProfileValue.TriggerMode to 2,
        )
        assertEquals(profile, ProfileCodec.profile(ProfileCodec.text(profile)))
    }

    @Test
    fun aStateReadsTheValuesOfBeforeWithThePrefix() {
        val state = ProfileCodec.state("active=org.dolphinemu;before.performance=0;before.fan_mode=1;applied=performance")
        assertEquals(
            ProfileState(
                "org.dolphinemu",
                mapOf(ProfileValue.Performance to 0, ProfileValue.FanMode to 1),
                setOf(ProfileValue.Performance),
            ),
            state,
        )
    }

    @Test
    fun aStateWithNoAppliedTakesTheValuesOfTheProfileOfTheActivePackage() {
        val profiles = mapOf("a.b" to AppProfile(mapOf(ProfileValue.Performance to 2, ProfileValue.TriggerMode to 1)))
        assertEquals(
            setOf(ProfileValue.Performance, ProfileValue.TriggerMode),
            ProfileCodec.state("active=a.b;before.performance=0", profiles)?.applied,
        )
        assertEquals(emptySet(), ProfileCodec.state("active=a.b;before.performance=0")?.applied)
        assertEquals(emptySet(), ProfileCodec.state("active=a.b;applied=", profiles)?.applied)
    }

    @Test
    fun aStateDropsUnknownNamesOfApplied() {
        assertEquals(
            setOf(ProfileValue.FanMode, ProfileValue.RefreshRate),
            ProfileCodec.state("active=a.b;applied=fan_mode,brightness,refresh_rate")?.applied,
        )
    }

    @Test
    fun aStateDropsUnknownNamesAndNumbersThatAValueDoesNotTake() {
        val state = ProfileCodec.state("active=a.b;before.brightness=5;before.performance=9;before.trigger_mode=2;fan_mode=1")
        assertEquals(ProfileState("a.b", mapOf(ProfileValue.TriggerMode to 2), emptySet()), state)
    }

    @Test
    fun aStateWithNoActivePackageIsNull() {
        assertNull(ProfileCodec.state(""))
        assertNull(ProfileCodec.state("active=;before.performance=0"))
        assertNull(ProfileCodec.state("before.performance=0"))
    }

    @Test
    fun aStateKeepsAFanSpeedWithNoCustomFanMode() {
        val state = ProfileCodec.state("active=a.b;before.fan_mode=1;before.fan_speed=40")
        assertEquals(ProfileState("a.b", mapOf(ProfileValue.FanMode to 1, ProfileValue.FanSpeed to 40), emptySet()), state)
        assertEquals(
            ProfileState("a.b", mapOf(ProfileValue.FanSpeed to 40), emptySet()),
            ProfileCodec.state("active=a.b;before.fan_speed=40"),
        )
    }

    @Test
    fun aStateWithNoValuesOfBeforeIsKept() {
        assertEquals(ProfileState("a.b", emptyMap(), emptySet()), ProfileCodec.state("active=a.b"))
    }

    @Test
    fun aStateRoundTrips() {
        val state = ProfileState(
            "org.dolphinemu",
            mapOf(
                ProfileValue.Performance to 1,
                ProfileValue.FanMode to 1,
                ProfileValue.FanSpeed to 45,
                ProfileValue.RefreshRate to 60,
                ProfileValue.ControllerStyle to 1,
                ProfileValue.TriggerMode to 2,
            ),
            setOf(ProfileValue.Performance, ProfileValue.RefreshRate),
        )
        assertEquals("active=org.dolphinemu;before.performance=1;before.fan_mode=1;before.fan_speed=45;" +
            "before.refresh_rate=60;before.controller_style=1;before.trigger_mode=2;applied=performance,refresh_rate",
            ProfileCodec.text(state))
        assertEquals(state, ProfileCodec.state(ProfileCodec.text(state)))
    }

    @Test
    fun aStateWithNothingAppliedRoundTripsAsEmpty() {
        val state = ProfileState("a.b", mapOf(ProfileValue.Performance to 0), emptySet())
        assertEquals("active=a.b;before.performance=0;applied=", ProfileCodec.text(state))
        val profiles = mapOf("a.b" to AppProfile(mapOf(ProfileValue.Performance to 2)))
        assertEquals(state, ProfileCodec.state(ProfileCodec.text(state), profiles))
    }

    @Test
    fun theLimitsOfBeforeCountOnlyInTheirStartOfTheConsole() {
        val state = ProfileState("a.b", mapOf(ProfileValue.CpuLimit to 3, ProfileValue.GpuLimit to 0, ProfileValue.Performance to 1), emptySet())
        val text = ProfileCodec.text(state, "boot-a")
        assertEquals(state, ProfileCodec.state(text, boot = "boot-a"))
        assertEquals(state.copy(before = state.before + (ProfileValue.CpuLimit to 0)), ProfileCodec.state(text, boot = "boot-b"))
        val older = ProfileCodec.state("active=a.b;before.performance=1;applied=", boot = "boot-a")
        assertEquals(mapOf(ProfileValue.Performance to 1, ProfileValue.CpuLimit to 0, ProfileValue.GpuLimit to 0), older?.before)
    }
}
