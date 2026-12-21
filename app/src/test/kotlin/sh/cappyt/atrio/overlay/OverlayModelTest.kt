package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class OverlayModelTest {
    private val seen = mutableListOf<Action>()
    private val device: (Action) -> Outcome = { seen += it; Outcome.Moved }

    private val session = OverlayState()
    private val onDevice = OverlayState(panel = OverlayPanel.Device, row = SessionRow.CloseApp, focusKey = 3)

    private fun act(action: Action, state: OverlayState) = handleOverlay(action, state, device)

    private fun silent(state: OverlayState) = OverlayHandled(state, Outcome.Silent)

    // Focus at the open

    @Test
    fun theFocusStartsOnTheResumeRowOfTheSessionPanel() {
        assertEquals(OverlayPanel.Session, session.panel)
        assertEquals(SessionRow.Resume, session.row)
        assertEquals(0, session.focusKey)
    }

    // Session panel in focus

    @Test
    fun downAndUpMoveBetweenTheRows() {
        var state = session
        val rows = mutableListOf<SessionRow>()
        repeat(3) {
            val handled = act(Action.MoveDown, state)
            assertEquals(Outcome.Moved, handled.outcome)
            assertNull(handled.effect)
            state = handled.state
            rows += state.row
        }
        assertEquals(listOf(SessionRow.Screenshot, SessionRow.Record, SessionRow.CloseApp), rows)
        repeat(3) { state = act(Action.MoveUp, state).state }
        assertEquals(SessionRow.Resume, state.row)
    }

    @Test
    fun theRowsStopAtTheEnds() {
        assertEquals(silent(session), act(Action.MoveUp, session))
        val last = session.copy(row = SessionRow.CloseApp)
        assertEquals(silent(last), act(Action.MoveDown, last))
    }

    @Test
    fun leftAndRightDoNothingOnTheSessionPanel() {
        assertEquals(silent(session), act(Action.MoveLeft, session))
        assertEquals(silent(session), act(Action.MoveRight, session))
        assertEquals(emptyList(), seen)
    }

    @Test
    fun confirmRunsTheRowInFocus() {
        for (row in SessionRow.entries) {
            val handled = act(Action.Confirm, session.copy(row = row))
            assertEquals(OverlayEffect.Run(row), handled.effect)
            assertEquals(row, handled.state.row)
            assertEquals(if (row == SessionRow.Resume) Outcome.Closed else Outcome.Confirmed, handled.outcome)
        }
        assertEquals(emptyList(), seen)
    }

    @Test
    fun homeAndSettingsDoNothingOnTheSessionPanel() {
        for (action in listOf(Action.Home, Action.Settings)) {
            assertEquals(silent(session), act(action, session), action.name)
        }
        assertEquals(emptyList(), seen)
    }

    @Test
    fun libraryMovesTheFocusToTheDevicePanelWithANewKey() {
        val handled = act(Action.Library, session.copy(row = SessionRow.Record))
        assertEquals(OverlayState(OverlayPanel.Device, SessionRow.Record, 1), handled.state)
        assertEquals(Outcome.Moved, handled.outcome)
        assertNull(handled.effect)
    }

    @Test
    fun eachLibraryGivesAKeyThatTheLastOneDidNotHave() {
        val first = act(Action.Library, session).state
        val back = act(Action.Home, first).state
        val second = act(Action.Library, back).state
        assertEquals(listOf(1, 2), listOf(first.focusKey, second.focusKey))
    }

    @Test
    fun backAndSecondaryCloseTheOverlay() {
        for (action in listOf(Action.Back, Action.Secondary)) {
            assertEquals(OverlayHandled(session, Outcome.Closed, OverlayEffect.Close), act(action, session), action.name)
        }
    }

    // Device Panel in focus

    @Test
    fun theDevicePanelGetsTheMovesAndTheConfirm() {
        for (action in listOf(Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight, Action.Confirm)) {
            assertEquals(OverlayHandled(onDevice, Outcome.Moved), act(action, onDevice), action.name)
        }
        assertEquals(
            listOf(Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight, Action.Confirm),
            seen,
        )
    }

    @Test
    fun theOutcomeOfTheDevicePanelPassesThrough() {
        for (outcome in Outcome.entries) {
            val handled = handleOverlay(Action.Confirm, onDevice) { outcome }
            assertEquals(OverlayHandled(onDevice, outcome), handled, outcome.name)
        }
    }

    @Test
    fun homeMovesTheFocusToTheResumeRowOfTheSessionPanel() {
        val handled = act(Action.Home, onDevice)
        assertEquals(OverlayState(OverlayPanel.Session, SessionRow.Resume, 3), handled.state)
        assertEquals(Outcome.Moved, handled.outcome)
        assertNull(handled.effect)
        assertEquals(emptyList(), seen)
    }

    @Test
    fun libraryAndSettingsDoNothingOnTheDevicePanel() {
        assertEquals(silent(onDevice), act(Action.Library, onDevice))
        assertEquals(silent(onDevice), act(Action.Settings, onDevice))
        assertEquals(emptyList(), seen)
    }

    @Test
    fun backAndSecondaryCloseTheOverlayFromTheDevicePanel() {
        for (action in listOf(Action.Back, Action.Secondary)) {
            assertEquals(OverlayHandled(onDevice, Outcome.Closed, OverlayEffect.Close), act(action, onDevice), action.name)
        }
        assertEquals(emptyList(), seen)
    }

    @Test
    fun optionsClosesTheOverlayAndOpensTheDevicePageFromTheSessionPanel() {
        for (row in SessionRow.entries) {
            val state = session.copy(row = row)
            assertEquals(
                OverlayHandled(state, Outcome.Opened, OverlayEffect.CloseAndOpenDevicePage),
                act(Action.Options, state),
                row.name,
            )
        }
        assertEquals(emptyList(), seen)
    }

    @Test
    fun optionsClosesTheOverlayAndOpensTheDevicePage() {
        assertEquals(
            OverlayHandled(onDevice, Outcome.Opened, OverlayEffect.CloseAndOpenDevicePage),
            act(Action.Options, onDevice),
        )
        assertEquals(emptyList(), seen)
    }

    @Test
    fun everyActionHasAnAnswerOnBothPanels() {
        for (state in listOf(session, onDevice)) for (action in Action.entries) {
            assertEquals(false, act(action, state).outcome == Outcome.NotHandled, "${state.panel} ${action.name}")
        }
    }

    // Record row

    @Test
    fun theRecordTimeShowsTwoMinutes() {
        assertEquals("02:00", recordClock(120_000))
    }

    @Test
    fun theRecordTimeShowsOneHourAndFiveSeconds() {
        assertEquals("1:00:05", recordClock(3_605_000))
    }

    @Test
    fun theRecordRowShowsZeroAtTheStartAndDropsMilliseconds() {
        assertEquals("00:00", recordClock(0))
        assertEquals("00:59", recordClock(59_999))
        assertEquals("59:59", recordClock(3_599_999))
        assertEquals("1:00:00", recordClock(3_600_000))
    }
}
