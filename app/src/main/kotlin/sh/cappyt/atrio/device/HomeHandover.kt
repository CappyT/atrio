package sh.cappyt.atrio.device

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import sh.cappyt.atrio.root.RootResult

/**
 * Moves the Home protection between the vendor key and `homeProtection` of the store. The store and the key
 * are function values: `device` does not import `store`.
 */
class HomeHandover(
    private val readKey: () -> Int?,
    private val runRoot: suspend (command: String, limit: Duration) -> RootResult,
    private val homeProtection: () -> Boolean?,
    private val setHomeProtection: (Boolean) -> Unit,
    private val enabledServices: () -> String?,
) {
    /** Runs when the service connects, and when the vendor key changes to 1. False when the root write failed. */
    suspend fun take(): Boolean {
        when (readKey()) {
            1 -> {
                setHomeProtection(true)
                return writeKey(0)
            }
            0 -> if (homeProtection() == null) setHomeProtection(false)
        }
        return true
    }

    /** Runs in `onUnbind`. False when the root write failed. */
    suspend fun giveBack(): Boolean = if (homeProtection() == true) writeKey(1) else true

    /** Covers a process that died without `onUnbind`. */
    suspend fun atStart(): Boolean {
        val listed = enabledServices().orEmpty().split(':').any { it == SERVICE || it == SERVICE_FULL }
        return if (!listed && homeProtection() == true) writeKey(1) else true
    }

    private suspend fun writeKey(value: Int): Boolean {
        val result = runRoot("settings put system ${VendorKeys.HomeProtection} $value", LIMIT)
        return result is RootResult.Output && result.exitCode == 0
    }

    companion object {
        private const val SERVICE = "sh.cappyt.atrio/.OverlayService"
        private const val SERVICE_FULL = "sh.cappyt.atrio/sh.cappyt.atrio.OverlayService"
        private val LIMIT = 5.seconds
    }
}
