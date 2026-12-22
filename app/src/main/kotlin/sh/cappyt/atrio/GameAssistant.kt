package sh.cappyt.atrio

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import sh.cappyt.atrio.root.RootResult

internal const val GAME_ASSISTANT = "com.rp.gameassistant"
private val CommandLimit = 10.seconds

/** The vendor app Game Assistant: whether it is on, and its switch. [read] gives null when it is not installed. */
class GameAssistant(
    private val read: () -> Boolean?,
    private val runRoot: suspend (String, Duration) -> RootResult,
) {
    private val on = MutableStateFlow(read())

    val state: StateFlow<Boolean?> = on

    fun refresh() {
        on.value = read()
    }

    /**
     * Returns whether the system reports the asked state after the command. The app is persistent: its process stays, or
     * comes back after a kill, until the device restarts. It sends no scheme from the disable on (measured).
     */
    suspend fun set(enabled: Boolean): Boolean {
        val command = if (enabled) "pm enable $GAME_ASSISTANT" else "pm disable-user --user 0 $GAME_ASSISTANT"
        runRoot(command, CommandLimit)
        refresh()
        return on.value == enabled
    }

    companion object {
        /** Follows the package for the life of the process, so a change from outside Atrio counts too. */
        fun open(context: Context, runRoot: suspend (String, Duration) -> RootResult): GameAssistant {
            val app = context.applicationContext
            val assistant = GameAssistant({ gameAssistantInfo(app.packageManager)?.enabled }, runRoot)
            followPackage(app, GAME_ASSISTANT, assistant::refresh)
            assistant.refresh()
            return assistant
        }
    }
}

/** The entry of Game Assistant, also while it is off. Null when it is not installed. */
internal fun gameAssistantInfo(packages: PackageManager): ApplicationInfo? = packageInfo(packages, GAME_ASSISTANT)
