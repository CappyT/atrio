package sh.cappyt.atrio.capture

import android.content.ContentResolver
import android.content.ContentValues
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.nio.ByteBuffer
import java.time.LocalDateTime

internal enum class Track { Video, Audio }

/** Runs a release step of a part that may be in any state, and ignores its failure. */
internal inline fun quietly(step: () -> Unit) {
    try {
        step()
    } catch (_: Exception) {
    }
}

/**
 * The pending `MediaStore` item and the muxer that writes into it. Each thread that has a track calls [add].
 * The muxer starts when each track has its format, and [add] holds the samples until then.
 */
internal class RecordOutput(private val resolver: ContentResolver, tracks: Int, at: LocalDateTime) {
    private class Sample(val track: Track, val ptsUs: Long, val flags: Int, val data: ByteArray)

    private val uri: Uri
    private val descriptor: ParcelFileDescriptor
    private val muxer: MediaMuxer
    private val ids = IntArray(Track.entries.size)
    private val gate = MuxGate<Sample>(tracks, { muxer.start() }) { sample ->
        val info = MediaCodec.BufferInfo().apply { set(0, sample.data.size, sample.ptsUs, sample.flags) }
        muxer.writeSampleData(ids[sample.track.ordinal], ByteBuffer.wrap(sample.data), info)
        if (sample.track == Track.Video) frames++
    }
    private var frames = 0

    init {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, RecordFile.name(at))
            put(MediaStore.Video.Media.MIME_TYPE, RecordFile.MIME)
            put(MediaStore.Video.Media.RELATIVE_PATH, RecordFile.RELATIVE_PATH)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        uri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: error("MediaStore refused the item")
        try {
            descriptor = resolver.openFileDescriptor(uri, "rw") ?: error("no descriptor for the item")
            muxer = MediaMuxer(descriptor.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    private val added = BooleanArray(Track.entries.size)

    @Synchronized
    fun addTrack(track: Track, format: MediaFormat) {
        if (added[track.ordinal] || gate.isStarted()) return
        ids[track.ordinal] = muxer.addTrack(format)
        added[track.ordinal] = true
        gate.announceTrack(track)
    }

    fun add(track: Track, ptsUs: Long, flags: Int, data: ByteArray) {
        gate.add(Sample(track, ptsUs, flags, data))
    }

    /** Closes the muxer. Returns the number of video frames in the file, or 0 when the muxer did not stop. */
    fun close(): Int {
        val stopped = runCatching { if (gate.isStarted()) muxer.stop() }.isSuccess
        quietly { muxer.release() }
        quietly { descriptor.close() }
        return if (stopped) frames else 0
    }

    fun publish() {
        resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
    }

    fun delete() {
        resolver.delete(uri, null, null)
    }
}
