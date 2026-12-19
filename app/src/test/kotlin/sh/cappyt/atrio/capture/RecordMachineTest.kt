package sh.cappyt.atrio.capture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class RecordMachineTest {
    private fun TestScope.watch(machine: RecordMachine): List<RecordEvent> {
        val events = mutableListOf<RecordEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { machine.events.toList(events) }
        return events
    }

    private fun running(machine: RecordMachine = RecordMachine()): RecordMachine = machine.apply {
        assertTrue(start())
        assertTrue(projectionReady())
        assertTrue(recordingStarted(withSound = true))
    }

    @Test
    fun startMovesIdleToStartingAndOnlyOnce() {
        val machine = RecordMachine()
        assertTrue(machine.start())
        assertEquals(RecordState.Starting, machine.state.value)
        assertFalse(machine.start())
    }

    @Test
    fun aStartedRecordingRunsWithNoTimeAndNoPause() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        running(machine)
        assertEquals(RecordState.Recording(0, false), machine.state.value)
        assertEquals(emptyList(), events)
    }

    @Test
    fun aRecordingWithNoSoundSaysSo() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        machine.start()
        machine.recordingStarted(withSound = false)
        assertEquals(listOf(RecordEvent.NoSound), events)
        assertTrue(machine.state.value is RecordState.Recording)
    }

    @Test
    fun aRefusedCaptureReturnsToIdleAndFails() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        machine.start()
        machine.captureRefused()
        assertEquals(RecordState.Idle, machine.state.value)
        assertEquals(listOf(RecordEvent.Failed), events)
    }

    @Test
    fun aFailedProjectionDuringTheStartReturnsToIdleAndFails() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        machine.start()
        machine.projectionReady()
        machine.projectionFailed()
        assertEquals(RecordState.Idle, machine.state.value)
        assertEquals(listOf(RecordEvent.Failed), events)
    }

    @Test
    fun aFailedProjectionDuringARecordingStopsItAndKeepsTheFile() {
        val machine = running()
        machine.projectionFailed()
        assertEquals(RecordState.Stopping, machine.state.value)
    }

    @Test
    fun stopMovesRecordingToStoppingAndTheSavedFileEndsIt() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        running(machine)
        assertTrue(machine.stop(StopReason.User))
        assertEquals(RecordState.Stopping, machine.state.value)
        assertFalse(machine.stop(StopReason.User))
        machine.finished(saved = true)
        assertEquals(RecordState.Idle, machine.state.value)
        assertEquals(listOf(RecordEvent.Saved), events)
    }

    @Test
    fun aFileThatTheServiceDeletedGivesNoSavedEvent() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        running(machine)
        machine.stop(StopReason.User)
        machine.finished(saved = false)
        assertEquals(RecordState.Idle, machine.state.value)
        assertEquals(listOf(RecordEvent.Failed), events)
    }

    @Test
    fun screenOffStopsTheRecording() {
        val machine = running()
        assertTrue(machine.stop(StopReason.ScreenOff))
        assertEquals(RecordState.Stopping, machine.state.value)
    }

    @Test
    fun theEndOfTheProjectionBySystemStopsTheRecording() {
        val machine = running()
        assertTrue(machine.stop(StopReason.ProjectionEnded))
        assertEquals(RecordState.Stopping, machine.state.value)
    }

    @Test
    fun lowSpaceStopsTheRecordingAndSaysSo() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        running(machine)
        assertTrue(RecordSettings.isLowSpace(499L * 1024 * 1024))
        machine.stop(StopReason.LowSpace)
        assertEquals(RecordState.Stopping, machine.state.value)
        assertEquals(listOf(RecordEvent.LowSpace), events)
    }

    @Test
    fun theLimitOfFreeSpaceIs500Megabytes() {
        assertTrue(RecordSettings.isLowSpace(499L * 1024 * 1024))
        assertFalse(RecordSettings.isLowSpace(500L * 1024 * 1024))
        assertFalse(RecordSettings.isLowSpace(8L * 1024 * 1024 * 1024))
    }

    @Test
    fun aStopDuringStartingCancelsTheStartAndTheServiceReleasesTheProjection() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        machine.start()
        assertTrue(machine.stop(StopReason.User))
        assertEquals(RecordState.Idle, machine.state.value)
        assertFalse(machine.projectionReady())
        assertEquals(emptyList(), events)
        assertTrue(machine.start())
        assertTrue(machine.projectionReady())
    }

    @Test
    fun aRefusedCaptureAfterACancelIsNotAFailure() = runTest {
        val machine = RecordMachine()
        val events = watch(machine)
        machine.start()
        machine.stop(StopReason.User)
        machine.captureRefused()
        assertEquals(RecordState.Idle, machine.state.value)
        assertEquals(emptyList(), events)
    }

    @Test
    fun aRecordingThatStartsAfterACancelIsNotAccepted() {
        val machine = RecordMachine()
        machine.start()
        machine.projectionReady()
        machine.stop(StopReason.User)
        assertFalse(machine.recordingStarted(withSound = true))
        assertEquals(RecordState.Idle, machine.state.value)
    }

    @Test
    fun aPauseAndAResumeChangeTheFlagAndCallTheListener() {
        val machine = running()
        val calls = mutableListOf<Boolean>()
        machine.onPause = { calls += it }
        machine.setPaused(true)
        assertEquals(RecordState.Recording(0, true), machine.state.value)
        machine.setPaused(true)
        machine.setPaused(false)
        assertEquals(RecordState.Recording(0, false), machine.state.value)
        assertEquals(listOf(true, false), calls)
    }

    @Test
    fun aPauseDuringStartingStartsTheRecordingPaused() {
        val machine = RecordMachine()
        machine.start()
        machine.setPaused(true)
        assertTrue(machine.pauseWanted)
        machine.recordingStarted(withSound = true)
        assertEquals(RecordState.Recording(0, true), machine.state.value)
    }

    @Test
    fun aPauseWithNoRecordingChangesNothing() {
        val machine = RecordMachine()
        machine.setPaused(true)
        assertFalse(machine.pauseWanted)
        assertEquals(RecordState.Idle, machine.state.value)
    }

    @Test
    fun theRecordedTimeUpdatesOnlyWhileRecording() {
        val machine = RecordMachine()
        machine.updateRecorded(5_000)
        assertEquals(RecordState.Idle, machine.state.value)
        running(machine)
        machine.updateRecorded(5_000)
        assertEquals(RecordState.Recording(5_000, false), machine.state.value)
    }

    @Test
    fun theStateAfterStopHoldsNoPauseForTheNextRecording() {
        val machine = running()
        machine.setPaused(true)
        machine.stop(StopReason.User)
        machine.finished(saved = true)
        running(machine)
        assertEquals(RecordState.Recording(0, false), machine.state.value)
    }
}
