package sh.cappyt.atrio

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.locks.LockSupport
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fast input on the Library grid of the debug build. The test sends key presses and stick pushes with exact gaps,
 * as the input pipeline of the system does, and reads the plate in focus from a screenshot. It writes nothing to the
 * store. The arguments are `keys` (key codes), `gap` (ms between two presses), `pushes`, `pushGap`, `axis` (`hat` for
 * the D-pad), `open` (a key code that opens the Library), `warm` (moves before the frame counters reset) and `expect` (the column of the first row that holds the focus
 * at the end). Without `keys` the test sends 5 right presses 50 ms apart and expects column 5. Without `pushes` it sends
 * 3 pushes 100 ms apart and expects column 3. The log lines of the app (`AtrioInput`, `AtrioFeedback`) and the lines of
 * this test (`AtrioFast`) show each press.
 */
class FastInputDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val arguments = InstrumentationRegistry.getArguments()
    private lateinit var scenario: ActivityScenario<HomeActivity>
    private lateinit var activity: HomeActivity

    private fun openTheLibrary() {
        val context = instrumentation.targetContext
        val intent = Intent(context, HomeActivity::class.java).putExtra("atrio.page", "library")
        scenario = ActivityScenario.launch(intent)
        scenario.onActivity { activity = it }
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (!activity.window.decorView.hasWindowFocus() && SystemClock.uptimeMillis() < deadline) Thread.sleep(50)
        assertTrue("the Hub has the window focus", activity.window.decorView.hasWindowFocus())
        Thread.sleep(2_000)
        // The release build has no start page option: a key opens the Library from the home screen.
        arguments.getString("open")?.let {
            press(-1, it.toInt())
            Thread.sleep(1_500)
        }
    }

    @After
    fun close() {
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun fastKeyPresses() {
        openTheLibrary()
        val keys = (arguments.getString("keys") ?: "22,22,22,22,22").split(",").map(String::toInt)
        val gap = (arguments.getString("gap") ?: "50").toLong()
        // Warm-up presses run before the frame counters reset: the first moves of a new page cost more.
        repeat((arguments.getString("warm") ?: "0").toInt()) {
            press(-1, if (it % 2 == 0) 22 else 21)
            Thread.sleep(150)
        }
        Thread.sleep(500)
        shell("dumpsys gfxinfo ${instrumentation.targetContext.packageName} reset")
        val start = System.nanoTime()
        keys.forEachIndexed { index, key ->
            waitUntil(start + index * gap * 1_000_000)
            check(activity.window.decorView.hasWindowFocus()) { "the Hub lost the window focus" }
            press(index, key)
        }
        finish("keys", if (arguments.getString("keys") == null) 5 else null)
    }

    @Test
    fun storeValues() {
        val prefs = instrumentation.targetContext.getSharedPreferences("hub", Context.MODE_PRIVATE)
        Log.i(TAG, "store sounds=${prefs.getBoolean("sounds", true)} haptics=${prefs.getBoolean("haptics", true)}")
    }

    @Test
    fun fastStickPushes() {
        openTheLibrary()
        val pushes = (arguments.getString("pushes") ?: "3").toInt()
        val gap = (arguments.getString("pushGap") ?: "100").toLong()
        shell("dumpsys gfxinfo ${instrumentation.targetContext.packageName} reset")
        val device = gamepadId()
        val axis = if (arguments.getString("axis") == "hat") MotionEvent.AXIS_HAT_X else MotionEvent.AXIS_X
        val start = System.nanoTime()
        repeat(pushes) { index ->
            waitUntil(start + index * gap * 1_000_000)
            check(activity.window.decorView.hasWindowFocus()) { "the Hub lost the window focus" }
            Log.i(TAG, "push $index at ${SystemClock.uptimeMillis()}")
            stick(device, axis, 1f)
            Thread.sleep(40)
            stick(device, axis, 0f)
        }
        finish("stick", if (arguments.getString("pushes") == null) 3 else null)
    }

    private fun press(index: Int, code: Int) {
        val time = SystemClock.uptimeMillis()
        Log.i(TAG, "press $index key=$code at $time")
        inject(KeyEvent(time, time, KeyEvent.ACTION_DOWN, code, 0))
        Thread.sleep(15)
        val up = SystemClock.uptimeMillis()
        inject(KeyEvent(time, up, KeyEvent.ACTION_UP, code, 0))
    }

    private fun inject(event: android.view.InputEvent) {
        check(instrumentation.uiAutomation.injectInputEvent(event, false)) { "injection refused" }
    }

    private fun stick(device: Int, axis: Int, x: Float) {
        val time = SystemClock.uptimeMillis()
        val properties = arrayOf(MotionEvent.PointerProperties().apply { id = 0 })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { setAxisValue(axis, x) })
        val event = MotionEvent.obtain(
            time, time, MotionEvent.ACTION_MOVE, 1, properties, coords, 0, 0, 1f, 1f, device, 0,
            InputDevice.SOURCE_JOYSTICK, 0,
        )
        inject(event)
    }

    private fun gamepadId(): Int =
        InputDevice.getDeviceIds().firstOrNull {
            InputDevice.getDevice(it)?.sources?.and(InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        } ?: 0

    private fun waitUntil(nanos: Long) {
        while (true) {
            val left = nanos - System.nanoTime()
            if (left <= 0) return
            if (left > 500_000) LockSupport.parkNanos(left - 300_000)
        }
    }

    private fun shell(command: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes().decodeToString() }

    private fun finish(name: String, defaultColumn: Int?) {
        Thread.sleep(500)
        val gfx = shell("dumpsys gfxinfo ${instrumentation.targetContext.packageName}")
        Regex("(Total frames rendered|Janky frames|50th|90th|95th|99th percentile|Number Missed Vsync|Number High input latency|Number Slow UI thread).*")
            .findAll(gfx).forEach { Log.i(TAG, "gfx ${it.value.trim()}") }
        Thread.sleep(500)
        val shot = instrumentation.uiAutomation.takeScreenshot()
        val dir = instrumentation.targetContext.getExternalFilesDir(null)
        File(dir, "fast-$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val column = focusedColumn(shot)
        Log.i(TAG, "focused column of the first row: $column")
        (arguments.getString("expect")?.toInt() ?: defaultColumn)?.let { assertEquals("the plate in focus", it, column) }
    }

    /** The first-row Library plate with the light fill of the plate in focus, or -1. Plate centres: x 230 + 292.4 per column. */
    private fun focusedColumn(shot: Bitmap): Int = (0 until 6).firstOrNull {
        val pixel = shot.getPixel((230 + it * 292.4).toInt(), 300)
        Color.red(pixel) > 200 && Color.blue(pixel) > 180
    } ?: -1

    private companion object {
        const val TAG = "AtrioFast"
    }
}
