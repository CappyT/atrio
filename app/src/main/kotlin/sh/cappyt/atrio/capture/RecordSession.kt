package sh.cappyt.atrio.capture

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import java.time.LocalDateTime

/**
 * One recording from the projection to the file. [open] makes each part and throws with nothing left open. The
 * clock of the recording is `System.nanoTime`, the clock of the frames that a virtual display gives.
 */
internal class RecordSession private constructor(
    private val projection: MediaProjection,
    private val callback: MediaProjection.Callback,
    private val clock: RecordClock,
    private val output: RecordOutput,
    private val video: VideoEncoder,
    private val audio: AudioCapture?,
    private val display: VirtualDisplay,
) {
    val withSound: Boolean get() = audio != null

    fun setPaused(on: Boolean) {
        val now = nowUs()
        if (on) clock.pause(now) else clock.resume(now)
        video.setPaused(on)
    }

    fun recordedMillis(): Long = clock.recordedMillis(nowUs())

    /** Stops each part and finishes the file. True when the file has video and is in the folder. */
    fun stop(discard: Boolean = false): Boolean {
        quietly { projection.unregisterCallback(callback) }
        display.release()
        projection.stop()
        audio?.stop()
        video.stop()
        val keep = RecordFile.keep(output.close()) && !discard
        if (keep) output.publish() else output.delete()
        return keep
    }

    companion object {
        private fun nowUs() = System.nanoTime() / 1000

        fun open(
            context: Context,
            projection: MediaProjection,
            startPaused: Boolean,
            ended: () -> Unit,
            failed: (Throwable) -> Unit,
        ): RecordSession {
            val callback = object : MediaProjection.Callback() {
                override fun onStop() = ended()
            }
            val clock = RecordClock(nowUs()).also { if (startPaused) it.pause(nowUs()) }
            val record = AudioCapture.openRecord(context, projection)
            var output: RecordOutput? = null
            var sound: AudioCapture? = null
            var encoder: VideoEncoder? = null
            try {
                output = RecordOutput(context.contentResolver, if (record != null) 2 else 1, LocalDateTime.now())
                sound = record?.let { AudioCapture(it, clock, output, failed) }
                encoder = VideoEncoder(clock, output, failed)
                if (startPaused) encoder.setPaused(true)
                projection.registerCallback(callback, Handler(Looper.getMainLooper()))
                val display = projection.createVirtualDisplay(
                    "Atrio",
                    RecordSettings.VIDEO_WIDTH,
                    RecordSettings.VIDEO_HEIGHT,
                    context.resources.displayMetrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    encoder.surface,
                    null,
                    null,
                ) ?: error("the projection gave no virtual display")
                sound?.start()
                return RecordSession(projection, callback, clock, output, encoder, sound, display)
            } catch (t: Throwable) {
                quietly { projection.unregisterCallback(callback) }
                if (sound != null) sound.release() else record?.release()
                encoder?.release()
                output?.close()
                output?.delete()
                projection.stop()
                throw t
            }
        }
    }
}
