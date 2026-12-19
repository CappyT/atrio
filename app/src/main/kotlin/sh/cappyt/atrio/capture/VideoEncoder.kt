package sh.cappyt.atrio.capture

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The H.264 encoder behind the input surface of the virtual display. */
internal class VideoEncoder(
    private val clock: RecordClock,
    private val output: RecordOutput,
    private val failed: (Throwable) -> Unit,
) {
    private val thread = HandlerThread("atrio-video-encoder").apply { start() }
    private val codec = MediaCodec.createEncoderByType(RecordSettings.VIDEO_MIME)
    private val ended = CountDownLatch(1)

    // A frame that follows a dropped frame refers to it, so the frames wait for the next key frame.
    private var needKey = false

    private val callback = object : MediaCodec.Callback() {
        override fun onInputBufferAvailable(codec: MediaCodec, index: Int) = Unit

        override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
            try {
                val buffer = codec.getOutputBuffer(index)
                if (buffer != null && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    write(buffer, info)
                }
            } finally {
                codec.releaseOutputBuffer(index, false)
            }
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) ended.countDown()
        }

        override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
            output.addTrack(Track.Video, format)
        }

        override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) {
            failed(e)
        }
    }

    private var input: Surface? = null
    val surface: Surface get() = checkNotNull(input)

    init {
        try {
            codec.setCallback(callback, Handler(thread.looper))
            val format = MediaFormat.createVideoFormat(
                RecordSettings.VIDEO_MIME, RecordSettings.VIDEO_WIDTH, RecordSettings.VIDEO_HEIGHT,
            ).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_PROFILE, RecordSettings.VIDEO_PROFILE_HIGH)
                setInteger(MediaFormat.KEY_BIT_RATE, RecordSettings.VIDEO_BITRATE)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, RecordSettings.VIDEO_KEY_FRAME_SECONDS)
                setInteger(MediaFormat.KEY_FRAME_RATE, RecordSettings.VIDEO_MAX_FPS)
                setInteger(MediaFormat.KEY_MAX_FPS_TO_ENCODER, RecordSettings.VIDEO_MAX_FPS)
            }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            input = codec.createInputSurface()
            codec.start()
        } catch (t: Throwable) {
            release()
            throw t
        }
    }

    private fun write(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        val time = clock.shift(info.presentationTimeUs)
        if (time == null) {
            needKey = true
            return
        }
        if (needKey && info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME == 0) return
        needKey = false
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)
        val data = ByteArray(info.size)
        buffer.get(data)
        output.add(Track.Video, time, info.flags, data)
    }

    /** While paused the encoder takes no frame, and the first frame after the pause is a key frame. */
    fun setPaused(on: Boolean) {
        val extras = Bundle().apply {
            putInt(MediaCodec.PARAMETER_KEY_SUSPEND, if (on) 1 else 0)
            if (!on) putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
        }
        quietly { codec.setParameters(extras) }
    }

    /** Call it after the virtual display is released: it drains the encoder, then frees it. */
    fun stop() {
        quietly { codec.signalEndOfInputStream() }
        ended.await(2, TimeUnit.SECONDS)
        release()
    }

    fun release() {
        quietly { codec.stop() }
        quietly { codec.release() }
        input?.release()
        thread.quitSafely()
    }
}
