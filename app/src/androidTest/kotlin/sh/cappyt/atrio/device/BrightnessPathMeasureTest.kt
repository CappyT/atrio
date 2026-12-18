package sh.cappyt.atrio.device

import android.provider.Settings
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.root.RootShell

/**
 * Measures the write of `screen_brightness` through the Root Helper. It logs each result with the tag
 * `AtrioBrightness`. It runs only with `-e deviceWrite 1` and sets the start value again in a `finally` block.
 */
class BrightnessPathMeasureTest {
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    private val shell = RootShell()

    private fun root(command: String): String {
        val result = runBlocking { shell.run(command, 5.seconds) }
        check(result is RootResult.Output && result.exitCode == 0) { "helper failed for '$command': $result" }
        return result.lines.joinToString(" ## ")
    }

    private fun displayBrightness(): Double =
        Regex("Display Brightness=([0-9.E-]+)")
            .find(root("dumpsys display | grep -E 'Display Brightness=' | head -1"))!!
            .groupValues[1].toDouble()

    private fun backlight(): Int = root("cat /sys/class/backlight/panel0-backlight/brightness").trim().toInt()

    private fun snapshot() =
        root("dumpsys display | grep -E 'mBrightnessReason=' | head -1") +
            " | display=${displayBrightness()} backlight=${backlight()}" +
            " | " + root("dumpsys power | grep -E 'mWakefulness=' | head -1")

    private fun log(message: String) {
        Log.i("AtrioBrightness", message)
    }

    @Test
    fun helperWriteMovesTheScreen() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deviceWrite") == "1")
        val first = Settings.System.getString(resolver, "screen_brightness")
        log("first screen_brightness=$first ${snapshot()}")
        try {
            val expected = listOf(40 to 0.10..0.20, 200 to 0.65..0.90, 1 to 0.0..0.002, 200 to 0.65..0.90, 0 to 0.65..0.90)
            val seen = mutableMapOf<Int, Pair<Long, Int>>()
            // The last two steps show that the value 0 changes the setting and not the screen: it stays in the range of 200.
            for ((value, range) in expected) {
                root("input keyevent KEYCODE_WAKEUP; input keyevent KEYCODE_SHIFT_LEFT")
                Thread.sleep(800)
                val started = System.nanoTime()
                val reply = root("settings put system screen_brightness $value")
                val callMs = (System.nanoTime() - started) / 1_000_000
                var settledMs = -1L
                while (settledMs < 0 && System.nanoTime() - started < 8_000_000_000L) {
                    Thread.sleep(250)
                    if (displayBrightness() in range) settledMs = (System.nanoTime() - started) / 1_000_000
                }
                val read = Settings.System.getString(resolver, "screen_brightness")
                seen[value] = settledMs to backlight()
                log("put $value: reply='$reply' call=$callMs ms, setting=$read, in range after $settledMs ms, ${snapshot()}")
                assertEquals(value.toString(), read)
                assertTrue("$value did not move the display within 8 s", settledMs in 0..5000)
            }
            val (lowNode, highNode, oneNode) = listOf(40, 200, 1).map { seen.getValue(it).second }
            assertTrue("backlight nodes $lowNode $highNode $oneNode", oneNode < lowNode && lowNode < highNode)
            assertTrue("screen is awake", root("dumpsys power | grep -E 'mWakefulness=' | head -1").contains("Awake"))
        } finally {
            if (first == null) root("settings delete system screen_brightness")
            else root("settings put system screen_brightness $first")
            Thread.sleep(1500)
            log("restored: setting=${Settings.System.getString(resolver, "screen_brightness")} ${snapshot()}")
        }
        assertEquals(first, Settings.System.getString(resolver, "screen_brightness"))
    }
}
