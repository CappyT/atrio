package sh.cappyt.atrio.root

import android.os.DeadObjectException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The name in a wrapped `echo <name>` command. */
private fun echoed(wrapped: String): String = wrapped.substringAfter("{\necho ").substringBefore("\n}")

/** A binder for virtual time: records what the helper receives and when, and counts the calls in flight. */
private class Helper(private val scheduler: TestCoroutineScheduler) {
    val received = mutableListOf<String>()
    val receivedAt = mutableListOf<Long>()
    var active = 0
    var maxActive = 0
    var probe: suspend () -> ByteArray? = { output("0") }
    var handler: suspend (String) -> ByteArray? = { output(echoed(it)) }

    val binder: BinderCall = { command, _ ->
        received += command
        receivedAt += scheduler.currentTime
        active++
        maxActive = maxOf(maxActive, active)
        try {
            if (command == probeCommand) probe() else handler(command)
        } finally {
            active--
        }
    }

    fun commands(): List<String> = received.filter { it != probeCommand }.map(::echoed)
}

@OptIn(ExperimentalCoroutinesApi::class)
class RootShellReviewTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.shell(helper: Helper) =
        RootShell(helper.binder, StandardTestDispatcher(testScheduler), testTimeSource, folder.root)

    private fun failure(kind: RootFailure) = RootResult.Failure(kind)

    private fun lines(vararg lines: String, exitCode: Int = 0) = RootResult.Output(lines.toList(), exitCode)

    // A caller that is cancelled

    @Test
    fun aCallerThatIsCancelledWhenItCallsRunLeaksNoSlot() = runTest {
        val helper = Helper(testScheduler)
        val shell = shell(helper)
        launch {
            cancel()
            shell.run("echo cancelled", 2.seconds)
        }.join()
        val start = currentTime
        assertEquals(lines("after"), shell.run("echo after", 2.seconds), "the slot of the cancelled caller is leaked")
        assertEquals(start, currentTime)
    }

    @Test
    fun aCallerThatIsCancelledWhenItCallsProbeLeaksNoSlot() = runTest {
        val helper = Helper(testScheduler)
        val shell = shell(helper)
        launch {
            cancel()
            shell.probe()
        }.join()
        assertTrue(shell.probe(), "the slot of the cancelled caller is leaked")
    }

    /** Shows how far the leak of finding 1 goes: every later request waits its whole limit, forever. */
    @Test
    fun theClientWorksAgainAfterACancelledCaller() = runTest {
        val helper = Helper(testScheduler)
        val shell = shell(helper)
        launch {
            cancel()
            shell.run("echo cancelled", 2.seconds)
        }.join()
        val results = List(5) { shell.run("echo after$it", 2.seconds) }
        assertEquals(List(5) { lines("after$it") }, results)
        assertTrue(shell.probe())
    }

    @Test
    fun aCallerCancelledWhileItWaitsForTheSlotLeaksNothingAndSendsNothing() = runTest {
        val gate = CompletableDeferred<Unit>()
        val helper = Helper(testScheduler)
        helper.handler = { if ("first" in it) gate.await(); output(echoed(it)) }
        val shell = shell(helper)
        val first = async { shell.run("echo first", 5.seconds) }
        runCurrent()
        val waiting = launch { shell.run("echo waiting", 5.seconds) }
        runCurrent()
        waiting.cancelAndJoin()
        gate.complete(Unit)
        assertEquals(lines("first"), first.await())
        assertEquals(lines("third"), shell.run("echo third", 5.seconds))
        assertEquals(listOf("first", "third"), helper.commands())
        assertEquals(1, helper.maxActive)
    }

    @Test
    fun aCallerCancelledAtTheInstantTheSlotFreesLeaksNothing() = runTest {
        for (cancelFirst in listOf(false, true)) {
            val helper = Helper(testScheduler)
            val shell = shell(helper)
            assertTrue(shell.probe())
            lateinit var waiting: kotlinx.coroutines.Job
            // Same-instant events run in the order they were scheduled.
            if (cancelFirst) launch { delay(100.milliseconds); waiting.cancel() }
            helper.handler = { if ("first" in it) delay(100.milliseconds); output(echoed(it)) }
            val first = async { shell.run("echo first", 5.seconds) }
            runCurrent()
            waiting = launch { shell.run("echo waiting", 5.seconds) }
            if (!cancelFirst) launch { delay(100.milliseconds); waiting.cancel() }
            runCurrent()
            assertEquals(lines("first"), first.await())
            waiting.join()
            assertEquals(lines("next"), shell.run("echo next", 1.seconds), "cancelFirst=$cancelFirst")
            assertEquals(1, helper.maxActive)
        }
    }

    @Test
    fun aCallerCancelledDuringTheProbeLeaksNoSlot() = runTest {
        val probeGate = CompletableDeferred<Unit>()
        val helper = Helper(testScheduler)
        helper.probe = { probeGate.await(); output("0") }
        val shell = shell(helper)
        val caller = launch { shell.run("echo cancelled", 5.seconds) }
        runCurrent()
        caller.cancelAndJoin()
        probeGate.complete(Unit)
        runCurrent()
        val start = currentTime
        assertEquals(lines("after"), shell.run("echo after", 5.seconds))
        assertEquals(start, currentTime)
        assertEquals(1, helper.maxActive)
    }

    @Test
    fun aCallerCancelledDuringTheCommandLeavesTheCallInFlightUntilItReturns() = runTest {
        val gate = CompletableDeferred<ByteArray?>()
        val helper = Helper(testScheduler)
        helper.handler = { if ("first" in it) gate.await() else output(echoed(it)) }
        val shell = shell(helper)
        val caller = launch { shell.run("echo first", 1.seconds) }
        runCurrent()
        caller.cancelAndJoin()
        // The call of the cancelled caller is still in flight: a request waits, then gets busy at its limit.
        val waiting = async { shell.run("echo waiting", 5.seconds) }
        assertEquals(failure(RootFailure.Busy), waiting.await())
        assertEquals(1000, currentTime)
        gate.complete(output("late"))
        runCurrent()
        assertEquals(lines("next"), shell.run("echo next", 1.seconds))
        assertEquals(listOf("first", "next"), helper.commands())
        assertEquals(1, helper.maxActive)
    }

    // A cancelled or failed scope, and a binder that ends by cancellation

    @Test
    fun aCancelledJobInTheContextDoesNotStopTheClient() = runTest {
        val dead = Job().also { it.cancel() }
        val io = StandardTestDispatcher(testScheduler, "io")
        val hang = CompletableDeferred<ByteArray?>()
        val helper = Helper(testScheduler)
        // As in systemBinder: the transaction runs on another dispatcher and cannot be cancelled.
        helper.handler = { withContext(io) { withContext(NonCancellable) { hang.await() } } }
        val shell = RootShell(helper.binder, StandardTestDispatcher(testScheduler) + dead, testTimeSource)
        val result = withTimeoutOrNull(60.seconds) { shell.run("echo a", 2.seconds) }
        assertEquals(failure(RootFailure.Timeout), result)
        assertEquals(2000, currentTime)
        hang.complete(output("a"))
        runCurrent()
        helper.handler = { output(echoed(it)) }
        assertEquals(lines("b"), shell.run("echo b", 2.seconds))
    }

    @Test
    fun aCallerCancelledDuringACallThatPassesItsLimitLeavesTheClientBusyThenWorking() = runTest {
        val io = StandardTestDispatcher(testScheduler, "io")
        val hang = CompletableDeferred<ByteArray?>()
        val helper = Helper(testScheduler)
        helper.handler = { if ("first" in it) withContext(io) { withContext(NonCancellable) { hang.await() } } else output(echoed(it)) }
        val shell = shell(helper)
        val caller = launch { shell.run("echo first", 1.seconds) }
        advanceTimeBy(500.milliseconds)
        caller.cancelAndJoin()
        val waiting = async { shell.run("echo waiting", 5.seconds) }
        assertEquals(failure(RootFailure.Busy), waiting.await())
        assertEquals(1000, currentTime)
        hang.complete(output("late"))
        runCurrent()
        assertEquals(lines("next"), shell.run("echo next", 1.seconds))
        assertEquals(1, helper.maxActive)
    }

    @Test
    fun aBinderThatThrowsACancellationExceptionStillAnswersTheCaller() = runTest {
        val errors: List<suspend (String) -> ByteArray?> = listOf(
            { throw java.util.concurrent.CancellationException("future cancelled") },
            { throw kotlinx.coroutines.CancellationException("coroutine cancelled") },
        )
        for (error in errors) {
            val helper = Helper(testScheduler)
            helper.handler = error
            val shell = shell(helper)
            val start = currentTime
            assertEquals(failure(RootFailure.NotAvailable), shell.run("echo a", 2.seconds))
            assertEquals(start, currentTime)
            helper.handler = { output(echoed(it)) }
            assertEquals(lines("b"), shell.run("echo b", 2.seconds))
        }
    }

    // The binder

    @Test
    fun aBinderThatReturnsNullThrowsOrIsDeadGivesNotAvailableAndTheNextCallProbesAgain() = runTest {
        val dead = runCatching { DeadObjectException("dead") }.getOrNull()
        assumeTrue("android.os.DeadObjectException cannot be built in a JVM test", dead != null)
        val errors: List<suspend (String) -> ByteArray?> = listOf(
            { null },
            { throw IllegalStateException("x") },
            { throw dead!! },
            { throw SecurityException("x") },
        )
        for (error in errors) {
            val helper = Helper(testScheduler)
            helper.handler = error
            val shell = shell(helper)
            assertEquals(failure(RootFailure.NotAvailable), shell.run("echo a", 2.seconds))
            helper.handler = { output(echoed(it)) }
            assertEquals(lines("b"), shell.run("echo b", 2.seconds))
            assertEquals(listOf(probeCommand, wrap("echo a"), probeCommand, wrap("echo b")), helper.received)
        }
    }

    @Test
    fun aProbeThatThrowsADeadObjectGivesNotAvailable() = runTest {
        val dead = runCatching { DeadObjectException("dead") }.getOrNull()
        assumeTrue(dead != null)
        val helper = Helper(testScheduler)
        helper.probe = { throw dead!! }
        val shell = shell(helper)
        assertFalse(shell.probe())
        assertEquals(failure(RootFailure.NotAvailable), shell.run("echo a", 2.seconds))
        assertEquals(listOf(probeCommand, probeCommand), helper.received)
    }

    /** The JVM has no android.os.ServiceManager: this is the firmware with no Root Helper, through the real binder. */
    @Test
    fun theSystemBinderWithNoServiceManagerIsNotAvailableAndDoesNotCrash() = runTest {
        val shell = RootShell(systemBinder(StandardTestDispatcher(testScheduler)), StandardTestDispatcher(testScheduler), testTimeSource)
        assertFalse(shell.probe())
        assertEquals(failure(RootFailure.NotAvailable), shell.run("echo a", 2.seconds))
        assertFalse(shell.probe())
    }

    // Many requests and the slot

    @Test
    fun manyRequestsAtOnceRunOneAtATimeAndEachGetsItsOwnOutput() = runTest {
        val helper = Helper(testScheduler)
        helper.handler = { delay(10.milliseconds); output(echoed(it)) }
        val shell = shell(helper)
        val results = List(100) { i -> async { shell.run("echo n$i", 60.seconds) } }.awaitAll()
        assertEquals(List(100) { lines("n$it") }, results)
        assertEquals(List(100) { "n$it" }.sorted(), helper.commands().sorted())
        assertEquals(1, helper.received.count { it == probeCommand })
        assertEquals(1, helper.maxActive)
        assertEquals(1000, currentTime)
    }

    @Test
    fun everyWaiterIsBusyWhenTheCallInFlightPassesItsLimitAndTheHelperGetsNothingMore() = runTest {
        val hang = CompletableDeferred<ByteArray?>()
        val helper = Helper(testScheduler)
        helper.handler = { if ("first" in it) hang.await() else output(echoed(it)) }
        val shell = shell(helper)
        val first = async { shell.run("echo first", 1.seconds) }
        runCurrent()
        val shortWaiters = List(20) { i -> async { shell.run("echo short$i", 500.milliseconds) } }
        val longWaiters = List(50) { i -> async { shell.run("echo long$i", 10.seconds) } }
        advanceTimeBy(501.milliseconds)
        assertTrue(shortWaiters.all { it.isCompleted })
        assertEquals(List(20) { failure(RootFailure.Timeout) }, shortWaiters.awaitAll())
        assertEquals(failure(RootFailure.Timeout), first.await())
        assertEquals(1000, currentTime)
        assertEquals(List(50) { failure(RootFailure.Busy) }, longWaiters.awaitAll())
        assertEquals(List(5) { false }, List(5) { shell.probe() })
        assertEquals(1000, currentTime)
        assertEquals(listOf("first"), helper.commands())

        assertEquals(failure(RootFailure.Busy), shell.run("a".repeat(181), 1.seconds))
        hang.complete(output("late"))
        runCurrent()
        assertEquals(lines("next"), shell.run("echo next", 1.seconds))
        assertEquals(listOf(probeCommand, wrap("echo first"), probeCommand, wrap("echo next")), helper.received)
        assertEquals(1, helper.maxActive)
    }

    @Test
    fun theWaitCountsAgainstTheLimitAlsoWhileTheCommandRuns() = runTest {
        val helper = Helper(testScheduler)
        helper.handler = { delay(if ("first" in it) 1500.milliseconds else 1000.milliseconds); output(echoed(it)) }
        val shell = shell(helper)
        val first = async { shell.run("echo first", 5.seconds) }
        runCurrent()
        val second = async { shell.run("echo second", 2.seconds) }
        assertEquals(failure(RootFailure.Timeout), second.await())
        assertEquals(2000, currentTime)
        assertEquals(lines("first"), first.await())
        assertEquals(listOf("first", "second"), helper.commands())
    }

    @Test
    fun aWaiterWhoseLimitEndsAsTheSlotFreesGetsATimeoutAndSendsNothing() = runTest {
        for (waiterFirst in listOf(true, false)) {
            val helper = Helper(testScheduler)
            helper.handler = { if ("first" in it) delay(1000.milliseconds); output(echoed(it)) }
            val shell = shell(helper)
            assertTrue(shell.probe())
            val t0 = currentTime
            val waiter: kotlinx.coroutines.Deferred<RootResult>
            val first: kotlinx.coroutines.Deferred<RootResult>
            if (waiterFirst) {
                first = async { shell.run("echo first", 5.seconds) }
                waiter = async { shell.run("echo waiter", 1.seconds) }
                runCurrent()
            } else {
                first = async { shell.run("echo first", 5.seconds) }
                runCurrent()
                waiter = async { shell.run("echo waiter", 1.seconds) }
                runCurrent()
            }
            assertEquals(failure(RootFailure.Timeout), waiter.await(), "waiterFirst=$waiterFirst")
            assertEquals(lines("first"), first.await())
            assertEquals(t0 + 1000, currentTime)
            assertEquals(lines("next"), shell.run("echo next", 1.seconds))
            assertEquals(listOf("first", "next"), helper.commands())
        }
    }

    @Test
    fun aCommandThatReturnsAtItsLimitGivesATimeoutAndTheNextCallProbesAgain() = runTest {
        val helper = Helper(testScheduler)
        helper.handler = { if ("first" in it) delay(1000.milliseconds); output(echoed(it)) }
        val shell = shell(helper)
        assertTrue(shell.probe())
        assertEquals(failure(RootFailure.Timeout), shell.run("echo first", 1.seconds))
        assertEquals(lines("next"), shell.run("echo next", 1.seconds))
        assertEquals(listOf(probeCommand, wrap("echo first"), probeCommand, wrap("echo next")), helper.received)
    }

    // What the helper receives

    /**
     * systemBinder hops to Dispatchers.IO before its transaction. Here the hop takes 10 ms. The check of the
     * timed-out call and the send are not atomic: the command reaches the helper after its caller got the
     * timeout. The client does not know if the command ran, and no other command overlaps it.
     */
    @Test
    fun aCommandCanReachTheHelperJustAfterItsCallerGotATimeoutAndNoOtherCommandOverlapsIt() = runTest {
        val transacted = mutableListOf<Pair<String, Long>>()
        var active = 0
        var maxActive = 0
        val binder: BinderCall = { command, _ ->
            delay(10.milliseconds)
            transacted += command to currentTime
            active++
            maxActive = maxOf(maxActive, active)
            try {
                if (command == probeCommand) {
                    delay(1985.milliseconds)
                    output("0")
                } else {
                    delay(100.milliseconds)
                    output("first")
                }
            } finally {
                active--
            }
        }
        val shell = RootShell(binder, StandardTestDispatcher(testScheduler), testTimeSource)
        assertEquals(failure(RootFailure.Timeout), shell.run("echo first", 2.seconds))
        val timeoutAt = currentTime
        advanceTimeBy(5.milliseconds)
        assertEquals(failure(RootFailure.Busy), shell.run("echo second", 1.seconds))
        advanceTimeBy(1.seconds)
        assertEquals(listOf("first"), transacted.filter { it.second > timeoutAt }.map { echoed(it.first) })
        assertEquals(1, maxActive)
        assertEquals(1, transacted.count { it.first != probeCommand })
    }

    @Test
    fun noCommandOver255BytesInUtf8ReachesTheHelperForAnyText() = runTest {
        val alphabet = listOf("a", " ", "è", "€", "😀", "\u0000", "'", "\"", "\\", "\n", "|", "#", "}", "$", "\u001e")
        val random = Random(7)
        val helper = Helper(testScheduler)
        val scripts = mutableListOf<String>()
        helper.handler = {
            if (it.startsWith("sh ")) scripts += java.io.File(it.split(" ")[2]).readText()
            output("ok")
        }
        val shell = shell(helper)
        var inline = 0
        var script = 0
        repeat(3000) {
            val command = buildString { repeat(random.nextInt(0, 160)) { append(alphabet.random(random)) } }
            if (command.isBlank()) return@repeat
            val result = shell.run(command, 2.seconds)
            assertEquals(lines("ok"), result)
            val bytes = wrap(command).toByteArray(Charsets.UTF_8).size
            if (bytes > MAX_COMMAND_BYTES) {
                script++
                assertTrue(helper.received.last().startsWith("sh "))
                assertEquals(command, scripts.last())
            } else {
                inline++
                assertEquals(wrap(command), helper.received.last())
            }
        }
        assertTrue(inline > 100 && script > 100, "inline=$inline script=$script")
        assertEquals(script, scripts.size)
        val encoder = Charsets.UTF_8.newEncoder()
        assertTrue(helper.received.all { encoder.encode(java.nio.CharBuffer.wrap(it)).remaining() <= MAX_COMMAND_BYTES })
    }

    @Test
    fun aLongCommandWaitsForTheCallInFlightLikeAnyOther() = runTest {
        val gate = CompletableDeferred<Unit>()
        val helper = Helper(testScheduler)
        helper.handler = { gate.await(); output("x") }
        val shell = shell(helper)
        val first = async { shell.run("echo first", 5.seconds) }
        runCurrent()
        val long = async { shell.run("echo " + "😀".repeat(46), 5.seconds) }
        runCurrent()
        assertFalse(long.isCompleted)
        assertEquals(listOf("first"), helper.commands())
        gate.complete(Unit)
        first.await()
        assertEquals(lines("x"), long.await())
        assertEquals(0, currentTime)
        assertEquals(1, helper.maxActive)
    }

    // Real threads

    private class ThreadHelper(val sleep: (String) -> Long) {
        val active = AtomicInteger()
        val maxActive = AtomicInteger()
        val sentAt = ConcurrentHashMap<String, Long>()
        val received = ConcurrentLinkedQueue<String>()

        /** Like systemBinder: the blocking transaction runs on Dispatchers.IO. */
        val binder: BinderCall = { command, _ ->
            withContext(Dispatchers.IO) {
                val now = active.incrementAndGet()
                maxActive.accumulateAndGet(now, ::maxOf)
                try {
                    received += command
                    sentAt[command] = System.nanoTime()
                    val nanos = sleep(command)
                    if (nanos > 0) LockSupport.parkNanos(nanos)
                    if (command == probeCommand) output("0") else output(echoed(command))
                } finally {
                    active.decrementAndGet()
                }
            }
        }
    }

    private suspend fun awaitIdle(helper: ThreadHelper) {
        withTimeout(5.seconds) { while (helper.active.get() > 0) delay(1) }
        delay(20)
    }

    @Test
    fun manyRequestsFromManyThreadsNeverOverlapAndEachReturnsByItsLimit() = runBlocking {
        val random = Random(11)
        val sleeps = ConcurrentHashMap<String, Long>()
        val helper = ThreadHelper { sleeps[it] ?: 0L }
        val shell = RootShell(helper.binder)
        val overshoot = ConcurrentLinkedQueue<Duration>()
        val results = withTimeout(60.seconds) {
            List(600) { i ->
                val limit = random.nextInt(5, 100).milliseconds
                sleeps[wrap("echo n$i")] = random.nextLong(0, 1_000_000)
                async(Dispatchers.Default) {
                    val start = TimeSource.Monotonic.markNow()
                    val result = shell.run("echo n$i", limit)
                    overshoot += start.elapsedNow() - limit
                    i to result
                }
            }.awaitAll()
        }
        for ((i, result) in results) {
            if (result is RootResult.Output) assertEquals(listOf("n$i"), result.lines)
        }
        val counts = results.groupingBy { (_, r) -> if (r is RootResult.Failure) r.failure.name else "Output" }.eachCount()
        println("review stress: $counts, max overshoot ${overshoot.max()}")
        assertEquals(1, helper.maxActive.get())
        assertTrue(overshoot.max() < 200.milliseconds, "max overshoot ${overshoot.max()}")
        awaitIdle(helper)
        assertEquals(RootResult.Output(listOf("final"), 0), shell.run("echo final", 2.seconds))
    }

    @Test
    fun manyCallersCancelledAtRandomFromManyThreadsLeaveTheClientWorking() = runBlocking {
        val random = Random(13)
        val helper = ThreadHelper { java.util.concurrent.ThreadLocalRandom.current().nextLong(0, 200_000) }
        val shell = RootShell(helper.binder)
        withTimeout(60.seconds) {
            List(300) { i ->
                val cancelAfter = random.nextLong(0, 200_000)
                val job = launch(Dispatchers.Default) {
                    // The caller does 100 us of work, as when it builds its command, then calls run.
                    val until = System.nanoTime() + 100_000
                    while (System.nanoTime() < until) Thread.onSpinWait()
                    shell.run("echo n$i", 50.milliseconds)
                }
                launch(Dispatchers.Default) {
                    LockSupport.parkNanos(cancelAfter)
                    job.cancel()
                }
            }
        }
        awaitIdle(helper)
        assertEquals(1, helper.maxActive.get())
        assertEquals(RootResult.Output(listOf("final"), 0), shell.run("echo final", 2.seconds))
    }

    /**
     * The probe ends near the limit; the command then hops to Dispatchers.IO as in systemBinder. A command can
     * reach the helper after its caller got the timeout: that is accepted. No second command overlaps it.
     */
    @Test
    fun aCommandThatReachesTheHelperAfterItsCallerGotATimeoutOverlapsNoOtherCommand() = runBlocking {
        val random = Random(17)
        var late = 0
        var timeouts = 0
        repeat(400) { i ->
            val probeNanos = random.nextLong(4_000_000, 7_000_000)
            val helper = ThreadHelper { if (it == probeCommand) probeNanos else 0L }
            val shell = RootShell(helper.binder)
            val result = shell.run("echo n$i", 5.milliseconds)
            val gotAt = System.nanoTime()
            shell.run("echo second$i", 50.milliseconds)
            awaitIdle(helper)
            assertEquals(1, helper.maxActive.get())
            if (result == RootResult.Failure(RootFailure.Timeout)) {
                timeouts++
                val sent = helper.sentAt[wrap("echo n$i")]
                if (sent != null && sent > gotAt) late++
            }
        }
        println("review probe race: $timeouts timeouts, $late commands sent after the caller had its timeout")
    }
}
