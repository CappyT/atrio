package sh.cappyt.atrio.probe

import android.content.Context
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.TextView

/** Content of a probe window or probe activity: a tinted panel with a text. It consumes and logs every key, motion and touch event. */
internal class ProbeView(context: Context, private val who: String, text: String, tint: Int) : FrameLayout(context) {
    init {
        setBackgroundColor(tint)
        isFocusable = true
        isFocusableInTouchMode = true
        addView(
            TextView(context).apply {
                this.text = text
                textSize = 36f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
            },
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        ProbeLog.key(who, event)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        ProbeLog.motion(who, event)
        return true
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_UP) ProbeLog.touch(who, event)
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        ProbeLog.focus(who, hasWindowFocus)
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        ProbeLog.bars(who, insets)
        return super.onApplyWindowInsets(insets)
    }

    /** Asks the insets controller of the window to hide the system bars, as the design of the Overlay window does. */
    fun hideBars() {
        windowInsetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
