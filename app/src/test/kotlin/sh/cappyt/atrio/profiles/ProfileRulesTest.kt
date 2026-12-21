package sh.cappyt.atrio.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileRulesTest {
    private val perf = ProfileValue.Performance
    private val fan = ProfileValue.FanMode
    private val speed = ProfileValue.FanSpeed
    private val rate = ProfileValue.RefreshRate

    private val dolphin = AppProfile(mapOf(perf to 2, fan to 5))
    private val ppsspp = AppProfile(mapOf(perf to 1))
    private val profiles = mapOf("dolphin" to dolphin, "ppsspp" to ppsspp)

    private val standard = mapOf(perf to 0, fan to 1, rate to 60)
    private val dolphinFront = ProfileFront.App("dolphin")
    private val ppssppFront = ProfileFront.App("ppsspp")
    private val otherFront = ProfileFront.App("browser")

    private val dolphinActive = ProfileState("dolphin", standard)
    private val ppssppActive = ProfileState("ppsspp", standard)

    private fun front(front: ProfileFront, live: Boolean = false) = ProfileEvent.Front(front, live)

    private fun edited(packageName: String, front: ProfileFront, live: Boolean = false) =
        ProfileEvent.Edited(packageName, front, live)

    private fun run(
        state: ProfileState?,
        event: ProfileEvent,
        device: Map<ProfileValue, Int> = standard,
        profiles: Map<String, AppProfile> = this.profiles,
    ) = step(state, event, profiles, device)

    private fun same(state: ProfileState?) = ProfileStep(emptyMap(), state)

    // The rows of the table, in order

    @Test
    fun hubWithALiveReturnChangesNothing() {
        assertEquals(same(dolphinActive), run(dolphinActive, front(ProfileFront.Hub, live = true)))
        assertEquals(same(null), run(null, front(ProfileFront.Hub, live = true)))
    }

    @Test
    fun hubWithNoLiveReturnReleasesTheActivePackage() {
        assertEquals(ProfileStep(standard, null), run(dolphinActive, front(ProfileFront.Hub)))
    }

    @Test
    fun anAppWithNoProfileReleasesTheActivePackage() {
        assertEquals(ProfileStep(standard, null), run(dolphinActive, front(otherFront)))
    }

    @Test
    fun anAppWithNoProfileEvenWithALiveFlagReleases() {
        assertEquals(ProfileStep(standard, null), run(dolphinActive, front(otherFront, live = true)))
    }

    @Test
    fun stopReleasesTheActivePackage() {
        assertEquals(ProfileStep(standard, null), run(dolphinActive, ProfileEvent.Stop))
    }

    @Test
    fun hubAnAppWithNoProfileAndStopWriteNothingWithNoActivePackage() {
        assertEquals(same(null), run(null, front(ProfileFront.Hub)))
        assertEquals(same(null), run(null, front(otherFront)))
        assertEquals(same(null), run(null, ProfileEvent.Stop))
    }

    @Test
    fun anAppWithAProfileAndNoActivePackageAppliesOverTheDevice() {
        val step = run(null, front(dolphinFront))
        assertEquals(mapOf(perf to 2, fan to 5, rate to 60), step.target)
        assertEquals(ProfileState("dolphin", standard), step.next)
    }

    @Test
    fun anAppWithAProfileAndAnotherActivePackageAppliesOverTheValuesOfBefore() {
        val step = run(ppssppActive, front(dolphinFront), device = mapOf(perf to 1, fan to 1, rate to 60))
        assertEquals(mapOf(perf to 2, fan to 5, rate to 60), step.target)
        assertEquals(ProfileState("dolphin", standard), step.next)
    }

    @Test
    fun theActivePackageInFrontWritesNothing() {
        assertEquals(same(dolphinActive), run(dolphinActive, front(dolphinFront), device = mapOf(perf to 0, fan to 4)))
    }

    @Test
    fun editedWithAFrontThatIsNeitherTheAppNorTheLiveHubChangesNothing() {
        assertEquals(same(dolphinActive), run(dolphinActive, edited("dolphin", ProfileFront.Hub)))
        assertEquals(same(dolphinActive), run(dolphinActive, edited("dolphin", otherFront)))
        assertEquals(same(dolphinActive), run(dolphinActive, edited("dolphin", ppssppFront, live = true)))
        assertEquals(same(null), run(null, edited("dolphin", ProfileFront.Hub, live = true)))
        assertEquals(same(ppssppActive), run(ppssppActive, edited("dolphin", ProfileFront.Hub, live = true)))
    }

    @Test
    fun editedWithTheAppInFrontAndNoActivePackageAppliesOverTheDevice() {
        val step = run(null, edited("dolphin", dolphinFront))
        assertEquals(mapOf(perf to 2, fan to 5, rate to 60), step.target)
        assertEquals(ProfileState("dolphin", standard), step.next)
    }

    @Test
    fun editedWithAnActivePackageAppliesOverTheValuesOfBefore() {
        val saved = AppProfile(mapOf(fan to 4))
        val step = run(
            dolphinActive,
            edited("dolphin", dolphinFront),
            device = mapOf(perf to 2, fan to 5, rate to 60),
            profiles = mapOf("dolphin" to saved),
        )
        assertEquals(mapOf(perf to 0, fan to 4, rate to 60), step.target)
        assertEquals(dolphinActive, step.next)
    }

    @Test
    fun editedFromTheHubWithALiveReturnWhilePIsActiveAppliesAtOnce() {
        val saved = AppProfile(mapOf(perf to 1, fan to 6, speed to 40))
        val step = run(
            dolphinActive,
            edited("dolphin", ProfileFront.Hub, live = true),
            device = mapOf(perf to 2, fan to 5, rate to 60),
            profiles = mapOf("dolphin" to saved),
        )
        assertEquals(mapOf(perf to 1, fan to 6, speed to 40, rate to 60), step.target)
        assertEquals(dolphinActive, step.next)
    }

    @Test
    fun editedWithNoProfileWhilePIsActiveReleases() {
        assertEquals(ProfileStep(standard, null), run(dolphinActive, edited("dolphin", dolphinFront), profiles = emptyMap()))
    }

    @Test
    fun editedInAnyOtherCaseChangesNothing() {
        assertEquals(same(null), run(null, edited("browser", otherFront)))
        assertEquals(same(ppssppActive), run(ppssppActive, edited("browser", otherFront)))
        assertEquals(same(null), run(null, edited("dolphin", dolphinFront), profiles = emptyMap()))
    }

    // Two rows that could match

    @Test
    fun hubWithALiveReturnBeatsTheReleaseRow() {
        assertEquals(same(dolphinActive), run(dolphinActive, front(ProfileFront.Hub, live = true)))
    }

    @Test
    fun editedWithNoProfileAndTheActivePackageBeatsTheOtherCase() {
        assertEquals(ProfileStep(standard, null), run(dolphinActive, edited("dolphin", dolphinFront), profiles = emptyMap()))
        assertEquals(same(ppssppActive), run(ppssppActive, edited("dolphin", dolphinFront), profiles = emptyMap()))
    }

    @Test
    fun editedWithAProfileAndNoActivePackageAppliesAndDoesNotFallThrough() {
        assertEquals(ProfileState("dolphin", standard), run(null, edited("dolphin", dolphinFront)).next)
    }

    // Cases of the checks

    @Test
    fun aFirstApplyOfAProfileWithOnlyThePerformanceModeKeepsTheFanModeOfTheDevice() {
        val step = run(null, front(ppssppFront), device = mapOf(perf to 0, fan to 5, rate to 60))
        assertEquals(mapOf(perf to 1, fan to 5, rate to 60), step.target)
        assertEquals(ProfileState("ppsspp", mapOf(perf to 0, fan to 5, rate to 60)), step.next)
    }

    @Test
    fun theReleaseAfterASwitchBetweenTwoProfilesGivesTheValuesOfTheFirstApply() {
        val first = run(null, front(dolphinFront))
        val second = run(first.next, front(ppssppFront), device = first.target)
        assertEquals(mapOf(perf to 1, fan to 1, rate to 60), second.target)
        assertEquals(ProfileState("ppsspp", standard), second.next)
        val back = run(second.next, front(ProfileFront.Hub), device = second.target)
        assertEquals(ProfileStep(standard, null), back)
    }

    @Test
    fun aRemovalWhileTheAppIsInFrontGivesTheValuesOfBefore() {
        val step = run(dolphinActive, edited("dolphin", dolphinFront), profiles = mapOf("ppsspp" to ppsspp))
        assertEquals(ProfileStep(standard, null), step)
    }

    @Test
    fun stopWithNoActivePackageWritesNothing() {
        assertEquals(same(null), run(null, ProfileEvent.Stop))
    }

    @Test
    fun hubWithNoLiveReturnAfterALiveReturnReleases() {
        val live = run(dolphinActive, front(ProfileFront.Hub, live = true))
        assertEquals(same(dolphinActive), live)
        assertEquals(ProfileStep(standard, null), run(live.next, front(ProfileFront.Hub)))
    }

    @Test
    fun aValueMissingFromTheDeviceStaysMissingInTheTargetAndInBefore() {
        val device = mapOf(perf to 0, rate to 60)
        val step = run(null, front(dolphinFront), device = device)
        assertEquals(mapOf(perf to 2, fan to 5, rate to 60), step.target)
        assertEquals(ProfileState("dolphin", device), step.next)
        val release = run(step.next, ProfileEvent.Stop)
        assertEquals(device, release.target)
        assertNull(release.next)
    }

    @Test
    fun aTargetForAProfileValueTheDeviceDoesNotReadHoldsOnlyTheProfile() {
        val step = run(null, front(dolphinFront), device = emptyMap())
        assertEquals(mapOf(perf to 2, fan to 5), step.target)
        assertEquals(ProfileState("dolphin", emptyMap()), step.next)
    }
}
