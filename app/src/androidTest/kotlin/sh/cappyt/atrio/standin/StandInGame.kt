package sh.cappyt.atrio.standin

import android.app.Activity
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.Window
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
 * gamepad motion event, each touch as shares of the window from 0 to 10000, and each focus change with the tag
 * `AtrioStandIn`. While it gets the string extra `tone` with the value `on`, it plays a 1 kHz tone with the usage `USAGE_GAME`. With the string extra `scene` with the value `on`, it
 * fills the screen with a drawn landscape, for the screenshots of the documentation. With the int extra `memory` it takes
 * that many MB of memory that does not compress, and logs the time of each step and the slowest frame of each second.
 */
class StandInGame : Activity() {
    private var track: AudioTrack? = null
    private var label: TextView? = null

    // The field keeps the bitmaps alive.
    @Volatile
    private var memory: Array<Bitmap?>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val scene = TextUtils.equals("on", intent?.getStringExtra("scene"))
        if (scene) requestWindowFeature(Window.FEATURE_NO_TITLE)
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
        if (scene) {
            field.removeAllViews()
            // A game draws each frame. Two dark pixels that move keep the frame rate of the bar real.
            square.setBackgroundColor(Color.rgb(38, 84, 84))
            field.addView(square, FrameLayout.LayoutParams(2, 2, Gravity.BOTTOM))
            val res: Resources? = resources
            field.background = BitmapDrawable(res, landscape(1920, 1080))
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            @Suppress("DEPRECATION")
            field.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        setContentView(field)
        startFrames(field, square)
        applyTone(intent)
        applyLabel(intent)
        applyMemory(intent)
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

    private fun applyMemory(intent: Intent?) {
        val asked = intent?.getIntExtra("memory", 0) ?: 0
        if (asked == 0) return
        watchFrames()
        Thread { takeMemory(asked) }.start()
    }

    /** Bitmaps live in the native heap, so the limit of the Java heap does not count. */
    private fun takeMemory(asked: Int) {
        val random = java.util.Random(7)
        val row = IntArray(STEP_WIDTH)
        val steps = asked / STEP_MB
        val held = arrayOfNulls<Bitmap>(steps)
        memory = held
        var step = 0
        while (step < steps) {
            val start = SystemClock.uptimeMillis()
            val bitmap: Bitmap? = Bitmap.createBitmap(STEP_WIDTH, STEP_HEIGHT, Bitmap.Config.ARGB_8888)
            if (bitmap == null) return
            var y = 0
            while (y < STEP_HEIGHT) {
                var x = 0
                while (x < STEP_WIDTH) {
                    row[x] = random.nextInt() or (0xFF shl 24)
                    x++
                }
                bitmap.setPixels(row, 0, STEP_WIDTH, 0, y, STEP_WIDTH, 1)
                y++
            }
            held[step] = bitmap
            step++
            Log.i(TAG, "memory mb=${step * STEP_MB} ms=${SystemClock.uptimeMillis() - start}")
        }
        Log.i(TAG, "memory done")
    }

    private fun watchFrames() {
        val choreographer: Choreographer? = Choreographer.getInstance()
        if (choreographer == null) return
        choreographer.postFrameCallback(object : Choreographer.FrameCallback {
            private var last = 0L
            private var second = 0L
            private var worst = 0L
            private var frames = 0

            override fun doFrame(frameTimeNanos: Long) {
                if (last != 0L) {
                    val gap = frameTimeNanos - last
                    if (gap > worst) worst = gap
                    frames++
                }
                last = frameTimeNanos
                if (second == 0L) second = frameTimeNanos
                if (frameTimeNanos - second >= 1_000_000_000L) {
                    Log.i(TAG, "frames n=$frames worst=${worst / 1_000_000}")
                    second = frameTimeNanos
                    worst = 0L
                    frames = 0
                }
                choreographer.postFrameCallback(this)
            }
        })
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

private const val STEP_MB = 64
private const val STEP_WIDTH = 4096
private const val STEP_HEIGHT = 4096
private const val TAG = "AtrioStandIn"

/**
 * A sky, a sun, three rows of hills and some platforms, drawn once in a bitmap: an override of `onDraw` would get a null
 * check of the Kotlin runtime.
 */
private fun landscape(width: Int, height: Int): Bitmap? {
    val bitmap: Bitmap? = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    if (bitmap == null) return null
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val w = width.toFloat()
    val h = height.toFloat()
    paint.shader = LinearGradient(0f, 0f, 0f, h, Color.rgb(58, 120, 190), Color.rgb(250, 196, 140), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader = null
    paint.color = Color.rgb(255, 236, 190)
    canvas.drawCircle(w * 0.62f, h * 0.34f, h * 0.09f, paint)
    hills(canvas, paint, w, h, 0.56f, 0.10f, 2.1f, Color.rgb(112, 128, 176))
    hills(canvas, paint, w, h, 0.68f, 0.08f, 3.3f, Color.rgb(70, 104, 140))
    hills(canvas, paint, w, h, 0.82f, 0.05f, 5.2f, Color.rgb(38, 84, 84))
    platform(canvas, paint, w * 0.40f, h * 0.62f, w * 0.13f, h)
    platform(canvas, paint, w * 0.58f, h * 0.50f, w * 0.10f, h)
    paint.color = Color.rgb(230, 92, 74)
    canvas.drawRoundRect(w * 0.45f, h * 0.53f, w * 0.48f, h * 0.62f, 18f, 18f, paint)
    return bitmap
}

private fun hills(canvas: Canvas, paint: Paint, w: Float, h: Float, base: Float, height: Float, waves: Float, colour: Int) {
    val path = Path()
    path.moveTo(0f, h)
    var x = 0f
    while (x <= w) {
        path.lineTo(x, h * (base - height * sin(x / w * waves * PI + waves).toFloat()))
        x += 8f
    }
    path.lineTo(w, h)
    path.close()
    paint.color = colour
    canvas.drawPath(path, paint)
}

private fun platform(canvas: Canvas, paint: Paint, left: Float, top: Float, width: Float, h: Float) {
    paint.color = Color.rgb(92, 66, 58)
    canvas.drawRoundRect(left, top, left + width, top + h * 0.06f, 14f, 14f, paint)
    paint.color = Color.rgb(112, 176, 96)
    canvas.drawRoundRect(left, top, left + width, top + h * 0.02f, 14f, 14f, paint)
}
