package sh.cappyt.atrio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.PatternMatcher
import androidx.core.content.ContextCompat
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
     * Returns whether the system reports the asked state after the command. The app is persistent: its process survives the
     * disable and a force stop, and it would go on with its schemes, so the switch ends it.
     */
    suspend fun set(enabled: Boolean): Boolean {
        val command = if (enabled) {
            "pm enable $GAME_ASSISTANT"
        } else {
            "pm disable-user --user 0 $GAME_ASSISTANT && killall $GAME_ASSISTANT"
        }
        runRoot(command, CommandLimit)
        refresh()
        return on.value == enabled
    }

    companion object {
        /** Follows the package for the life of the process, so a change from outside Atrio counts too. */
        fun open(context: Context, runRoot: suspend (String, Duration) -> RootResult): GameAssistant {
            val app = context.applicationContext
            val assistant = GameAssistant({ gameAssistantInfo(app.packageManager)?.enabled }, runRoot)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = assistant.refresh()
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
                addDataSchemeSpecificPart(GAME_ASSISTANT, PatternMatcher.PATTERN_LITERAL)
            }
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            assistant.refresh()
            return assistant
        }
    }
}

/** The entry of Game Assistant, also while it is off. Null when it is not installed. */
internal fun gameAssistantInfo(packages: PackageManager): ApplicationInfo? = try {
    val flags = PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
    packages.getApplicationInfo(GAME_ASSISTANT, flags)
} catch (_: PackageManager.NameNotFoundException) {
    null
}
