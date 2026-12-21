package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.overlay.SessionRow

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRunnerTest {
    private val calls = mutableListOf<String>()
    private var front: Front = Front.App("a.b", "Game")
    private var recording = false
    private val runner = SessionRunner(
        scope = TestScope(UnconfinedTestDispatcher()),
        front = { front },
        closeOverlay = { calls += "close" },
        isRecording = { recording },
        startRecording = { calls += "start" },
        stopRecording = { calls += "stop" },
        screenshot = { calls += "screenshot ${it.packageName}" },
        closeApp = { calls += "closeApp ${it.packageName}" },
    )

    private fun take() = calls.toList().also { calls.clear() }

    @Test
    fun resumeOnlyClosesTheOverlay() {
        runner.run(SessionRow.Resume)
        assertEquals(listOf("close"), take())
    }

    @Test
    fun screenshotClosesTheOverlayThenCapturesTheAppInFront() {
        runner.run(SessionRow.Screenshot)
        assertEquals(listOf("close", "screenshot a.b"), take())
    }

    @Test
    fun recordStartsWhenNoRecordingRuns() {
        runner.run(SessionRow.Record)
        assertEquals(listOf("start", "close"), take())
    }

    @Test
    fun recordStopsAnActiveRecordingBeforeTheClose() {
        recording = true
        runner.run(SessionRow.Record)
        assertEquals(listOf("stop", "close"), take())
    }

    @Test
    fun closeAppClosesTheOverlayThenStopsTheAppInFront() {
        runner.run(SessionRow.CloseApp)
        assertEquals(listOf("close", "closeApp a.b"), take())
    }

    @Test
    fun withNoAppInFrontScreenshotAndCloseAppOnlyCloseTheOverlay() {
        front = Front.Hub
        runner.run(SessionRow.Screenshot)
        runner.run(SessionRow.CloseApp)
        assertEquals(listOf("close", "close"), take())
    }
}
