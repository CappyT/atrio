package sh.cappyt.atrio.probe

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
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

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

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
    }
}
