package sh.cappyt.atrio.root

import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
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

enum class RootFailure { NotAvailable, Busy, Timeout }

sealed interface RootResult {
    data class Output(val lines: List<String>, val exitCode: Int) : RootResult
    data class Failure(val failure: RootFailure) : RootResult
}

object RootLimits {
    val Probe = 2.seconds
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
 *
 * A command that does not fit in 255 bytes runs from a script file in [folder]. The client deletes each file in
 * [folder] when it is built: a process that died left them. A script file name starts with [token], which is
 * different for each process: the watchdog of a dead process can end its own file name only, never a run of this one.
 */
class RootShell(
    private val binder: BinderCall = systemBinder(),
    context: CoroutineContext = Dispatchers.Default,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val folder: File = RootFolders.Functions,
    private val token: String = newToken(),
) {
    /** What a call sends after the probe. */
    private sealed interface Work {
        data object Probe : Work
        class Inline(val wrapped: String) : Work
        class Script(val command: String, val seconds: Long) : Work
    }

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
    private val fileNumber = AtomicInteger()

    init {
        folder.listFiles()?.forEach { it.delete() }
    }

    /** True when `id -u` reports 0. It asks the helper again only after a failure. */
    suspend fun probe(): Boolean = synchronized(lock) { verified } || request(Work.Probe, RootLimits.Probe) is RootResult.Output

    /**
     * Runs [command] as root. [command] must not be blank.
     *
     * After [RootFailure.Timeout] the client does not know if the command ran: it can reach the helper just
     * after the caller got the timeout. No second command overlaps it.
     *
     * The wrapper joins the lines of the output with 0x1E. Empty lines at the end of the output are lost, and
     * a 0x1E byte in the output splits a line. A command with a shell syntax error gives
     * [RootFailure.NotAvailable]. A command whose wrapped form is longer than 255 bytes goes to [runScript].
     */
    suspend fun run(command: String, limit: Duration): RootResult {
        require(command.isNotBlank()) { "The command is blank" }
        val wrapped = wrap(command)
        if (!fitsTheHelper(wrapped)) return runScript(command, limit)
        return request(Work.Inline(wrapped), limit)
    }

    /**
     * Runs [command] as root from a script file. The device ends the command and its children after [limit],
     * rounded up to whole seconds, and the caller gets [RootFailure.Timeout]. The caller gets the same failure
     * 2 s later when the call does not return. Only the last 4000 bytes of the output come back.
     * A folder path that makes the command longer than 255 bytes gives [RootFailure.NotAvailable]: nothing is sent.
     */
    suspend fun runScript(command: String, limit: Duration): RootResult {
        require(command.isNotBlank()) { "The command is blank" }
        if (limit <= Duration.ZERO) return RootResult.Failure(RootFailure.Timeout)
        val seconds = (limit.inWholeNanoseconds + 999_999_999L) / 1_000_000_000L
        return request(Work.Script(command, seconds), seconds.seconds + SCRIPT_MARGIN)
    }

    private suspend fun request(work: Work, limit: Duration): RootResult {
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
                exchange(call, work)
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
    private suspend fun exchange(call: Call, work: Work): RootResult {
        if (!synchronized(lock) { verified }) {
            val probe = send(wrap(PROBE_COMMAND))
            if (probe == null || probe.exitCode != 0 || probe.lines != listOf("0")) return unavailable()
            if (call.stuck) return RootResult.Failure(RootFailure.Timeout)
            synchronized(lock) { verified = true }
        }
        if (work !is Work.Probe && call.stuck) return RootResult.Failure(RootFailure.Timeout)
        return when (work) {
            Work.Probe -> RootResult.Output(emptyList(), 0)
            is Work.Inline -> send(work.wrapped) ?: unavailable()
            is Work.Script -> sendScript(work)
        }
    }

    /** Null when the binder call throws or the reply is not in the format of [wrap]. */
    private suspend fun send(wrapped: String): RootResult.Output? = parseReply(transact(wrapped))

    private suspend fun transact(command: String): ByteArray? =
        try {
            binder(command, FLAG)
        } catch (e: Exception) {
            // Also a CancellationException: the scope is never cancelled, so it comes from the binder.
            null
        }

    /** The client deletes the files when the call returns, also when the caller left. */
    private suspend fun sendScript(work: Work.Script): RootResult {
        val script = File(folder, "$token-${fileNumber.incrementAndGet()}.sh")
        val limitScript = File(folder, LIMIT_SCRIPT_NAME)
        try {
            try {
                folder.mkdirs()
                if (!limitScript.exists()) limitScript.writeText(LIMIT_SCRIPT)
                script.writeText(work.command)
            } catch (e: IOException) {
                return unavailable()
            }
            // The folder is in the command once: the script, its output file and its end file are relative.
            val command = "cd ${folder.path} && sh $LIMIT_SCRIPT_NAME ${script.name} ${work.seconds}"
            if (!fitsTheHelper(command)) return unavailable()
            val reply = transact(command)
            return parseScriptReply(reply) ?: unavailable()
        } finally {
            script.delete()
            File(script.path + ".out").delete()
            File(script.path + ".end").delete()
        }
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
        val SCRIPT_MARGIN = 2.seconds

        /** Seven characters at most: the command with the folder of the device stays far under 255 bytes. */
        fun newToken(): String = Random.nextInt().toUInt().toString(36)
    }
}
