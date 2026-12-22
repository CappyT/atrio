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
    private val onDevice = OverlayState(panel = OverlayPanel.Device, row = PanelRow.CloseApp, focusKey = 3)

    private fun act(action: Action, state: OverlayState) = handleOverlay(action, state, device)

    private fun silent(state: OverlayState) = OverlayHandled(state, Outcome.Silent)

    // Focus at the open

    @Test
    fun theFocusStartsOnTheResumeRowOfTheSessionPanel() {
        assertEquals(OverlayPanel.Session, session.panel)
        assertEquals(PanelRow.Resume, session.row)
        assertEquals(0, session.focusKey)
    }

    // Session panel in focus

    @Test
    fun downAndUpMoveBetweenTheRows() {
        var state = session
        val rows = mutableListOf<PanelRow>()
        repeat(5) {
            val handled = act(Action.MoveDown, state)
            assertEquals(Outcome.Moved, handled.outcome)
            assertNull(handled.effect)
            state = handled.state
            rows += state.row
        }
        assertEquals(listOf(PanelRow.Screenshot, PanelRow.Record, PanelRow.EditProfile, PanelRow.TouchScheme, PanelRow.CloseApp), rows)
        repeat(5) { state = act(Action.MoveUp, state).state }
        assertEquals(PanelRow.Resume, state.row)
    }

    @Test
    fun theRowsStopAtTheEnds() {
        assertEquals(silent(session), act(Action.MoveUp, session))
        val last = session.copy(row = PanelRow.CloseApp)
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
        for (panelRow in PanelRow.entries) {
            val row = panelRow.session ?: continue
            val handled = act(Action.Confirm, session.copy(row = panelRow))
            assertEquals(OverlayEffect.Run(row), handled.effect)
            assertEquals(panelRow, handled.state.row)
            assertEquals(if (row == SessionRow.Resume) Outcome.Closed else Outcome.Confirmed, handled.outcome)
        }
        assertEquals(emptyList(), seen)
    }

    @Test
    fun theEditProfileRowIsBetweenRecordAndCloseApp() {
        assertEquals(
            listOf(PanelRow.Resume, PanelRow.Screenshot, PanelRow.Record, PanelRow.EditProfile, PanelRow.TouchScheme, PanelRow.CloseApp),
            PanelRow.entries,
        )
        assertNull(PanelRow.EditProfile.session)
        assertNull(PanelRow.TouchScheme.session)
        assertEquals(SessionRow.entries, PanelRow.entries.mapNotNull { it.session })
    }

    @Test
    fun confirmOnEditProfileOpensTheEditorAndRunsNoRow() {
        val handled = act(Action.Confirm, session.copy(row = PanelRow.EditProfile))
        assertEquals(OverlayHandled(OverlayState(row = PanelRow.EditProfile, editor = true), Outcome.Confirmed), handled)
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
        val handled = act(Action.Library, session.copy(row = PanelRow.Record))
        assertEquals(OverlayState(OverlayPanel.Device, PanelRow.Record, 1), handled.state)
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
            val handled = handleOverlay(Action.Confirm, onDevice, device = { outcome })
            assertEquals(OverlayHandled(onDevice, outcome), handled, outcome.name)
        }
    }

    @Test
    fun homeMovesTheFocusToTheResumeRowOfTheSessionPanel() {
        val handled = act(Action.Home, onDevice)
        assertEquals(OverlayState(OverlayPanel.Session, PanelRow.Resume, 3), handled.state)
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
        for (row in PanelRow.entries) {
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

    // Profile editor

    private val editing = OverlayState(row = PanelRow.EditProfile, editor = true)
    private val editorSeen = mutableListOf<Action>()
    private val editorHandler: (Action) -> Outcome = { editorSeen += it; Outcome.Confirmed }

    private fun inEditor(action: Action, state: OverlayState) = handleOverlay(action, state, device, editorHandler)

    @Test
    fun theEditorGetsTheMovesAndTheConfirm() {
        val keys = listOf(Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight, Action.Confirm)
        for (action in keys) {
            assertEquals(OverlayHandled(editing, Outcome.Confirmed), inEditor(action, editing), action.name)
        }
        assertEquals(keys, editorSeen)
        assertEquals(emptyList(), seen)
    }

    @Test
    fun backInTheEditorShowsTheSessionPanelWithTheFocusOnEditProfile() {
        val handled = inEditor(Action.Back, editing)
        assertEquals(OverlayHandled(OverlayState(row = PanelRow.EditProfile), Outcome.Closed), handled)
        assertEquals(emptyList(), editorSeen)
    }

    @Test
    fun theFocusAfterBackFromTheEditorMovesLikeTheSessionPanel() {
        val back = inEditor(Action.Back, editing).state
        assertEquals(PanelRow.Record, act(Action.MoveUp, back).state.row)
        assertEquals(PanelRow.TouchScheme, act(Action.MoveDown, back).state.row)
    }

    @Test
    fun secondaryInTheEditorClosesTheOverlay() {
        assertEquals(OverlayHandled(editing, Outcome.Closed, OverlayEffect.Close), inEditor(Action.Secondary, editing))
    }

    @Test
    fun optionsInTheEditorOpensTheDevicePage() {
        assertEquals(
            OverlayHandled(editing, Outcome.Opened, OverlayEffect.CloseAndOpenDevicePage),
            inEditor(Action.Options, editing),
        )
    }

    @Test
    fun libraryWithTheEditorOpenMovesTheFocusToTheDevicePanelAndKeepsTheEditor() {
        val handled = inEditor(Action.Library, editing)
        assertEquals(OverlayState(OverlayPanel.Device, PanelRow.EditProfile, 1, editor = true), handled.state)
        assertEquals(Outcome.Moved, handled.outcome)
        assertNull(handled.effect)
        assertEquals(emptyList(), editorSeen)
    }

    @Test
    fun homeWithTheEditorOpenMovesTheFocusBackToTheEditor() {
        val onDeviceWithEditor = OverlayState(OverlayPanel.Device, PanelRow.EditProfile, 1, editor = true)
        val handled = inEditor(Action.Home, onDeviceWithEditor)
        assertEquals(OverlayHandled(editing.copy(focusKey = 1), Outcome.Moved), handled)
    }

    @Test
    fun theDevicePanelKeepsItsKeysWithTheEditorOpen() {
        val onDeviceWithEditor = OverlayState(OverlayPanel.Device, PanelRow.EditProfile, 1, editor = true)
        assertEquals(OverlayHandled(onDeviceWithEditor, Outcome.Moved), inEditor(Action.MoveDown, onDeviceWithEditor))
        assertEquals(listOf(Action.MoveDown), seen)
        assertEquals(emptyList(), editorSeen)
    }

    @Test
    fun backFromTheDevicePanelWithTheEditorOpenClosesTheOverlay() {
        val onDeviceWithEditor = OverlayState(OverlayPanel.Device, PanelRow.EditProfile, 1, editor = true)
        assertEquals(
            OverlayHandled(onDeviceWithEditor, Outcome.Closed, OverlayEffect.Close),
            inEditor(Action.Back, onDeviceWithEditor),
        )
    }

    @Test
    fun everyActionHasAnAnswerWithTheEditorOpen() {
        for (state in listOf(editing, editing.copy(panel = OverlayPanel.Device))) for (action in Action.entries) {
            assertEquals(false, inEditor(action, state).outcome == Outcome.NotHandled, "${state.panel} ${action.name}")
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

    @Test
    fun theTouchSchemeRowOpensTheSchemeEditorAndRunsNothing() {
        val handled = act(Action.Confirm, session.copy(row = PanelRow.TouchScheme))
        assertEquals(OverlayHandled(OverlayState(row = PanelRow.TouchScheme, scheme = true), Outcome.Confirmed), handled)
    }

    @Test
    fun theSchemeEditorGetsEachActionAndClosesOnTheOneItLeaves() {
        val open = OverlayState(row = PanelRow.TouchScheme, scheme = true)
        val seen = mutableListOf<Action>()
        for (action in Action.entries) {
            val handled = handleOverlay(action, open, { error("the device panel is hidden") }, { error("no profile editor") }) {
                seen += it
                Outcome.Silent
            }
            assertEquals(OverlayHandled(open, Outcome.Silent), handled)
        }
        assertEquals(Action.entries.toList(), seen)
        assertEquals(
            OverlayHandled(OverlayState(row = PanelRow.TouchScheme), Outcome.Closed),
            handleOverlay(Action.Back, open, { Outcome.NotHandled }),
        )
    }
}
