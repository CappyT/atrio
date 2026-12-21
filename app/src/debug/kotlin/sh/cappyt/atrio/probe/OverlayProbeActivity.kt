package sh.cappyt.atrio.probe

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Translucent activity in a task of its own (the fallback route of the Overlay window). It consumes and logs every
 * key, motion and touch event, and asks for the system bars to be hidden. The log name is `activity`. A new intent with the
 * boolean extra `finish` ends it.
 */
class OverlayProbeActivity : Activity() {
    private var view: ProbeView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        val content = ProbeView(this, WHO, "ATRIO PROBE ACTIVITY", 0xAA602010.toInt())
        view = content
        setContentView(content)
        ProbeLog.event(WHO, "create pid=${android.os.Process.myPid()} task=$taskId")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("finish", false)) finish()
    }

    override fun onResume() {
        super.onResume()
        view?.hideBars()
        ProbeLog.event(WHO, "resume")
    }

    override fun onPause() {
        ProbeLog.event(WHO, "pause")
        super.onPause()
    }

    override fun onDestroy() {
        ProbeLog.event(WHO, "destroy")
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        ProbeLog.focus(WHO, hasFocus)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        ProbeLog.key(WHO, event)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        ProbeLog.motion(WHO, event)
        return true
    }

    private companion object {
        const val WHO = "activity"
    }
}
