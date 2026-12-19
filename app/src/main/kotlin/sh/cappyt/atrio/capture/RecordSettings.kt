package sh.cappyt.atrio.capture

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The encoder settings and the limits of a recording. The values are the platform constants, as plain numbers. */
object RecordSettings {
    const val VIDEO_MIME = "video/avc"
    const val VIDEO_WIDTH = 1920
    const val VIDEO_HEIGHT = 1080
    /** `MediaCodecInfo.CodecProfileLevel.AVCProfileHigh`. */
    const val VIDEO_PROFILE_HIGH = 8
    const val VIDEO_BITRATE = 16_000_000
    const val VIDEO_KEY_FRAME_SECONDS = 1
    const val VIDEO_MAX_FPS = 60

    const val AUDIO_MIME = "audio/mp4a-latm"
    /** `MediaCodecInfo.CodecProfileLevel.AACObjectLC`. */
    const val AUDIO_PROFILE_LC = 2
    const val AUDIO_SAMPLE_RATE = 48_000
    const val AUDIO_CHANNELS = 2
    const val AUDIO_BITRATE = 192_000

    /** The `AudioAttributes` usages: game, media and unknown. */
    val CAPTURE_USAGES = listOf(14, 1, 0)

    const val LOW_SPACE_BYTES = 500L * 1024 * 1024
    const val SPACE_CHECK_MILLIS = 10_000L
    const val TICK_MILLIS = 1_000L
    const val CAPTURE_TIMEOUT_MILLIS = 60_000L

    fun isLowSpace(freeBytes: Long): Boolean = freeBytes < LOW_SPACE_BYTES
}

object RecordFile {
    const val RELATIVE_PATH = "Movies/Atrio"
    const val MIME = "video/mp4"

    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun name(at: LocalDateTime): String = "Atrio_${stamp.format(at)}.mp4"

    /** A file with no video frame holds nothing to play. */
    fun keep(videoFrames: Int): Boolean = videoFrames > 0
}
