package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.VendorSource
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEvent
import sh.cappyt.atrio.profiles.ProfileFront
import sh.cappyt.atrio.profiles.ProfileValue
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.store.FakePreferences
import sh.cappyt.atrio.store.HubStore

private class FakeVendor : VendorSource {
    val values = mutableMapOf<String, String>()

    override fun read(key: String): String? = values[key]

    override fun observe(key: String): Flow<String?> = emptyFlow()
}

/** Applies each `settings put system` of a command to the vendor settings, as the device does. */
private class FakeRoot(private val vendor: FakeVendor, private val now: () -> Long) {
    /** The first write of each command as `key=value`, with the virtual time of the call. */
    val writes = mutableListOf<Pair<String, Long>>()
    var gate: Map<String, CompletableDeferred<Unit>> = emptyMap()
    var before: (String) -> Unit = {}
    var after: (String) -> Unit = {}
    var failing = emptySet<String>()
    var throwing = emptySet<String>()

    suspend fun run(command: String, limit: Duration): RootResult {
        // Each `settings put system <key> <value>`, with the value as the shell reads it.
        val settings = Regex("settings put system (\\S+) (\"[^\"]*\"|'[^']*'|\\S+)").findAll(command)
            .map { it.groupValues[1] to it.groupValues[2].trim('\'', '"') }.toList()
        val key = settings.first().first
        // A clock limit has the value `"<limit> $(cat <boot id>)"`.
        val shown = settings.first().second.substringBefore(" $(")
        writes += "$key=$shown" to now()
        before(key)
        gate[key]?.await()
        if (key in throwing) error("root is gone")
        if (key in failing) return RootResult.Output(emptyList(), 1)
        var output = emptyList<String>()
        for (part in command.split(" && ")) {
            if (part.startsWith("setprop ")) output = listOf(part.split(" ")[2])
        }
        for ((name, value) in settings) {
            vendor.values[name] = if (" $(" in value) value.substringBefore(" $(") + " " + ClockLimits.bootId() else value
        }
        after(key)
        return RootResult.Output(output, 0)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileDriverTest {
    private class Rig(scope: CoroutineScope, now: () -> Long) {
        val vendor = FakeVendor().apply {
            values["performance_mode"] = "0"
            values["fan_mode"] = "4"
            values["fan_speed"] = "40"
            values["peak_refresh_rate"] = "120.00001"
            values["temp_abxy_layout_mode"] = "0"
            values["trigger_input_mode"] = "2"
        }
        val root = FakeRoot(vendor, now)
        val store = HubStore(FakePreferences().prefs)
        val driver = ProfileDriver(store, DeviceFunctions(root::run, vendor, { 120.00001f }, scope), scope, { "text$it" })
        val fronts = Channel<ProfileEvent.Front>(Channel.UNLIMITED)
        val said = mutableListOf<String>()

        fun attach() = driver.attach(fronts.receiveAsFlow()) { said += it }

        fun profile(packageName: String, text: String?) = store.updateNow {
            it.copy(profiles = if (text == null) it.profiles - packageName else it.profiles + (packageName to text))
        }

        fun app(packageName: String, live: Boolean = false) =
            fronts.trySend(ProfileEvent.Front(ProfileFront.App(packageName), live))

        fun hub(live: Boolean = false) = fronts.trySend(ProfileEvent.Front(ProfileFront.Hub, live))

        val writes get() = root.writes.map { it.first }

        val state get() = store.state.value.profileState?.let(ProfileCodec::state)
    }

    // advanceUntilIdle ignores the background scope, where the driver runs.
    private fun TestScope.settle() {
        advanceTimeBy(5_000)
        runCurrent()
    }

    private fun TestScope.rig() = Rig(backgroundScope) { testScheduler.currentTime }.also { it.attach() }

    private val dolphin = "org.dolphinemu"
    private val ppsspp = "org.ppsspp"
    private val deviceBefore = mapOf(
        ProfileValue.Performance to 0,
        ProfileValue.FanMode to 4,
        ProfileValue.FanSpeed to 40,
        ProfileValue.RefreshRate to 120,
        ProfileValue.ControllerStyle to 0,
        ProfileValue.TriggerMode to 2,
        ProfileValue.CpuLimit to 0,
        ProfileValue.GpuLimit to 0,
    )

    @Test
    fun anAppWithAProfileGetsItsValuesAndTheSavedState() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2;fan_mode=5")
        rig.app(dolphin)
        settle()
        assertEquals(listOf("performance_mode=2", "fan_mode=5"), rig.writes)
        assertEquals(dolphin, rig.state?.active)
        assertEquals(deviceBefore, rig.state?.before)
        assertEquals(ProfileFront.App(dolphin), rig.driver.front.value)
    }

    @Test
    fun anAppWithNoProfileGetsNoWrite() = runTest {
        val rig = rig()
        rig.app(dolphin)
        rig.hub()
        settle()
        assertEquals(emptyList(), rig.writes)
        assertNull(rig.state)
    }

    @Test
    fun aValueThatTheDeviceHoldsIsNotWritten() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=0;fan_mode=4")
        rig.app(dolphin)
        settle()
        assertEquals(emptyList(), rig.writes)
        assertEquals(dolphin, rig.state?.active)
    }

    @Test
    fun aLimitOfBeforeEndsWithARestartOfTheConsole() = runTest {
        for ((boot, expected) in listOf("other-start" to emptyList(), ClockLimits.bootId() to listOf("atrio_cpu_limit=3"))) {
            val rig = Rig(backgroundScope) { testScheduler.currentTime }
            rig.store.updateNow { it.copy(profileState = "active=$dolphin;before.cpu_limit=3;applied=performance;boot=$boot") }
            rig.attach()
            rig.hub()
            settle()
            assertEquals(expected, rig.writes, "for $boot")
        }
    }

    @Test
    fun theClockLimitsApplyInTheGameAndLeaveWithIt() = runTest {
        val rig = rig()
        rig.profile(dolphin, "cpu_limit=3;gpu_limit=4")
        rig.app(dolphin)
        settle()
        rig.hub()
        settle()
        assertEquals(listOf("atrio_cpu_limit=3", "atrio_gpu_limit=4", "atrio_cpu_limit=0", "atrio_gpu_limit=0"), rig.writes)
        assertNull(rig.state)
    }

    @Test
    fun theWritesFollowTheWriteOrder() = runTest {
        val rig = rig()
        rig.profile(
            dolphin,
            "performance=2;fan_mode=6;fan_speed=50;refresh_rate=60;controller_style=1;trigger_mode=0;cpu_limit=3;gpu_limit=4",
        )
        rig.app(dolphin)
        settle()
        assertEquals(
            listOf(
                "temp_abxy_layout_mode=1",
                "trigger_input_mode=0",
                "performance_mode=2",
                "atrio_cpu_limit=3",
                "atrio_gpu_limit=4",
                "fan_mode=6",
                "fan_speed=50",
                "min_refresh_rate=60.0",
            ),
            rig.writes,
        )
    }

    @Test
    fun theDriverWaitsAfterAPerformanceWriteAndWritesTheFanModeBack() = runTest {
        val rig = rig()
        rig.vendor.values["fan_mode"] = "5"
        // System UI changes the fan mode after a performance write.
        rig.root.after = { if (it == "performance_mode") rig.vendor.values["fan_mode"] = "4" }
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        assertEquals(listOf("performance_mode=2", "fan_mode=5"), rig.writes)
        val (performance, fan) = rig.root.writes.map { it.second }
        assertEquals(300L, fan - performance)
        assertEquals("5", rig.vendor.values["fan_mode"])
    }

    @Test
    fun theDriverReadsTheDeviceBeforeEachWrite() = runTest {
        val rig = rig()
        // The style write also moves the trigger mode to the value of the profile.
        rig.root.after = { if (it == "temp_abxy_layout_mode") rig.vendor.values["trigger_input_mode"] = "0" }
        rig.profile(dolphin, "controller_style=1;trigger_mode=0")
        rig.app(dolphin)
        settle()
        assertEquals(listOf("temp_abxy_layout_mode=1"), rig.writes)
    }

    @Test
    fun aFailedWriteSaysItsTextAndTheRestStillRuns() = runTest {
        val rig = rig()
        rig.root.failing = setOf("performance_mode")
        rig.profile(dolphin, "performance=2;fan_mode=5")
        rig.app(dolphin)
        settle()
        assertEquals(listOf("text${R.string.hub_failed_performance_mode}"), rig.said)
        assertEquals("5", rig.vendor.values["fan_mode"])
    }

    @Test
    fun anExceptionInAWriteCountsAsAFailedWriteAndTheQueueGoesOn() = runTest {
        val rig = rig()
        rig.root.throwing = setOf("fan_mode")
        rig.profile(dolphin, "fan_mode=5")
        rig.profile(ppsspp, "trigger_mode=1")
        rig.app(dolphin)
        settle()
        assertEquals(listOf("text${R.string.hub_failed_fan_mode}"), rig.said)
        rig.app(ppsspp)
        settle()
        assertEquals("1", rig.vendor.values["trigger_input_mode"])
    }

    @Test
    fun aValueThatItsFunctionDoesNotTakeIsDropped() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2;refresh_rate=90")
        rig.app(dolphin)
        settle()
        assertEquals(listOf("performance_mode=2"), rig.writes)
    }

    @Test
    fun aDeviceValueThatItsFunctionDoesNotTakeIsDroppedFromTheValuesOfBefore() = runTest {
        val rig = rig()
        rig.vendor.values["peak_refresh_rate"] = "90.0"
        rig.vendor.values["fan_speed"] = "37"
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        assertNull(rig.state?.before?.get(ProfileValue.RefreshRate))
        assertEquals(35, rig.state?.before?.get(ProfileValue.FanSpeed))
    }

    @Test
    fun theValuesOfBeforeReturnAtTheHub() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2;fan_mode=5")
        rig.app(dolphin)
        settle()
        rig.hub()
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
        assertEquals("4", rig.vendor.values["fan_mode"])
        assertNull(rig.state)
    }

    @Test
    fun aSwitchBetweenTwoProfilesKeepsTheFirstValuesOfBefore() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2;fan_mode=5")
        rig.profile(ppsspp, "performance=1")
        rig.app(dolphin)
        rig.app(ppsspp)
        settle()
        assertEquals("1", rig.vendor.values["performance_mode"])
        assertEquals("4", rig.vendor.values["fan_mode"])
        rig.hub()
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
    }

    @Test
    fun aLiveReturnKeepsTheProfileUntilTheAppIsBack() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        val written = rig.writes
        rig.hub(live = true)
        rig.app(dolphin, live = true)
        settle()
        assertEquals(written, rig.writes)
        assertEquals(dolphin, rig.state?.active)
        rig.hub(live = false)
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
    }

    @Test
    fun aStartWithASavedStateReleasesAtTheFirstFrontWithNoProfile() = runTest {
        val rig = Rig(backgroundScope) { testScheduler.currentTime }
        rig.store.updateNow {
            it.copy(profileState = "active=$dolphin;before.performance=0;before.fan_mode=4")
        }
        rig.vendor.values["performance_mode"] = "2"
        rig.vendor.values["fan_mode"] = "5"
        rig.attach()
        rig.hub()
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
        assertEquals("4", rig.vendor.values["fan_mode"])
        assertNull(rig.store.state.value.profileState)
    }

    @Test
    fun aStartWithASavedStateKeepsTheValuesWhenTheAppIsInFront() = runTest {
        val rig = Rig(backgroundScope) { testScheduler.currentTime }
        rig.profile(dolphin, "performance=2")
        rig.store.updateNow { it.copy(profileState = "active=$dolphin;before.performance=0") }
        rig.vendor.values["performance_mode"] = "2"
        rig.attach()
        rig.app(dolphin)
        settle()
        assertEquals(emptyList(), rig.writes)
        assertEquals(dolphin, rig.state?.active)
    }

    @Test
    fun editedWithNoServiceAttachedWritesNothing() = runTest {
        val rig = Rig(backgroundScope) { testScheduler.currentTime }
        rig.profile(dolphin, "performance=2")
        rig.driver.edited(dolphin)
        settle()
        assertEquals(emptyList(), rig.writes)
        assertNull(rig.state)
    }

    @Test
    fun editedWithNoFrontYetWritesNothing() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2")
        rig.driver.edited(dolphin)
        settle()
        assertEquals(emptyList(), rig.writes)
    }

    @Test
    fun aSavedProfileAppliesAtOnceWhenItsAppIsInFront() = runTest {
        val rig = rig()
        rig.app(dolphin)
        settle()
        rig.profile(dolphin, "performance=2")
        rig.driver.edited(dolphin)
        settle()
        assertEquals(listOf("performance_mode=2"), rig.writes)
        assertEquals(dolphin, rig.state?.active)
    }

    @Test
    fun aRemovedProfileGivesTheValuesOfBeforeBack() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        rig.profile(dolphin, null)
        rig.driver.edited(dolphin)
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
        assertNull(rig.state)
    }

    @Test
    fun aProfileOfAnotherAppThanTheFrontIsNotApplied() = runTest {
        val rig = rig()
        rig.app(ppsspp)
        settle()
        rig.profile(dolphin, "performance=2")
        rig.driver.edited(dolphin)
        settle()
        assertEquals(emptyList(), rig.writes)
    }

    @Test
    fun detachGivesTheValuesOfBefore() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        rig.driver.detach()
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
        assertNull(rig.state)
        assertNull(rig.driver.front.value)
    }

    @Test
    fun detachWhileAnApplyRunsWritesNothingAfterTheRelease() = runTest {
        val rig = rig()
        val gate = CompletableDeferred<Unit>()
        rig.root.gate = mapOf("performance_mode" to gate)
        rig.profile(dolphin, "performance=2;fan_mode=5")
        rig.app(dolphin)
        runCurrent()
        rig.driver.detach()
        rig.app(ppsspp)
        runCurrent()
        gate.complete(Unit)
        settle()
        assertEquals(
            listOf("performance_mode=2", "fan_mode=5", "performance_mode=0", "fan_mode=4"),
            rig.writes,
        )
        assertNull(rig.state)
    }

    @Test
    fun aDetachWithNoProfileWritesNothing() = runTest {
        val rig = rig()
        rig.driver.detach()
        settle()
        assertEquals(emptyList(), rig.writes)
    }

    @Test
    fun theStateIsOnDiskBeforeTheFirstWrite() = runTest {
        val rig = rig()
        var seen: String? = null
        rig.root.before = { if (seen == null) seen = rig.store.state.value.profileState }
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        assertEquals(dolphin, seen?.let(ProfileCodec::state)?.active)
    }

    private class EventLog {
        val events = mutableListOf<String>()
        var live = false
        val frontEvents = FrontEvents(
            isLive = { live },
            endLive = {
                events += "clear"
                live = false
            },
            emit = { events += "${it.front} live=${it.returnLive}" },
        )
    }

    @Test
    fun anAppFrontEmitsTheEventThenClearsTheLiveFlag() {
        val log = EventLog().apply { live = true }
        log.frontEvents.onFront(Front.App("a.b", "A"))
        assertEquals(listOf("${ProfileFront.App("a.b")} live=true", "clear"), log.events)
    }

    @Test
    fun theHubFrontKeepsTheLiveFlag() {
        val log = EventLog().apply { live = true }
        log.frontEvents.onFront(Front.Hub)
        assertEquals(listOf("${ProfileFront.Hub} live=true"), log.events)
        assertEquals(true, log.live)
    }

    @Test
    fun aSecondActivityOfTheSameAppAndNothingAreNoEvent() {
        val log = EventLog()
        log.frontEvents.onFront(Front.App("a.b", "A"))
        log.events.clear()
        log.frontEvents.onFront(Front.App("a.b", "A"))
        log.frontEvents.onFront(Front.Nothing)
        assertEquals(emptyList(), log.events)
    }

    @Test
    fun aLiveFlagThatTurnsFalseWhileTheHubIsInFrontEmitsAnEvent() {
        val log = EventLog().apply { live = true }
        log.frontEvents.onFront(Front.Hub)
        log.events.clear()
        log.frontEvents.onLive(false)
        assertEquals(listOf("${ProfileFront.Hub} live=false"), log.events)
    }

    @Test
    fun aLiveFlagThatTurnsFalseWhileAnAppIsInFrontEmitsNothing() {
        val log = EventLog()
        log.frontEvents.onFront(Front.App("a.b", "A"))
        log.events.clear()
        log.frontEvents.onLive(false)
        assertEquals(emptyList(), log.events)
    }

    @Test
    fun aLiveFlagThatTurnsFalseBeforeAnyFrontEmitsNothing() {
        val log = EventLog()
        log.frontEvents.onLive(false)
        assertEquals(emptyList(), log.events)
    }

    @Test
    fun theFirstFrontOfTheReadAtAttachIsAnEvent() {
        val log = EventLog()
        log.frontEvents.onInitial(Front.Hub)
        assertEquals(listOf("${ProfileFront.Hub} live=false"), log.events)
    }

    @Test
    fun theFirstFrontOfTheReadAtAttachLosesToAWindowEventThatCameFirst() {
        val log = EventLog()
        log.frontEvents.onFront(Front.App("a.b", "A"))
        log.events.clear()
        log.frontEvents.onInitial(Front.Hub)
        assertEquals(emptyList(), log.events)
    }

    @Test
    fun aFirstFrontOfNothingWaitsForTheNextEvent() {
        val log = EventLog()
        log.frontEvents.onInitial(Front.Nothing)
        assertEquals(emptyList(), log.events)
        log.frontEvents.onFront(Front.Hub)
        assertEquals(listOf("${ProfileFront.Hub} live=false"), log.events)
    }

    @Test
    fun aRestartWithAnActiveStateAndTheHubInFrontReleasesAtOnce() = runTest {
        val rig = Rig(backgroundScope) { testScheduler.currentTime }
        rig.profile(dolphin, "performance=2")
        rig.store.updateNow { it.copy(profileState = "active=$dolphin;before.performance=0;applied=performance") }
        rig.vendor.values["performance_mode"] = "2"
        rig.attach()
        FrontEvents({ false }, {}, { rig.fronts.trySend(it) }).onInitial(Front.Hub)
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
        assertNull(rig.state)
    }

    // The queue builds the Edited event with its own last front, so a save that queues behind a change of the front
    // sees that change.
    @Test
    fun aSaveQueuedBehindAFrontChangeUsesThatFront() = runTest {
        val rig = rig()
        val gate = CompletableDeferred<Unit>()
        rig.root.gate = mapOf("performance_mode" to gate)
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        runCurrent()
        rig.hub()
        runCurrent()
        rig.profile(dolphin, "performance=1")
        rig.driver.edited(dolphin)
        gate.complete(Unit)
        settle()
        assertEquals(listOf("performance_mode=2", "performance_mode=0"), rig.writes)
        assertNull(rig.state)
    }
}
