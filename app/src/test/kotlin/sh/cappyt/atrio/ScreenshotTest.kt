package sh.cappyt.atrio

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenshotTest {
    @Test
    fun theNameHasTheTimeAndThePackage() {
        assertEquals(
            "Screenshot_20261221-143005_sh.cappyt.atrio.test.png",
            screenshotName(LocalDateTime.of(2026, 12, 21, 14, 30, 5), "sh.cappyt.atrio.test"),
        )
    }

    @Test
    fun theWindowsGoFor50MsBeforeTheCaptureAndComeBackBeforeTheSave() = runTest {
        val calls = mutableListOf<String>()
        val saved = screenshotRun(
            hide = { calls += "hide $currentTime" },
            show = { calls += "show $currentTime" },
            capture = { calls += "capture $currentTime"; "image" },
            save = { calls += "save $it"; true },
        )
        assertTrue(saved)
        assertEquals(listOf("hide 0", "capture 50", "show 50", "save image"), calls)
    }

    @Test
    fun aFailedCaptureIsAFailureAndTheWindowsComeBack() = runTest {
        val calls = mutableListOf<String>()
        val saved = screenshotRun<String>(
            hide = { calls += "hide" },
            show = { calls += "show" },
            capture = { null },
            save = { calls += "save"; true },
        )
        assertFalse(saved)
        assertEquals(listOf("hide", "show"), calls)
    }

    @Test
    fun aFailedSaveIsAFailure() = runTest {
        assertFalse(screenshotRun(hide = {}, show = {}, capture = { "image" }, save = { false }))
    }

    @Test
    fun aCancelledRunBringsTheWindowsBack() = runTest {
        val calls = mutableListOf<String>()
        val job = launch {
            screenshotRun<String>(hide = { calls += "hide" }, show = { calls += "show" }, capture = { awaitCancellation() }, save = { true })
        }
        advanceTimeBy(60)
        job.cancel()
        job.join()
        assertEquals(listOf("hide", "show"), calls)
    }
}
