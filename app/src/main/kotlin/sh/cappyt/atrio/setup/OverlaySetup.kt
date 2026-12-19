package sh.cappyt.atrio.setup

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import sh.cappyt.atrio.root.RootResult

/** The setup step of the Overlay: the accessibility entry and the permissions of the recording. */
class OverlaySetup(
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
    suspend fun turnOn(): Boolean {
        val services = services() ?: return false
        if (SERVICE !in services || connected()) return enable(services)
        return put(services - SERVICE) && put(services)
    }

    private suspend fun enable(services: List<String>): Boolean {
        if (SERVICE !in services && !put(services + SERVICE)) return false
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
        const val SERVICE = "sh.cappyt.atrio/.OverlayService"
        private val LIMIT = 5.seconds
    }
}
