package sh.cappyt.atrio.setup

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import sh.cappyt.atrio.root.RootResult

/**
 * The setup step of the Overlay: the accessibility entry and the permissions of the recording. [scope] outlives the
 * caller of [turnOn]: leaving the settings page does not stop it between its two writes.
 */
class OverlaySetup(
    private val scope: CoroutineScope,
    private val runRoot: suspend (command: String, limit: Duration) -> RootResult,
    private val connected: () -> Boolean,
    private val setupDone: () -> Boolean,
    private val markSetupDone: () -> Unit,
) {
    /** Runs "Enable" and "Grant" when `overlaySetupDone` is false. Returns whether the step is done. */
    suspend fun runAtStart(): Boolean {
        if (setupDone()) return true
        if (!enable(services() ?: return false) || !grant()) return false
        markSetupDone()
        return true
    }

    /** The action "Turn on". False when a command failed: the caller opens the accessibility settings. */
    suspend fun turnOn(): Boolean = scope.async { turnOnNow() }.await()

    /** A listed service that is not connected gets a write without its entry, then with it: the system binds it again. */
    private suspend fun turnOnNow(): Boolean {
        val services = services() ?: return false
        if (services.none { isService(it) } || connected()) return enable(services)
        val others = services.filterNot { isService(it) }
        return put(others) && put(others + SERVICE)
    }

    private suspend fun enable(services: List<String>): Boolean {
        if (services.none { isService(it) } && !put(services + SERVICE)) return false
        return ok("settings put secure accessibility_enabled 1")
    }

    private suspend fun grant(): Boolean =
        ok("pm grant sh.cappyt.atrio android.permission.RECORD_AUDIO") &&
            ok("pm grant sh.cappyt.atrio android.permission.POST_NOTIFICATIONS") &&
            ok("appops set sh.cappyt.atrio PROJECT_MEDIA allow")

    private suspend fun services(): List<String>? {
        val result = runRoot("settings get secure enabled_accessibility_services", LIMIT)
        if (result !is RootResult.Output || result.exitCode != 0) return null
        val text = result.lines.firstOrNull()?.trim().orEmpty()
        return if (text == "null") emptyList() else text.split(':').filter { it.isNotEmpty() }
    }

    private suspend fun put(services: List<String>): Boolean =
        ok("settings put secure enabled_accessibility_services '${services.joinToString(":")}'")

    private suspend fun ok(command: String): Boolean {
        val result = runRoot(command, LIMIT)
        return result is RootResult.Output && result.exitCode == 0
    }

    companion object {
        private const val SERVICE = "sh.cappyt.atrio/.OverlayService"

        /** The accessibility settings of the system write the full form, Atrio the short one. */
        private const val SERVICE_FULL = "sh.cappyt.atrio/sh.cappyt.atrio.OverlayService"

        private fun isService(entry: String) = entry == SERVICE || entry == SERVICE_FULL
        private val LIMIT = 5.seconds
    }
}
