package sh.cappyt.atrio.root

import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class RootFailure { NotAvailable, Busy, Timeout, TooLong }

sealed interface RootResult {
    data class Output(val lines: List<String>, val exitCode: Int) : RootResult
    data class Failure(val failure: RootFailure) : RootResult
}

object RootLimits {
    val Probe = 2.seconds
    val Reading = 2.seconds
    val HomeRole = 5.seconds
}

/**
 * Client of the Root Helper. One call is in flight at a time. A call that passes its time limit stays in
 * flight until the binder returns, and meanwhile every request fails with [RootFailure.Busy].
 *
 * The binder call blocks and cannot be cancelled, so each call and its time limit run in a scope that the
 * client owns: the caller gets its answer at the limit, and the call goes on without it. No caller can
 * cancel the scope, and a cancelled caller never keeps the slot. [context] sets the dispatcher, for tests.
 * A Job in [context] is replaced.
 */
class RootShell(
    private val binder: BinderCall = systemBinder(),
    context: CoroutineContext = Dispatchers.Default,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private class Call {
        @Volatile var stuck = false
        @Volatile var watchdog: Job? = null
        val changed = CompletableDeferred<Unit>()
    }

    private sealed interface Claim {
        class Taken(val call: Call, val remaining: Duration) : Claim
        data object Busy : Claim
        data object Expired : Claim
    }

    private val scope = CoroutineScope(context + SupervisorJob())
    private val lock = Any()
    private var current: Call? = null
    private var verified = false

    /** True when `id -u` reports 0. It asks the helper again only after a failure. */
    suspend fun probe(): Boolean = synchronized(lock) { verified } || request(null, RootLimits.Probe) is RootResult.Output

    /**
     * Runs [command] as root. [command] must not be blank.
     *
     * After [RootFailure.Timeout] the client does not know if the command ran: it can reach the helper just
     * after the caller got the timeout. No second command overlaps it.
     *
     * The wrapper joins the lines of the output with 0x1E. Empty lines at the end of the output are lost, and
     * a 0x1E byte in the output splits a line. A command with a shell syntax error gives
     * [RootFailure.NotAvailable].
     */
    suspend fun run(command: String, limit: Duration): RootResult {
        require(command.isNotBlank()) { "The command is blank" }
        val wrapped = wrap(command)
        if (!fitsTheHelper(wrapped)) return RootResult.Failure(RootFailure.TooLong)
        return request(wrapped, limit)
    }

    /** [wrapped] is null for the probe alone. */
    private suspend fun request(wrapped: String?, limit: Duration): RootResult {
        val claimed = claim(clock.markNow(), limit)
        val taken = when (claimed) {
            Claim.Busy -> return RootResult.Failure(RootFailure.Busy)
            Claim.Expired -> return RootResult.Failure(RootFailure.Timeout)
            is Claim.Taken -> claimed
        }
        val call = taken.call
        val outcome = CompletableDeferred<RootResult>()
        call.watchdog = scope.launch {
            delay(taken.remaining)
            if (expire(call)) outcome.complete(RootResult.Failure(RootFailure.Timeout))
        }
        // The release is in a coroutine of the owned scope, not in the caller: the caller can be cancelled
        // at outcome.await() and the slot still comes back.
        scope.launch {
            val result = try {
                exchange(call, wrapped)
            } finally {
                release(call)
            }
            outcome.complete(result)
        }
        return outcome.await()
    }

    /** No suspension point sits between the take of the slot and the launch in [request]. */
    private suspend fun claim(start: TimeMark, limit: Duration): Claim {
        while (true) {
            currentCoroutineContext().ensureActive()
            val left = limit - start.elapsedNow()
            if (left <= Duration.ZERO) return Claim.Expired
            val blocking = synchronized(lock) {
                val held = current
                when {
                    held == null -> return Claim.Taken(Call().also { current = it }, left)
                    held.stuck -> return Claim.Busy
                    else -> held
                }
            }
            withTimeoutOrNull(left) { blocking.changed.await() }
        }
    }

    /** The probe runs first when the helper is not verified, in the same call as the command. */
    private suspend fun exchange(call: Call, wrapped: String?): RootResult {
        if (!synchronized(lock) { verified }) {
            val probe = send(wrap(PROBE_COMMAND))
            if (probe == null || probe.exitCode != 0 || probe.lines != listOf("0")) return unavailable()
            if (call.stuck) return RootResult.Failure(RootFailure.Timeout)
            synchronized(lock) { verified = true }
        }
        if (wrapped == null) return RootResult.Output(emptyList(), 0)
        if (call.stuck) return RootResult.Failure(RootFailure.Timeout)
        return send(wrapped) ?: unavailable()
    }

    /** Null when the binder call throws or the reply is not in the format of [wrap]. */
    private suspend fun send(wrapped: String): RootResult.Output? {
        val bytes = try {
            binder(wrapped, FLAG)
        } catch (e: Exception) {
            // Also a CancellationException: the scope is never cancelled, so it comes from the binder.
            return null
        }
        return parseReply(bytes)
    }

    private fun unavailable(): RootResult {
        synchronized(lock) { verified = false }
        return RootResult.Failure(RootFailure.NotAvailable)
    }

    /** Marks a call past its time limit. False when the call already returned. */
    private fun expire(call: Call): Boolean {
        val expired = synchronized(lock) {
            (current === call).also {
                if (it) {
                    call.stuck = true
                    verified = false
                }
            }
        }
        if (expired) call.changed.complete(Unit)
        return expired
    }

    private fun release(call: Call) {
        synchronized(lock) { if (current === call) current = null }
        call.watchdog?.cancel()
        call.changed.complete(Unit)
    }

    private companion object {
        const val PROBE_COMMAND = "id -u"
        const val FLAG = "1"
    }
}
