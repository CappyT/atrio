package sh.cappyt.atrio.probe

import android.content.ContentResolver
import android.provider.Settings

/** The `Settings.Global` key that lets a probe consume Home. Bit 1 is the key filter, bit 2 is the Controller Driver listener. */
internal object ProbeKeys {
    const val TAG = "AtrioProbe"
    private const val CONSUME = "atrio_probe_consume"
    const val FILTER = 1
    const val LISTENER = 2

    fun consumes(resolver: ContentResolver, bit: Int): Boolean =
        Settings.Global.getInt(resolver, CONSUME, 0) and bit != 0
}
