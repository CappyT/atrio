package sh.cappyt.atrio.root

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
 * The binder call blocks and cannot be cancelled, so each call and its time limit run in [scope]: the
 * caller gets its answer at the limit, and the call goes on without it.
 */
class RootShell(
    private val binder: BinderCall = systemBinder(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private class Call {
        @Volatile var stuck = false
        @Volatile var watchdog: Job? = null
        val changed = CompletableDeferred<Unit>()
    }

    private sealed interface Claim {
        class Taken(val call: Call) : Claim
        data object Busy : Claim
    }

    private val lock = Any()
    private var current: Call? = null
    private var verified = false

    /** True when `id -u` reports 0. It asks the helper again only after a failure. */
    suspend fun probe(): Boolean = synchronized(lock) { verified } || request(null, RootLimits.Probe) is RootResult.Output

    suspend fun run(command: String, limit: Duration): RootResult {
        val wrapped = wrap(command)
        if (!fitsTheHelper(wrapped)) return RootResult.Failure(RootFailure.TooLong)
        return request(wrapped, limit)
    }

    /** [wrapped] is null for the probe alone. */
    private suspend fun request(wrapped: String?, limit: Duration): RootResult {
        val start = clock.markNow()
        // The slot goes into a variable: a timeout that fires as claim() returns must not leak a taken slot.
        var claimed: Claim? = null
        withTimeoutOrNull(limit) { claimed = claim() }
        val call = when (val claim = claimed) {
            null -> return RootResult.Failure(RootFailure.Timeout)
            Claim.Busy -> return RootResult.Failure(RootFailure.Busy)
            is Claim.Taken -> claim.call
        }
        val remaining = limit - start.elapsedNow()
        if (remaining <= Duration.ZERO) {
            release(call)
            return RootResult.Failure(RootFailure.Timeout)
        }
        val outcome = CompletableDeferred<RootResult>()
        call.watchdog = scope.launch {
            delay(remaining)
            if (expire(call)) outcome.complete(RootResult.Failure(RootFailure.Timeout))
        }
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

    private suspend fun claim(): Claim {
        while (true) {
            val blocking = synchronized(lock) {
                val held = current
                when {
                    held == null -> return Claim.Taken(Call().also { current = it })
                    held.stuck -> return Claim.Busy
                    else -> held
                }
            }
            blocking.changed.await()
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
