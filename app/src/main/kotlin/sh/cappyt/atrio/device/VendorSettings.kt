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
import kotlinx.coroutines.flow.map

/** Reads a `Settings.System` key of the vendor. A direct read works from the app process (see `docs/device/device-facts.md`). */
class VendorSettings(private val resolver: ContentResolver) : VendorSource {
    override fun read(key: String): String? {
        val global = globalName(key) ?: return Settings.System.getString(resolver, key)
        return Settings.Global.getString(resolver, global)
    }

    private fun globalName(key: String): String? = key.substringAfter("global:", "").ifEmpty { null }

    fun readInt(key: String): Int? = read(key)?.trim()?.toIntOrNull()

    override fun observe(key: String): Flow<String?> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(read(key))
            }
        }
        resolver.registerContentObserver(globalName(key)?.let(Settings.Global::getUriFor) ?: Settings.System.getUriFor(key), false, observer)
        trySend(read(key))
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()

    /** Emits the current value at once, then after each change. Null when the key is absent or not a number. */
    fun observeInt(key: String): Flow<Int?> = observe(key).map { it?.trim()?.toIntOrNull() }.distinctUntilChanged()
}
