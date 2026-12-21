package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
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
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.VendorSource
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.overlay.LiveReturnGuard
import sh.cappyt.atrio.overlay.PendingReturn
import sh.cappyt.atrio.overlay.ReturnStep
import sh.cappyt.atrio.overlay.ReturnTarget
import sh.cappyt.atrio.profiles.AppProfile
import sh.cappyt.atrio.profiles.EditorBody
import sh.cappyt.atrio.profiles.EditorRowId
import sh.cappyt.atrio.profiles.tapChange
import sh.cappyt.atrio.profiles.tapConfirm
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEditorModel
import sh.cappyt.atrio.profiles.ProfileEvent
import sh.cappyt.atrio.profiles.ProfileFront
import sh.cappyt.atrio.profiles.ProfileState
import sh.cappyt.atrio.profiles.ProfileValue
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.store.FakePreferences
import sh.cappyt.atrio.store.HubStore

/** Adversarial tests of the review of task 5.2. Each test states the behaviour that the spec or the design asks for. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReviewProfileAdversarialTest {
    private class Vendor : VendorSource {
        val values = mutableMapOf<String, String>()

        override fun read(key: String): String? = values[key]

        override fun observe(key: String): Flow<String?> = emptyFlow()
    }

    private class Root(private val vendor: Vendor, private val now: () -> Long) {
        val writes = mutableListOf<Pair<String, Long>>()
        var after: (String) -> Unit = {}

        suspend fun run(command: String, limit: Duration): RootResult {
            val parts = command.split(" && ")
            val words = parts.first().split(" ")
            writes += (words[3] + "=" + words[4]) to now()
            var output = emptyList<String>()
            for (part in parts) {
                val each = part.split(" ")
                if (part.startsWith("settings put system ")) vendor.values[each[3]] = each[4].trim('\'')
                if (part.startsWith("setprop ")) output = listOf(each[2])
            }
            after(words[3])
            return RootResult.Output(output, 0)
        }
    }

    private class Rig(scope: CoroutineScope, now: () -> Long, start: Map<String, String>) {
        val vendor = Vendor().apply { values.putAll(start) }
        val root = Root(vendor, now)
        val store = HubStore(FakePreferences().prefs)
        val driver = ProfileDriver(store, DeviceFunctions(root::run, vendor, { 120.00001f }, scope), scope, { "text$it" })
        val fronts = Channel<ProfileEvent.Front>(Channel.UNLIMITED)

        fun attach() = driver.attach(fronts.receiveAsFlow()) {}

        fun profile(packageName: String, text: String?) = store.updateNow {
            it.copy(profiles = if (text == null) it.profiles - packageName else it.profiles + (packageName to text))
        }

        fun app(packageName: String, live: Boolean = false) =
            fronts.trySend(ProfileEvent.Front(ProfileFront.App(packageName), live))

        fun hub(live: Boolean = false) = fronts.trySend(ProfileEvent.Front(ProfileFront.Hub, live))

        val writes get() = root.writes.map { it.first }
    }

    private val fullDevice = mapOf(
        "performance_mode" to "0",
        "fan_mode" to "4",
        "fan_speed" to "40",
        "peak_refresh_rate" to "120.00001",
        "min_refresh_rate" to "120.00001",
        "temp_abxy_layout_mode" to "1",
        "trigger_input_mode" to "2",
    )

    private fun TestScope.settle() {
        advanceTimeBy(5_000)
        runCurrent()
    }

    private fun TestScope.rig(start: Map<String, String> = fullDevice) =
        Rig(backgroundScope, { testScheduler.currentTime }, start).also { it.attach() }

    private val dolphin = "org.dolphinemu"

    // Spec "A change during a profile is temporary": the change lasts until the app leaves the front.
    // Design table row "Edited(P), P has a profile, an active package" writes the values of before under P.
    @Test
    fun aSaveWhileTheAppIsInFrontKeepsATemporaryFanChangeThatTheProfileDoesNotHold() = runTest {
        val rig = rig()
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        // The owner sets the Quiet fan mode in the Overlay: a temporary change.
        rig.vendor.values["fan_mode"] = "1"
        // Then edits the profile in the Overlay editor and saves: the profile still holds no fan mode.
        rig.profile(dolphin, "performance=2;trigger_mode=1")
        rig.driver.edited(dolphin)
        settle()
        assertEquals("1", rig.vendor.values["trigger_input_mode"])
        assertEquals("1", rig.vendor.values["fan_mode"], "the save wrote the fan mode of before over the temporary change")
    }

    // P2: a key that the driver cannot read is not in before, so the profile never writes it.
    @Test
    fun anAbsentPeakRefreshRateIsNeverWrittenByTheProfile() = runTest {
        val rig = rig(fullDevice - "peak_refresh_rate" - "min_refresh_rate")
        rig.profile(dolphin, "refresh_rate=60")
        rig.app(dolphin)
        settle()
        assertEquals(null, rig.vendor.values["peak_refresh_rate"], "60 Hz written over an absent key")
        rig.hub()
        settle()
        assertEquals(null, rig.vendor.values["peak_refresh_rate"])
    }

    @Test
    fun anAbsentPerformanceKeyIsNotLeftAtTheValueOfTheProfileAfterTheRelease() = runTest {
        val rig = rig(fullDevice - "performance_mode")
        rig.profile(dolphin, "performance=2")
        rig.app(dolphin)
        settle()
        rig.hub()
        settle()
        assertEquals(null, rig.vendor.values["performance_mode"].takeIf { it == "2" }, "High Performance stays after the release")
    }

    // The tile has a third style, 2 Disconnect. The driver drops it from the values of before.
    @Test
    fun theDisconnectStyleComesBackAtTheRelease() = runTest {
        val rig = rig(fullDevice + ("temp_abxy_layout_mode" to "2"))
        rig.profile(dolphin, "controller_style=0")
        rig.app(dolphin)
        settle()
        rig.hub()
        settle()
        assertEquals("2", rig.vendor.values["temp_abxy_layout_mode"], "the Xbox style of the profile stays after the release")
    }

    // A fan speed of 37 from the vendor slider: the release gives 35, the design snaps it on purpose.
    @Test
    fun aVendorFanSpeedOf37ComesBackAs35() = runTest {
        val rig = rig(fullDevice + ("fan_mode" to "6") + ("fan_speed" to "37"))
        rig.profile(dolphin, "fan_mode=6;fan_speed=80")
        rig.app(dolphin)
        settle()
        rig.hub()
        settle()
        assertEquals("35", rig.vendor.values["fan_speed"])
    }

    // A fan speed that the device already holds within the snap is not written: no write of 35 over 37.
    @Test
    fun aProfileThatLeavesTheSpeedAloneDoesNotRewriteASpeedOf37() = runTest {
        val rig = rig(fullDevice + ("fan_mode" to "6") + ("fan_speed" to "37"))
        rig.profile(dolphin, "performance=2")
        rig.root.after = { if (it == "performance_mode") rig.vendor.values["fan_mode"] = "4" }
        rig.app(dolphin)
        settle()
        rig.hub()
        settle()
        assertEquals("37", rig.vendor.values["fan_speed"])
        assertEquals("6", rig.vendor.values["fan_mode"])
    }

    // The fan rule of System UI on the release path and on the Edited path: the fan mode of before comes back.
    @Test
    fun theFanModeIsWrittenBackAfterSystemUiOnTheEditedAndTheStopPaths() = runTest {
        val rig = rig(fullDevice + ("fan_mode" to "1"))
        rig.root.after = {
            if (it == "performance_mode") rig.vendor.values["fan_mode"] = if (rig.vendor.values["performance_mode"] == "0") "1" else "4"
        }
        rig.profile(dolphin, "performance=2;fan_mode=5")
        rig.app(dolphin)
        settle()
        rig.profile(dolphin, "performance=1")
        rig.driver.edited(dolphin)
        settle()
        assertEquals("1", rig.vendor.values["performance_mode"])
        assertEquals("1", rig.vendor.values["fan_mode"])
        rig.driver.detach()
        settle()
        assertEquals("0", rig.vendor.values["performance_mode"])
        assertEquals("1", rig.vendor.values["fan_mode"])
        val times = rig.root.writes.zipWithNext().filter { (a, b) -> a.first.startsWith("performance_mode") && b.first.startsWith("fan_mode") }
        times.forEach { (a, b) -> assertEquals(300L, b.second - a.second) }
    }

    // P3: a live return whose MoveTask brings no app (the task is gone) ends after 3 s, and the profile releases.
    @Test
    fun aBackWhoseMoveTaskBringsNoAppStillEndsTheLiveReturn() = runTest {
        val pending = PendingReturn()
        val emitted = mutableListOf<ProfileEvent.Front>()
        val events = FrontEvents(isLive = { pending.live.value }, endLive = pending::endLive, emit = { emitted += it })
        val target = ReturnTarget(pending::endLive)
        events.onFront(Front.App(dolphin, "Dolphin"))
        pending.set("$dolphin/.Main", 41)
        events.onFront(Front.Hub)
        pending.take()
        target.set(7, "$dolphin/.Main", 41)
        val step = target.after(Action.Back, listOf(0))
        assertEquals(ReturnStep.MoveTask(41), step)
        // moveTaskToFront of a task that is gone does nothing: no window of the app comes.
        LiveReturnGuard(backgroundScope, pending.live, pending::endLive).start()
        advanceTimeBy(3_100)
        runCurrent()
        events.onLive(pending.live.value)
        assertEquals(ProfileEvent.Front(ProfileFront.Hub, false), emitted.last(), "the profile stays while the Hub is in front")
    }

    // Codec: a state with an empty before round-trips, and a non-canonical speed is dropped.
    @Test
    fun aStateWithAnEmptyBeforeRoundTrips() {
        val state = ProfileState("a.b", emptyMap(), emptySet())
        assertEquals(state, ProfileCodec.state(ProfileCodec.text(state)))
        assertNull(ProfileCodec.state("active=a.b;before.fan_speed=37")?.before?.get(ProfileValue.FanSpeed))
        assertNull(ProfileCodec.state("before.performance=1"))
        assertNull(ProfileCodec.profile("performance=2;fan_speed=40"))
        assertEquals(mapOf(ProfileValue.Performance to 1), ProfileCodec.profile("performance=2;;=;performance=1;x")?.values)
    }

    private val editorChoices = mapOf(
        ProfileValue.Performance to listOf(0, 1, 2),
        ProfileValue.FanMode to listOf(0, 1, 4, 5, 6),
        ProfileValue.RefreshRate to listOf(60, 120),
        ProfileValue.ControllerStyle to listOf(0, 1),
        ProfileValue.TriggerMode to listOf(0, 1, 2),
    )

    // A tap on the fan mode row while the speed row has the focus hides the speed row: the focus stays on a shown row.
    @Test
    fun aTapThatHidesTheSpeedRowKeepsTheFocusOnAShownRow() {
        val start = ProfileEditorModel.start(
            editorChoices,
            emptyMap(),
            AppProfile(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 40)),
        ).copy(focus = EditorRowId.FanSpeed)
        val fanRow = start.visible.indexOfFirst { it.id == EditorRowId.FanMode }
        val after = start.tapChange(fanRow, -1).last().state
        assertEquals(EditorRowId.FanMode, after.focus)
        assertEquals(false, after.visible.any { it.id == EditorRowId.FanSpeed })
        assertEquals(mapOf(ProfileValue.FanMode to 5), after.profile.values)
        assertEquals(after.visible.indexOfFirst { it.id == EditorRowId.FanMode }, after.visible.indexOfFirst { it.id == after.focus })
    }

    // A tap on the slider past its end: the speed stops at 100, and the save holds 100.
    @Test
    fun aSliderTapPastTheEndStopsAt100() {
        val start = ProfileEditorModel.start(
            editorChoices,
            emptyMap(),
            AppProfile(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 95)),
        )
        val speedRow = start.visible.indexOfFirst { it.id == EditorRowId.FanSpeed }
        val results = start.tapChange(speedRow, 3)
        assertEquals(100, results.last().state.speed)
        assertEquals(100, results.last().state.profile.values[ProfileValue.FanSpeed])
    }

    // Every row on "Do not change" while the slider moved: save stays disabled and a confirm saves nothing.
    @Test
    fun aDisabledSaveRefusesATapAndAKey() {
        val start = ProfileEditorModel.start(editorChoices, mapOf(ProfileValue.FanMode to 2), null)
        val keep = start.copy(
            rows = start.rows.map { row ->
                val body = row.body
                if (body is EditorBody.Segment) row.copy(body = body.copy(index = body.choices.size)) else row
            },
        )
        val saveRow = keep.visible.indexOfFirst { it.id == EditorRowId.Save }
        assertNull(keep.tapConfirm(saveRow)?.effect)
        assertNull(ProfileEditorModel.handle(keep.copy(focus = EditorRowId.Save), Action.Confirm).effect)
    }
}
