package sh.cappyt.atrio.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** The volume index of a slider place. A slider has one place for each index, from 0 to [max]. */
fun volumeIndex(place: Int, max: Int): Int = place.coerceIn(0, max.coerceAtLeast(0))

/** The media volume. [set] makes no system volume window, because it passes no flag. */
class Volume(context: Context) {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)

    val max: Int get() = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    fun read(): Int = audio.getStreamVolume(AudioManager.STREAM_MUSIC)

    /** Sets the index and returns the volume that the device holds after the call. */
    fun set(index: Int): Int {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, volumeIndex(index, max), 0)
        return read()
    }

    /** Emits the volume at once, then after each change by any writer. The receiver lives while a collector runs. */
    fun changes(): Flow<Int> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                // One change gives five broadcasts, one for each stream type that aliases the music stream.
                if (intent.getIntExtra(EXTRA_STREAM_TYPE, -1) == AudioManager.STREAM_MUSIC) trySend(read())
            }
        }
        appContext.registerReceiver(receiver, IntentFilter(VOLUME_CHANGED_ACTION), Context.RECEIVER_EXPORTED)
        trySend(read())
        awaitClose { appContext.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private companion object {
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val EXTRA_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    }
}
