package sh.cappyt.atrio.probe

import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets

/** Log lines of the window probes. Each line starts with the name of the window that logs it. Tag `AtrioWin`. */
internal object ProbeLog {
    const val TAG = "AtrioWin"

    fun key(who: String, e: KeyEvent) {
        val now = SystemClock.uptimeMillis()
        Log.i(
            TAG,
            "$who key action=${e.action} code=${e.keyCode} source=0x${e.source.toString(16)} dev=${e.deviceId} " +
                "eventTime=${e.eventTime} arrival=$now lag=${now - e.eventTime} repeat=${e.repeatCount}",
        )
    }

    fun motion(who: String, e: MotionEvent) {
        val now = SystemClock.uptimeMillis()
        Log.i(
            TAG,
            "$who motion action=${e.action} source=0x${e.source.toString(16)} dev=${e.deviceId} x=${e.getAxisValue(MotionEvent.AXIS_X)} " +
                "y=${e.getAxisValue(MotionEvent.AXIS_Y)} hatx=${e.getAxisValue(MotionEvent.AXIS_HAT_X)} " +
                "haty=${e.getAxisValue(MotionEvent.AXIS_HAT_Y)} eventTime=${e.eventTime} arrival=$now lag=${now - e.eventTime}",
        )
    }

    fun touch(who: String, e: MotionEvent) =
        Log.i(TAG, "$who touch action=${e.action} source=0x${e.source.toString(16)} x=${e.x} y=${e.y}")

    fun focus(who: String, has: Boolean) = Log.i(TAG, "$who focus has=$has")

    fun bars(who: String, insets: WindowInsets) = Log.i(
        TAG,
        "$who bars status=${insets.isVisible(WindowInsets.Type.statusBars())} nav=${insets.isVisible(WindowInsets.Type.navigationBars())}",
    )

    fun event(who: String, text: String) = Log.i(TAG, "$who $text")
}
