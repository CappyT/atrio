package sh.cappyt.atrio.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class ProfileEditorModelTest {
    private val choices = mapOf(
        ProfileValue.Performance to listOf(0, 1, 2),
        ProfileValue.FanMode to listOf(0, 1, 4, 5, 6),
        ProfileValue.RefreshRate to listOf(60, 120),
        ProfileValue.ControllerStyle to listOf(0, 1),
        ProfileValue.TriggerMode to listOf(0, 1, 2),
    )
    private val device = mapOf(
        ProfileValue.Performance to 1,
        ProfileValue.FanMode to 4,
        ProfileValue.FanSpeed to 40,
        ProfileValue.RefreshRate to 120,
        ProfileValue.ControllerStyle to 0,
        ProfileValue.TriggerMode to 2,
    )

    private fun fresh(existing: AppProfile? = null, start: Map<ProfileValue, Int> = device) =
        ProfileEditorModel.start(choices, start, existing)

    private fun ProfileEditorState.row(id: EditorRowId) = rows.first { it.id == id }

    private fun ProfileEditorState.segment(id: EditorRowId) = row(id).body as EditorBody.Segment

    private fun ProfileEditorState.press(vararg actions: Action) = actions.fold(this) { s, a -> ProfileEditorModel.handle(s, a).state }

    private fun ProfileEditorState.custom(): ProfileEditorState {
        var s = copy(focus = EditorRowId.FanMode)
        repeat(6) { s = s.press(Action.MoveLeft) }
        while (s.segment(EditorRowId.FanMode).chosen != ProfileValue.CustomFanMode) s = s.press(Action.MoveRight)
        return s
    }

    private fun ProfileEditorState.keepAll() = rows.fold(this) { s, r ->
        val body = r.body
        if (body is EditorBody.Segment) {
            var next = s.copy(focus = r.id)
            repeat(body.choices.size) { next = next.press(Action.MoveRight) }
            next
        } else {
            s
        }
    }

    // Start values

    @Test
    fun withoutAProfileTheRowsStartAtTheDeviceValues() {
        val state = fresh()
        assertEquals(1, state.segment(EditorRowId.Performance).chosen)
        assertEquals(4, state.segment(EditorRowId.FanMode).chosen)
        assertEquals(120, state.segment(EditorRowId.RefreshRate).chosen)
        assertEquals(0, state.segment(EditorRowId.ControllerStyle).chosen)
        assertEquals(2, state.segment(EditorRowId.TriggerMode).chosen)
        assertFalse(state.hasProfile)
        assertFalse(state.row(EditorRowId.Remove).shown)
    }

    @Test
    fun withAProfileTheRowsStartAtItsValuesAndTheOthersAreKept() {
        val state = fresh(AppProfile(mapOf(ProfileValue.Performance to 2, ProfileValue.TriggerMode to 0)))
        assertEquals(2, state.segment(EditorRowId.Performance).chosen)
        assertEquals(0, state.segment(EditorRowId.TriggerMode).chosen)
        assertNull(state.segment(EditorRowId.FanMode).chosen)
        assertEquals(choices.getValue(ProfileValue.FanMode).size, state.segment(EditorRowId.FanMode).index)
        assertTrue(state.hasProfile)
        assertTrue(state.row(EditorRowId.Remove).shown)
    }

    @Test
    fun aStartValueThatTheChoicesDoNotHoldIsKept() {
        val state = fresh(start = device + (ProfileValue.RefreshRate to 90))
        assertNull(state.segment(EditorRowId.RefreshRate).chosen)
        val missing = fresh(start = device - ProfileValue.Performance)
        assertNull(missing.segment(EditorRowId.Performance).chosen)
    }

    @Test
    fun theFanSpeedIsSnappedToAStepOfFive() {
        assertEquals(45, (fresh(start = device + (ProfileValue.FanMode to 6) + (ProfileValue.FanSpeed to 43)).row(EditorRowId.FanSpeed).body as EditorBody.Slider).value)
        assertEquals(100, (fresh(start = device + (ProfileValue.FanMode to 6) + (ProfileValue.FanSpeed to 140)).row(EditorRowId.FanSpeed).body as EditorBody.Slider).value)
    }

    // Fan speed row

    @Test
    fun theFanSpeedRowShowsOnlyWithTheCustomFanMode() {
        var state = fresh()
        assertFalse(state.row(EditorRowId.FanSpeed).shown)
        state = state.custom()
        assertEquals(6, state.segment(EditorRowId.FanMode).chosen)
        assertTrue(state.row(EditorRowId.FanSpeed).shown)
        state = state.press(Action.MoveRight)
        assertFalse(state.row(EditorRowId.FanSpeed).shown)
    }

    @Test
    fun theFanSpeedRowAlwaysHoldsASpeedAndHasNoKeep() {
        val state = fresh(start = device - ProfileValue.FanSpeed).custom()
        val slider = state.row(EditorRowId.FanSpeed).body as EditorBody.Slider
        assertEquals(ProfileEditorModel.DefaultSpeed, slider.value)
        assertEquals(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 50), state.keepAllButFanMode().profile.values)
    }

    private fun ProfileEditorState.keepAllButFanMode() = keepAll().custom()

    @Test
    fun theDeviceSpeedCountsOnlyInTheCustomMode() {
        val other = fresh(start = device + (ProfileValue.FanSpeed to 0)).custom()
        assertEquals(ProfileEditorModel.DefaultSpeed, other.speed)
        val custom = fresh(start = device + (ProfileValue.FanMode to 6) + (ProfileValue.FanSpeed to 40)).custom()
        assertEquals(40, custom.speed)
    }

    @Test
    fun theSliderStepsByFiveAndStopsAtTheEnds() {
        var state = fresh(start = device + (ProfileValue.FanMode to 6)).custom().press(Action.MoveDown)
        assertEquals(EditorRowId.FanSpeed, state.focus)
        state = state.press(Action.MoveRight)
        assertEquals(45, (state.row(EditorRowId.FanSpeed).body as EditorBody.Slider).value)
        repeat(20) { state = state.press(Action.MoveRight) }
        assertEquals(100, state.speed)
        assertEquals(EditorHandled(state, Outcome.Silent), ProfileEditorModel.handle(state, Action.MoveRight))
        repeat(25) { state = state.press(Action.MoveLeft) }
        assertEquals(0, state.speed)
        assertEquals(Outcome.Moved, ProfileEditorModel.handle(state, Action.MoveRight).outcome)
    }

    @Test
    fun theFocusLeavesTheFanSpeedRowWhenItHides() {
        val state = fresh(AppProfile(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 30))).copy(focus = EditorRowId.FanSpeed)
        val hidden = state.copy(focus = EditorRowId.FanMode).press(Action.MoveRight)
        assertFalse(hidden.row(EditorRowId.FanSpeed).shown)
        assertEquals(EditorRowId.FanMode, hidden.focus)
    }

    @Test
    fun theCustomProfileStartsAtItsSpeed() {
        val state = fresh(AppProfile(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 30)))
        assertTrue(state.row(EditorRowId.FanSpeed).shown)
        assertEquals(30, state.speed)
    }

    // Save

    @Test
    fun saveIsDisabledWithEveryRowOnKeep() {
        val state = fresh().keepAll()
        assertTrue(state.profile.values.isEmpty())
        assertFalse(state.row(EditorRowId.Save).enabled)
        val handled = ProfileEditorModel.handle(state.copy(focus = EditorRowId.Save), Action.Confirm)
        assertEquals(Outcome.Silent, handled.outcome)
        assertNull(handled.effect)
    }

    @Test
    fun saveIsEnabledAgainAfterOneChoice() {
        val state = fresh().keepAll().copy(focus = EditorRowId.Performance).press(Action.MoveLeft)
        assertTrue(state.row(EditorRowId.Save).enabled)
        assertEquals(AppProfile(mapOf(ProfileValue.Performance to 2)), state.profile)
    }

    @Test
    fun confirmOnSaveGivesTheProfile() {
        val state = fresh().copy(focus = EditorRowId.Save)
        val handled = ProfileEditorModel.handle(state, Action.Confirm)
        assertEquals(Outcome.Confirmed, handled.outcome)
        assertEquals(EditorEffect.Save(AppProfile(device - ProfileValue.FanSpeed)), handled.effect)
        assertTrue(AppProfile(device - ProfileValue.FanSpeed).isValid)
    }

    @Test
    fun confirmOnRemoveGivesTheEffect() {
        val state = fresh(AppProfile(mapOf(ProfileValue.Performance to 2))).copy(focus = EditorRowId.Remove)
        assertEquals(EditorHandled(state, Outcome.Confirmed, EditorEffect.Remove), ProfileEditorModel.handle(state, Action.Confirm))
    }

    // Focus

    @Test
    fun downAndUpMoveThroughTheRowsThatShow() {
        var state = fresh()
        val seen = mutableListOf(state.focus)
        repeat(8) {
            val handled = ProfileEditorModel.handle(state, Action.MoveDown)
            state = handled.state
            if (handled.outcome == Outcome.Moved) seen += state.focus
        }
        assertEquals(
            listOf(
                EditorRowId.Performance, EditorRowId.CpuLimit, EditorRowId.GpuLimit, EditorRowId.FanMode, EditorRowId.RefreshRate,
                EditorRowId.ControllerStyle, EditorRowId.TriggerMode, EditorRowId.Save,
            ),
            seen,
        )
        assertEquals(EditorHandled(state, Outcome.Silent), ProfileEditorModel.handle(state, Action.MoveDown))
        assertEquals(EditorRowId.TriggerMode, ProfileEditorModel.handle(state, Action.MoveUp).state.focus)
    }

    @Test
    fun upFromTheFirstRowDoesNothing() {
        assertEquals(EditorHandled(fresh(), Outcome.Silent), ProfileEditorModel.handle(fresh(), Action.MoveUp))
    }

    @Test
    fun theRemoveRowFollowsSaveForAnExistingProfile() {
        val state = fresh(AppProfile(mapOf(ProfileValue.Performance to 2))).copy(focus = EditorRowId.Save)
        assertEquals(EditorRowId.Remove, ProfileEditorModel.handle(state, Action.MoveDown).state.focus)
    }

    @Test
    fun aSegmentStopsAtItsEndsAndKeepIsTheLastChoice() {
        var state = fresh()
        repeat(3) { state = state.press(Action.MoveRight) }
        assertEquals(3, state.segment(EditorRowId.Performance).index)
        assertNull(state.segment(EditorRowId.Performance).chosen)
        assertEquals(Outcome.Silent, ProfileEditorModel.handle(state, Action.MoveRight).outcome)
        state = fresh().copy(focus = EditorRowId.Performance).press(Action.MoveLeft, Action.MoveLeft)
        assertEquals(0, state.segment(EditorRowId.Performance).index)
        assertEquals(Outcome.Silent, ProfileEditorModel.handle(state, Action.MoveLeft).outcome)
    }

    @Test
    fun backIsNotHandledAndLeavesTheStateAlone() {
        val state = fresh().press(Action.MoveRight)
        assertEquals(EditorHandled(state, Outcome.NotHandled), ProfileEditorModel.handle(state, Action.Back))
    }

    @Test
    fun leftAndRightOnAButtonDoNothing() {
        val state = fresh().copy(focus = EditorRowId.Save)
        assertEquals(EditorHandled(state, Outcome.Silent), ProfileEditorModel.handle(state, Action.MoveRight))
    }
}
