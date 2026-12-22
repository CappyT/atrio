package sh.cappyt.atrio.standin

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.sin

/**
 * The test APK has no Kotlin runtime: the activity runs outside the instrumentation, in a process that loads only this
 * APK. So each parameter of a non-private function is nullable and no call goes to the standard library. That avoids
 * the null checks that the compiler adds. Check with `dexdump` that the classes name no `Lkotlin/` type.
 *
 * A game for device checks, with plain Views. It moves a square each frame and logs each key event, each
 * gamepad motion event, each touch as shares of the window from 0 to 10000, and each focus change with the tag `AtrioStandIn`. While it gets the string extra `tone` with
 * the value `on`, it plays a 1 kHz tone with the usage `USAGE_GAME`.
 */
class StandInGame : Activity() {
    private var track: AudioTrack? = null
    private var label: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val field = FrameLayout(this)
        field.setBackgroundColor(Color.BLACK)
        val square = View(this)
        square.setBackgroundColor(Color.WHITE)
        field.addView(square, FrameLayout.LayoutParams(160, 160, Gravity.CENTER_VERTICAL))
        val text = TextView(this)
        text.setTextColor(Color.YELLOW)
        text.textSize = 40f
        text.gravity = Gravity.CENTER
        field.addView(text, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        label = text
        setContentView(field)
        startFrames(field, square)
        applyTone(intent)
        applyLabel(intent)
        Log.i(TAG, "create pid=${android.os.Process.myPid()}")
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyTone(intent)
        applyLabel(intent)
        Log.i(TAG, "newIntent")
    }

    override fun onResume() {
        super.onResume()
        Log.i(TAG, "resume")
    }

    override fun onPause() {
        Log.i(TAG, "pause")
        super.onPause()
    }

    override fun onDestroy() {
        stopTone()
        Log.i(TAG, "destroy")
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        Log.i(TAG, "focus has=$hasFocus")
    }

    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        val now = SystemClock.uptimeMillis()
        Log.i(
            TAG,
            "key action=${event.action} code=${event.keyCode} source=0x${Integer.toHexString(event.source)} dev=${event.deviceId} " +
                "eventTime=${event.eventTime} arrival=$now lag=${now - event.eventTime} repeat=${event.repeatCount} " +
                "flags=0x${Integer.toHexString(event.flags)}",
        )
        return event.keyCode != KeyEvent.KEYCODE_BACK
    }

    override fun dispatchTouchEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val root: View? = window.decorView
        if (root == null) return false
        val i = event.actionIndex
        Log.i(
            TAG,
            "touch action=${event.actionMasked} id=${event.getPointerId(i)} count=${event.pointerCount} " +
                "x=${(event.getX(i) * 10000 / root.width).toInt()} y=${(event.getY(i) * 10000 / root.height).toInt()} " +
                "dev=${event.deviceId} eventTime=${event.eventTime}",
        )
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val now = SystemClock.uptimeMillis()
        Log.i(
            TAG,
            "motion action=${event.action} source=0x${Integer.toHexString(event.source)} dev=${event.deviceId} " +
                "x=${event.getAxisValue(MotionEvent.AXIS_X)} y=${event.getAxisValue(MotionEvent.AXIS_Y)} " +
                "hatx=${event.getAxisValue(MotionEvent.AXIS_HAT_X)} haty=${event.getAxisValue(MotionEvent.AXIS_HAT_Y)} " +
                "eventTime=${event.eventTime} arrival=$now lag=${now - event.eventTime}",
        )
        return true
    }

    private fun applyTone(intent: Intent?) {
        val tone = intent?.getStringExtra("tone")
        if (tone != null && tone.equals("on")) startTone() else stopTone()
    }

    /** The string extra `label` shows a cue for the owner during a check that needs the real buttons. */
    private fun applyLabel(intent: Intent?) {
        val text = label
        if (text != null) text.text = intent?.getStringExtra("label")
    }

    private fun startTone() {
        if (track != null) return
        val rate = 48000
        val samples = ShortArray(rate)
        for (i in 0 until rate) samples[i] = (sin(2 * PI * 1000 * i / rate) * 16000).toInt().toShort()
        val t: AudioTrack? = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        if (t == null) return
        t.write(samples, 0, samples.size)
        t.setLoopPoints(0, samples.size, -1)
        t.play()
        track = t
        Log.i(TAG, "tone on")
    }

    private fun stopTone() {
        val t = track
        if (t != null) {
            t.stop()
            t.release()
            Log.i(TAG, "tone off")
        }
        track = null
    }

    private fun startFrames(field: FrameLayout, square: View) {
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                val size = field.height / 6
                val travel = field.width - size
                val phase = (SystemClock.uptimeMillis() % 2000) / 2000f
                square.translationX = if (travel > 0) travel * (if (phase < 0.5f) phase * 2 else (1 - phase) * 2) else 0f
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(callback)
    }
}

private const val TAG = "AtrioStandIn"
