package sh.cappyt.atrio.probe

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "Atrio13"

/**
 * Probe activity of the capture intent (task 1.3). It is transparent and has no history. It starts
 * `MediaProjectionManager.createScreenCaptureIntent()`, logs the result code and the time to the result, and gives a
 * granted result to [CaptureProbeService]. Protected with `DUMP`: it starts a capture.
 */
class CaptureProbeActivity : Activity() {
    private var started = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(MediaProjectionManager::class.java)
        started = SystemClock.uptimeMillis()
        Log.i(TAG, "capture intent start pid=${android.os.Process.myPid()}")
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        Log.i(TAG, "capture intent result code=$resultCode data=${data != null} ms=${SystemClock.uptimeMillis() - started}")
        if (resultCode == RESULT_OK && data != null) {
            val intent = Intent(this, CaptureProbeService::class.java).putExtra("code", resultCode).putExtra("data", data)
            startForegroundService(intent)
        }
        finish()
    }

    private companion object {
        const val REQUEST = 7
    }
}

/**
 * Foreground service of type `mediaProjection`. It takes the projection, opens a virtual display into an `ImageReader`,
 * records 3 s of playback capture for the usages game, media and unknown, and logs the RMS and the power at 1 kHz and at
 * five other frequencies. Not exported: only [CaptureProbeActivity] starts it.
 */
class CaptureProbeService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Probe", NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Atrio probe").build()
        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        Log.i(TAG, "capture service foreground")
        val code = intent?.getIntExtra("code", 0) ?: 0
        val data = intent?.getParcelableExtra("data", Intent::class.java)
        thread(name = "capture-probe") {
            try {
                run(code, data!!)
            } catch (e: Exception) {
                Log.e(TAG, "capture failed", e)
            }
            Handler(Looper.getMainLooper()).post {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                Log.i(TAG, "capture service done")
            }
        }
        return START_NOT_STICKY
    }

    private fun run(code: Int, data: Intent) {
        val manager = getSystemService(MediaProjectionManager::class.java)
        val projection: MediaProjection = checkNotNull(manager.getMediaProjection(code, data)) { "no projection" }
        Log.i(TAG, "projection taken")
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "projection stopped by the system")
            }
        }, Handler(Looper.getMainLooper()))
        video(projection)
        audio(projection)
        projection.stop()
    }

    private fun video(projection: MediaProjection) {
        val reader = ImageReader.newInstance(960, 540, PixelFormat.RGBA_8888, 2)
        val display = projection.createVirtualDisplay("atrio-probe", 960, 540, 160, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, null)
        val started = SystemClock.uptimeMillis()
        var frames = 0
        while (SystemClock.uptimeMillis() - started < 2000) {
            val image = reader.acquireLatestImage()
            if (image != null) {
                frames++
                image.close()
            }
            Thread.sleep(16)
        }
        Log.i(TAG, "video frames acquired in 2 s: $frames")
        display?.release()
        reader.close()
    }

    private fun audio(projection: MediaProjection) {
        val config = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()
        val record = AudioRecord.Builder().setAudioFormat(format).setAudioPlaybackCaptureConfig(config).setBufferSizeInBytes(RATE * 4).build()
        Log.i(TAG, "audio record state=${record.state}")
        record.startRecording()
        val samples = ShortArray(RATE * 2 * 3)
        var read = 0
        while (read < samples.size) {
            val n = record.read(samples, read, samples.size - read)
            if (n <= 0) {
                Log.i(TAG, "audio read returned $n")
                break
            }
            read += n
        }
        record.stop()
        record.release()
        val mono = DoubleArray(read / 2) { (samples[it * 2] + samples[it * 2 + 1]) / 2.0 / 32768.0 }
        val rms = sqrt(mono.sumOf { it * it } / maxOf(mono.size, 1))
        val powers = FREQS.joinToString(" ") { "${it}Hz=%.5f".format(java.util.Locale.ROOT, goertzel(mono, it)) }
        Log.i(TAG, "audio samples=${mono.size} rms=%.5f $powers".format(java.util.Locale.ROOT, rms))
    }

    /** Amplitude of one frequency in the signal (a single-bin Fourier sum). */
    private fun goertzel(signal: DoubleArray, frequency: Int): Double {
        if (signal.isEmpty()) return 0.0
        var re = 0.0
        var im = 0.0
        for (i in signal.indices) {
            val angle = 2 * PI * frequency * i / RATE
            re += signal[i] * cos(angle)
            im -= signal[i] * sin(angle)
        }
        return 2 * sqrt(re * re + im * im) / signal.size
    }

    private companion object {
        const val CHANNEL = "atrio-probe"
        const val RATE = 48000
        val FREQS = listOf(250, 500, 800, 1000, 1200, 2000, 4000)
    }
}
