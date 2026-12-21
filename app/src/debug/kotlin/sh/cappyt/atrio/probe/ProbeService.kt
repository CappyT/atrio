package sh.cappyt.atrio.probe

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Key filter probe. It logs each key event with the tag `AtrioProbe`: action, source, device id, event time, time of
 * arrival, repeat count and the time between arrival and answer. It consumes Home down and up only while the bit 1 of
 * `Settings.Global` `atrio_probe_consume` is set. The log call runs on its own thread, so it adds nothing to the answer time.
 * It also adds windows of type `TYPE_ACCESSIBILITY_OVERLAY` on the commands of [ProbeCommandReceiver].
 */
class ProbeService : AccessibilityService() {
    private val logThread = HandlerThread("probe-log").apply { start() }
    private val logHandler = Handler(logThread.looper)
    internal val windows by lazy { ProbeWindows(this) }

    override fun onServiceConnected() {
        current = this
        Log.i(ProbeKeys.TAG, "service connected pid=${android.os.Process.myPid()}")
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val arrival = SystemClock.uptimeMillis()
        val started = System.nanoTime()
        val home = event.keyCode == KeyEvent.KEYCODE_HOME || event.keyCode == KEYCODE_MOVE_HOME
        val consume = home && ProbeKeys.consumes(contentResolver, ProbeKeys.FILTER)
        val answerUs = (System.nanoTime() - started) / 1000
        val line = "filter action=${event.action} code=${event.keyCode} source=0x${event.source.toString(16)} " +
            "dev=${event.deviceId} eventTime=${event.eventTime} arrival=$arrival lag=${arrival - event.eventTime} " +
            "repeat=${event.repeatCount} flags=0x${event.flags.toString(16)} home=$home consume=$consume answerUs=$answerUs"
        logHandler.post { Log.i(ProbeKeys.TAG, line) }
        return consume
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val arrival = SystemClock.uptimeMillis()
        val line = "event type=${event.eventType} pkg=${event.packageName} class=${event.className} eventTime=${event.eventTime} " +
            "arrival=$arrival lag=${arrival - event.eventTime}"
        logHandler.post { Log.i(ProbeKeys.TAG, line) }
    }

    /**
     * Screenshot test of task 1.3 for the window [kind]. It adds the window, takes a screenshot (the control, the image
     * holds the window), then removes the window and takes a screenshot after each delay of [DELAYS] (0 ms, the next
     * frame, and 16 to 100 ms), twice. The log line has `holds=true` while the image still shows the window, and the colour
     * at two places. The control and the image after 0 ms go to the cache folder of the app, so a script can look at them.
     */
    internal fun screenshotTest(kind: String) {
        val steps = ArrayDeque<() -> Unit>()
        val main = Handler(Looper.getMainLooper())
        fun later(ms: Long, action: () -> Unit) = steps.add { main.postDelayed({ action(); next(steps) }, ms) }
        later(0) { windows.add(kind) }
        later(400) { shot(kind, "with", save = true) }
        for (delay in DELAYS + DELAYS) {
            later(600) { windows.remove(kind) }
            if (delay == FRAME) {
                steps.add { Choreographer.getInstance().postFrameCallback { shot(kind, "after-frame", false); next(steps) } }
            } else {
                later(delay) { shot(kind, "after-$delay", save = delay == 0L) }
            }
            later(600) { windows.add(kind) }
            later(400) { }
        }
        later(600) { windows.remove(kind) }
        later(0) { ProbeLog.event(kind, "screenshot test done") }
        next(steps)
    }

    private fun next(steps: ArrayDeque<() -> Unit>) {
        steps.removeFirstOrNull()?.invoke()
    }

    private fun shot(kind: String, label: String, save: Boolean) {
        val started = SystemClock.uptimeMillis()
        takeScreenshot(
            android.view.Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    val hardware = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                    val bitmap = hardware?.copy(Bitmap.Config.ARGB_8888, false)
                    result.hardwareBuffer.close()
                    if (bitmap == null) {
                        Log.i(TAG13, "shot $kind $label no bitmap")
                        return
                    }
                    val bar = bitmap.getPixel(320, 60)
                    val center = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
                    val corner = bitmap.getPixel(bitmap.width - 50, bitmap.height - 50)
                    Log.i(
                        TAG13,
                        "shot $kind $label ${bitmap.width}x${bitmap.height} ms=${SystemClock.uptimeMillis() - started} " +
                            "holds=${if (kind == "bar") Color.green(bar) - Color.red(bar) > 0x20 else Color.blue(corner) - Color.red(corner) > 0x20} " +
                            "bar=${hex(bar)} center=${hex(center)} corner=${hex(corner)}",
                    )
                    if (save) java.io.FileOutputStream(java.io.File(cacheDir, "probe13-$kind-$label.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }

                override fun onFailure(errorCode: Int) {
                    Log.i(TAG13, "shot $kind $label failed code=$errorCode")
                }
            },
        )
    }

    private fun hex(color: Int) = "#%08x".format(color)

    internal fun globalScreenshot() {
        val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        Log.i(TAG13, "global screenshot action returned $ok at ${SystemClock.uptimeMillis()}")
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        Log.i(ProbeKeys.TAG, "service unbound")
        windows.removeAll()
        if (current === this) current = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        logThread.quitSafely()
        super.onDestroy()
    }

    companion object {
        private const val KEYCODE_MOVE_HOME = 122

        /** The bound service of this process, for the window commands. */
        @Volatile
        internal var current: ProbeService? = null

        private const val TAG13 = "Atrio13"
        private const val FRAME = -1L
        private val DELAYS = listOf(0L, FRAME, 16L, 25L, 33L, 50L, 100L)
    }
}
