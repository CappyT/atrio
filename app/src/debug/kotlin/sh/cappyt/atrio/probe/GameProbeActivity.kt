package sh.cappyt.atrio.probe

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController

/**
 * A game in immersive mode, for the check of the system bars: it hides the bars and draws a moving square. It runs in
 * its own process and task. The int extra `fps` (60 or 30, on a 120 Hz display) limits the frame rate, so a check can measure
 * the frame counter of the display at a known rate. It logs keys, touch downs, focus and the state of the bars with the name `game`. It is not the stand-in
 * game: the stand-in shows the bars. A new intent with the boolean extra `finish` ends it.
 */
class GameProbeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        setContentView(Field(this, intent.getIntExtra("fps", 0)))
        ProbeLog.event(WHO, "create pid=${android.os.Process.myPid()} task=$taskId")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("finish", false)) finish()
    }

    override fun onResume() {
        super.onResume()
        hideBars()
        ProbeLog.event(WHO, "resume")
    }

    override fun onPause() {
        ProbeLog.event(WHO, "pause")
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        ProbeLog.focus(WHO, hasFocus)
        if (hasFocus) hideBars()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        ProbeLog.key(WHO, event)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        ProbeLog.motion(WHO, event)
        return true
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) ProbeLog.touch(WHO, event)
        return super.dispatchTouchEvent(event)
    }

    private fun hideBars() {
        window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private class Field(context: Context, fps: Int) : View(context) {
        private val paint = Paint().apply { color = Color.WHITE }
        private val every = if (fps > 0) 120 / fps else 1
        private var vsync = 0L
        private val tick = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                vsync++
                if (vsync % every == 0L) invalidate()
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (every > 1) Choreographer.getInstance().postFrameCallback(tick)
        }

        override fun onDetachedFromWindow() {
            Choreographer.getInstance().removeFrameCallback(tick)
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.rgb(40, 0, 0))
            val size = height / 6f
            val phase = (SystemClock.uptimeMillis() % 2000) / 2000f
            val x = (width - size) * (if (phase < 0.5f) phase * 2 else (1 - phase) * 2)
            canvas.drawRect(x, height / 2f, x + size, height / 2f + size, paint)
            if (every == 1) postInvalidateOnAnimation()
        }

        override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
            ProbeLog.bars(WHO, insets)
            return super.onApplyWindowInsets(insets)
        }
    }

    private companion object {
        const val WHO = "game"
    }
}
