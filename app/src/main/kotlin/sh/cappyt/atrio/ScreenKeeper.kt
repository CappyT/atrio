package sh.cappyt.atrio

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSource

/**
 * Keeps the screen on while the owner asks for it, until the screen goes off or the console restarts. [hold] takes or
 * releases the wake lock, and [clear] writes the key to off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScreenKeeper(
    private val vendor: VendorSource,
    private val hold: (Boolean) -> Unit,
    private val clear: suspend () -> Unit,
    private val bootId: () -> String?,
) {
    suspend fun run(screenOn: Flow<Boolean>) {
        // The request that a screen off ended. The lock must not come back when the write of the key fails.
        var ended: String? = null
        try {
            combine(vendor.observe(VendorKeys.KeepAwake), screenOn, ::Pair).distinctUntilChanged().collectLatest { (text, on) ->
                val asked = ClockLimits.read(text, bootId()) == 1
                if (text != ended) ended = null
                if (asked && !on) ended = text
                hold(asked && on && ended == null)
                if (ended != null) clear()
            }
        } finally {
            hold(false)
        }
    }
}
