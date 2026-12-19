package sh.cappyt.atrio.capture

import android.media.AudioAttributes
import android.media.MediaCodecInfo
import android.media.MediaFormat
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecordSettingsTest {
    @Test
    fun videoIsH264HighAt16MbitInFullHdWithAKeyFrameEachSecond() {
        assertEquals(MediaFormat.MIMETYPE_VIDEO_AVC, RecordSettings.VIDEO_MIME)
        assertEquals(MediaCodecInfo.CodecProfileLevel.AVCProfileHigh, RecordSettings.VIDEO_PROFILE_HIGH)
        assertEquals(16_000_000, RecordSettings.VIDEO_BITRATE)
        assertEquals(1920, RecordSettings.VIDEO_WIDTH)
        assertEquals(1080, RecordSettings.VIDEO_HEIGHT)
        assertEquals(1, RecordSettings.VIDEO_KEY_FRAME_SECONDS)
        assertEquals(60, RecordSettings.VIDEO_MAX_FPS)
    }

    @Test
    fun soundIsAacLcAt48KhzStereoAnd192Kbit() {
        assertEquals(MediaFormat.MIMETYPE_AUDIO_AAC, RecordSettings.AUDIO_MIME)
        assertEquals(MediaCodecInfo.CodecProfileLevel.AACObjectLC, RecordSettings.AUDIO_PROFILE_LC)
        assertEquals(48_000, RecordSettings.AUDIO_SAMPLE_RATE)
        assertEquals(2, RecordSettings.AUDIO_CHANNELS)
        assertEquals(192_000, RecordSettings.AUDIO_BITRATE)
    }

    @Test
    fun theCaptureTakesTheUsagesGameMediaAndUnknown() {
        assertEquals(
            setOf(AudioAttributes.USAGE_GAME, AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_UNKNOWN),
            RecordSettings.CAPTURE_USAGES.toSet(),
        )
    }

    @Test
    fun theFileNameHoldsTheTimeOfTheStart() {
        assertEquals("Atrio_20261219_093507.mp4", RecordFile.name(LocalDateTime.of(2026, 12, 19, 9, 35, 7)))
        assertEquals("Atrio_20270102_235959.mp4", RecordFile.name(LocalDateTime.of(2027, 1, 2, 23, 59, 59)))
    }

    @Test
    fun theFileGoesToTheFolderAtrioOfTheMovies() {
        assertEquals("Movies/Atrio", RecordFile.RELATIVE_PATH)
        assertEquals("video/mp4", RecordFile.MIME)
    }

    @Test
    fun aFileWithNoVideoFrameIsDeleted() {
        assertFalse(RecordFile.keep(0))
        assertTrue(RecordFile.keep(1))
        assertTrue(RecordFile.keep(1_200))
    }
}
