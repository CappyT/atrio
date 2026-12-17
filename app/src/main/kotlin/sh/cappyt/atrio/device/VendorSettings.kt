package sh.cappyt.atrio.device

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Reads a `Settings.System` key of the vendor. A direct read works from the app process (see `docs/device/device-facts.md`). */
class VendorSettings(private val resolver: ContentResolver) {
    fun read(key: String): String? = Settings.System.getString(resolver, key)

    fun readInt(key: String): Int? = read(key)?.trim()?.toIntOrNull()

    /** Emits the current value at once, then after each change. Null when the key is absent or not a number. */
    fun observeInt(key: String): Flow<Int?> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(readInt(key))
            }
        }
        resolver.registerContentObserver(Settings.System.getUriFor(key), false, observer)
        trySend(readInt(key))
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()
}
