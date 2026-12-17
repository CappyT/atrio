package sh.cappyt.atrio.setup

import kotlin.time.Duration
import sh.cappyt.atrio.R
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootLimits
import sh.cappyt.atrio.root.RootResult

sealed interface SetupFailure {
    data class Helper(val failure: RootFailure) : SetupFailure
    data class NotGranted(val exitCode: Int) : SetupFailure
}

sealed interface SetupResult<out D> {
    /** `setup_done` was already true at start, so nothing ran. */
    data object Skipped : SetupResult<Nothing>
    data object AlreadyHeld : SetupResult<Nothing>
    data object TakenThroughHelper : SetupResult<Nothing>

    /** The caller shows [message] and starts [dialog]. */
    data class NeedsDialog<D>(val failure: SetupFailure, val message: Int, val dialog: D) : SetupResult<D>
}

fun messageFor(failure: SetupFailure): Int = when (failure) {
    is SetupFailure.Helper -> when (failure.failure) {
        RootFailure.NotAvailable -> R.string.setup_failed_not_available
        RootFailure.Busy -> R.string.setup_failed_busy
        RootFailure.Timeout -> R.string.setup_failed_timeout
        RootFailure.TooLong -> R.string.setup_failed_too_long
    }
    is SetupFailure.NotGranted -> R.string.setup_failed_not_granted
}

/** The home role steps. [D] is the system dialog request, so this class holds no Android type. */
class HomeSetup<D>(
    private val roleHeld: () -> Boolean,
    private val runRoot: suspend (command: String, limit: Duration) -> RootResult,
    private val setupDone: () -> Boolean,
    private val markSetupDone: () -> Unit,
    private val dialogRequest: () -> D,
    private val log: (String) -> Unit = {},
) {
    suspend fun runAtStart(): SetupResult<D> {
        if (setupDone()) {
            log("start: setup_done is true, no attempt")
            return SetupResult.Skipped
        }
        return run()
    }

    suspend fun run(): SetupResult<D> {
        val result = takeRole()
        markSetupDone()
        log("setup_done set")
        return result
    }

    private suspend fun takeRole(): SetupResult<D> {
        if (roleHeld()) {
            log("role held, nothing to do")
            return SetupResult.AlreadyHeld
        }
        log("role not held, running the Root Helper command")
        val failure = when (val result = runRoot(COMMAND, RootLimits.HomeRole)) {
            is RootResult.Failure -> {
                log("helper failed: ${result.failure}")
                // A command that timed out can still run: no dialog when the role came anyway.
                if (roleHeld()) {
                    log("role held after the helper failure")
                    return SetupResult.TakenThroughHelper
                }
                SetupFailure.Helper(result.failure)
            }
            is RootResult.Output -> {
                log("helper exit code ${result.exitCode}, checking the role again")
                if (roleHeld()) {
                    log("role held after the helper")
                    return SetupResult.TakenThroughHelper
                }
                SetupFailure.NotGranted(result.exitCode)
            }
        }
        log("role not granted, asking for the system dialog")
        return SetupResult.NeedsDialog(failure, messageFor(failure), dialogRequest())
    }

    companion object {
        const val COMMAND = "cmd role add-role-holder android.app.role.HOME sh.cappyt.atrio"
    }
}
