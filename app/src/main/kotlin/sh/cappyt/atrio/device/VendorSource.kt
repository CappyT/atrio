package sh.cappyt.atrio.device

import kotlinx.coroutines.flow.Flow

/** The settings that the Hub reads. A JVM test gives a fake. */
interface VendorSource {
    /** The text of a `Settings.System` key, or null when the key is not set. `global:` before the key names `Settings.Global`. */
    fun read(key: String): String?

    /** Emits the text at once, then after each change. */
    fun observe(key: String): Flow<String?>
}
