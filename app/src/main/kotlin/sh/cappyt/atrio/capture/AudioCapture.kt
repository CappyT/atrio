package sh.cappyt.atrio.capture

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import java.nio.ByteBuffer

/**
 * The sound of the apps: an `AudioRecord` with a playback capture, read in a thread of its own into an AAC encoder.
 * The thread reads while the recording is paused and drops those samples, so the sound stays in step with the video.
 */
internal class AudioCapture(
    private val record: AudioRecord,
    private val clock: RecordClock,
    private val output: RecordOutput,
    private val failed: (Throwable) -> Unit,
) {
    private val codec = MediaCodec.createEncoderByType(RecordSettings.AUDIO_MIME)
    private val thread = Thread(::run, "atrio-audio-capture")

    @Volatile
    private var running = false

    init {
        try {
            val format = MediaFormat.createAudioFormat(
                RecordSettings.AUDIO_MIME, RecordSettings.AUDIO_SAMPLE_RATE, RecordSettings.AUDIO_CHANNELS,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, RecordSettings.AUDIO_PROFILE_LC)
                setInteger(MediaFormat.KEY_BIT_RATE, RecordSettings.AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, CHUNK_BYTES)
            }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
        } catch (t: Throwable) {
            release()
            throw t
        }
    }

    fun start() {
        running = true
        record.startRecording()
        thread.start()
    }

    private fun run() {
        val info = MediaCodec.BufferInfo()
        val chunk = ByteArray(CHUNK_BYTES)
        val startUs = System.nanoTime() / 1000
        var readFrames = 0L
        var keptFrames = 0L
        var baseUs = -1L
        var lastUs = 0L
        try {
            while (running) {
                val n = record.read(chunk, 0, chunk.size)
                if (n < 0) {
                    if (running) error("AudioRecord.read returned $n")
                    break
                }
                if (n == 0) continue
                val rawUs = startUs + readFrames * 1_000_000 / RecordSettings.AUDIO_SAMPLE_RATE
                readFrames += n / FRAME_BYTES
                if (clock.isPaused(rawUs)) continue
                if (baseUs < 0) baseUs = clock.shift(rawUs) ?: continue
                lastUs = baseUs + keptFrames * 1_000_000 / RecordSettings.AUDIO_SAMPLE_RATE
                keptFrames += n / FRAME_BYTES
                queue(chunk, n, lastUs, 0)
                drain(info)
            }
            queue(chunk, 0, lastUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            var tries = 0
            while (!drain(info) && tries++ < 100) Thread.sleep(20)
        } catch (t: Throwable) {
            if (running) failed(t)
        }
    }

    private fun queue(data: ByteArray, size: Int, ptsUs: Long, flags: Int) {
        val index = codec.dequeueInputBuffer(INPUT_TIMEOUT_US)
        if (index < 0) return
        val buffer = codec.getInputBuffer(index) ?: return
        buffer.clear()
        buffer.put(data, 0, size)
        codec.queueInputBuffer(index, 0, size, ptsUs, flags)
    }

    /** Writes the ready output. True when the end of the stream came. */
    private fun drain(info: MediaCodec.BufferInfo): Boolean {
        while (true) {
            val index = codec.dequeueOutputBuffer(info, 0)
            when {
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> output.addTrack(Track.Audio, codec.outputFormat)
                index < 0 -> return false
                else -> {
                    val buffer: ByteBuffer? = codec.getOutputBuffer(index)
                    if (buffer != null && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        val data = ByteArray(info.size)
                        buffer.get(data)
                        output.add(Track.Audio, info.presentationTimeUs, info.flags, data)
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                }
            }
        }
    }

    /** Ends the capture and drains the encoder. */
    fun stop() {
        running = false
        quietly { record.stop() }
        thread.join(3_000)
        release()
    }

    fun release() {
        quietly { codec.stop() }
        quietly { codec.release() }
        quietly { record.release() }
    }

    companion object {
        private const val FRAME_BYTES = RecordSettings.AUDIO_CHANNELS * 2
        private const val CHUNK_BYTES = 1024 * FRAME_BYTES
        private const val INPUT_TIMEOUT_US = 10_000L

        /** Null when the recording has no sound: no microphone permission, or the system refuses the capture. */
        fun openRecord(context: Context, projection: MediaProjection): AudioRecord? {
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return null
            }
            return try {
                val capture = AudioPlaybackCaptureConfiguration.Builder(projection).apply {
                    RecordSettings.CAPTURE_USAGES.forEach(::addMatchingUsage)
                }.build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RecordSettings.AUDIO_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build()
                val buffer = AudioRecord.getMinBufferSize(
                    RecordSettings.AUDIO_SAMPLE_RATE, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                )
                AudioRecord.Builder()
                    .setAudioPlaybackCaptureConfig(capture)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(maxOf(buffer, CHUNK_BYTES) * 4)
                    .build()
                    .takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            } catch (_: RuntimeException) {
                null
            }
        }
    }
}
