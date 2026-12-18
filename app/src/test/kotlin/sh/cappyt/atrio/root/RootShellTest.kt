package sh.cappyt.atrio.root

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Rule
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class RootShellTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.shell(fake: FakeBinder) =
        RootShell(fake::call, StandardTestDispatcher(testScheduler), testTimeSource, folder.root)

    private fun failure(kind: RootFailure) = RootResult.Failure(kind)

    private fun lines(vararg lines: String, exitCode: Int = 0) = RootResult.Output(lines.toList(), exitCode)

    // Probe

    @Test
    fun probeReportsAvailableWhenIdIsRoot() = runTest {
        val fake = FakeBinder()
        assertTrue(shell(fake).probe())
        assertEquals(listOf(probeCommand), fake.commands)
        assertEquals(listOf("1"), fake.flags)
    }

    @Test
    fun probeAsksTheHelperOnlyOnce() = runTest {
        val fake = FakeBinder()
        val shell = shell(fake)
        assertTrue(shell.probe())
        assertTrue(shell.probe())
        assertEquals(1, fake.commands.size)
    }

    @Test
    fun probeReportsNotAvailableWhenTheServiceIsMissing() = runTest {
        val fake = FakeBinder(probe = { error("PServerBinder is not registered") })
        assertFalse(shell(fake).probe())
    }

    @Test
    fun aCommandFailsWithNotAvailableWhenTheServiceIsMissing() = runTest {
        val fake = FakeBinder(probe = { error("PServerBinder is not registered") })
        assertEquals(failure(RootFailure.NotAvailable), shell(fake).run("echo a", 2.seconds))
        assertEquals(listOf(probeCommand), fake.commands)
    }

    @Test
    fun probeReportsNotAvailableWhenIdIsNotRoot() = runTest {
        val fake = FakeBinder(probe = { output("2000") })
        assertFalse(shell(fake).probe())
    }

    @Test
    fun probeAsksAgainAfterAFailure() = runTest {
        val fake = FakeBinder(probe = { error("PServerBinder is not registered") })
        val shell = shell(fake)
        assertFalse(shell.probe())
        fake.probe = { output("0") }
        assertTrue(shell.probe())
        assertEquals(listOf(probeCommand, probeCommand), fake.commands)
    }

    @Test
    fun probeRunsBeforeTheFirstCommandOnly() = runTest {
        val fake = FakeBinder(handler = { output("x") })
        val shell = shell(fake)
        assertEquals(lines("x"), shell.run("echo x", 2.seconds))
        assertEquals(lines("x"), shell.run("echo y", 2.seconds))
        assertEquals(listOf(probeCommand, wrap("echo x"), wrap("echo y")), fake.commands)
    }

    @Test
    fun noCommandIsSentWhenTheProbeFails() = runTest {
        val fake = FakeBinder(probe = { output("2000") })
        assertEquals(failure(RootFailure.NotAvailable), shell(fake).run("echo a", 2.seconds))
        assertEquals(listOf(probeCommand), fake.commands)
    }

    @Test
    fun probeRunsAgainAfterABadReply() = runTest {
        val fake = FakeBinder(handler = { reply("") })
        val shell = shell(fake)
        assertEquals(failure(RootFailure.NotAvailable), shell.run("echo a", 2.seconds))
        fake.handler = { output("ok") }
        assertEquals(lines("ok"), shell.run("echo b", 2.seconds))
        assertEquals(listOf(probeCommand, wrap("echo a"), probeCommand, wrap("echo b")), fake.commands)
    }

    // Output

    @Test
    fun threeLinesComeBackInOrder() = runTest {
        val fake = FakeBinder(handler = { output("a", "b", "c") })
        assertEquals(lines("a", "b", "c"), shell(fake).run("printf 'a\\nb\\nc'", 2.seconds))
    }

    @Test
    fun exitCodeComesBack() = runTest {
        val fake = FakeBinder(handler = { output(exitCode = 3) })
        assertEquals(lines(exitCode = 3), shell(fake).run("(exit 3)", 2.seconds))
    }

    @Test
    fun aFailingCommandIsNotAFailureOfTheHelper() = runTest {
        val fake = FakeBinder(handler = { output("ls: gone: No such file or directory", exitCode = 1) })
        val shell = shell(fake)
        assertEquals(lines("ls: gone: No such file or directory", exitCode = 1), shell.run("ls gone", 2.seconds))
        shell.run("ls gone", 2.seconds)
        assertEquals(listOf(probeCommand, wrap("ls gone"), wrap("ls gone")), fake.commands)
    }

    @Test
    fun outputWithABarKeepsIt() = runTest {
        val fake = FakeBinder(handler = { output("a|b", "c") })
        assertEquals(lines("a|b", "c"), shell(fake).run("echo a", 2.seconds))
    }

    @Test
    fun outputWithNoLinesIsAnEmptyList() = runTest {
        val fake = FakeBinder(handler = { output() })
        assertEquals(lines(), shell(fake).run("echo -n", 2.seconds))
    }

    @Test
    fun aReplyWithNoBarIsNotAvailable() = runTest {
        val fake = FakeBinder(handler = { reply("a b c\n") })
        assertEquals(failure(RootFailure.NotAvailable), shell(fake).run("echo a", 2.seconds))
    }

    @Test
    fun anEmptyReplyIsNotAvailable() = runTest {
        val fake = FakeBinder(handler = { reply("") })
        assertEquals(failure(RootFailure.NotAvailable), shell(fake).run("echo a", 2.seconds))
    }

    @Test
    fun aNullReplyIsNotAvailable() = runTest {
        val fake = FakeBinder(handler = { null })
        assertEquals(failure(RootFailure.NotAvailable), shell(fake).run("echo a", 2.seconds))
    }

    @Test
    fun aBinderErrorIsNotAvailable() = runTest {
        val fake = FakeBinder(handler = { throw IllegalStateException("dead object") })
        assertEquals(failure(RootFailure.NotAvailable), shell(fake).run("echo a", 2.seconds))
    }

    @Test
    fun theCommandGoesToTheBinderWrappedWithFlagOne() = runTest {
        val fake = FakeBinder()
        shell(fake).run("echo a", 2.seconds)
        assertEquals(wrap("echo a"), fake.commands.last())
        assertEquals("1", fake.flags.last())
    }

    // A caller is cancelled

    @Test
    fun aCancelledCallerDoesNotBlockTheNextRequest() = runTest {
        val gate = CompletableDeferred<Unit>()
        val fake = FakeBinder(handler = { command ->
            if ("first" in command) gate.await()
            output("ok")
        })
        val shell = shell(fake)
        val first = launch { shell.run("echo first", 5.seconds) }
        runCurrent()
        val waiting = launch { shell.run("echo waiting", 5.seconds) }
        runCurrent()
        waiting.cancelAndJoin()
        first.cancelAndJoin()
        gate.complete(Unit)
        runCurrent()
        assertEquals(lines("ok"), shell.run("echo next", 2.seconds))
        assertEquals(listOf(probeCommand, wrap("echo first"), wrap("echo next")), fake.commands)
        assertEquals(1, fake.maxActive)
    }

    @Test
    fun aCallerCancelledBeforeItCallsRunSendsNothingAndLeavesNoSlot() = runTest {
        val fake = FakeBinder()
        val shell = shell(fake)
        launch {
            cancel()
            shell.run("echo cancelled", 2.seconds)
        }.join()
        assertEquals(emptyList(), fake.commands)
        assertEquals(lines(), shell.run("echo after", 2.seconds))
        assertEquals(0, currentTime)
    }

    // Output with a backslash

    @Test
    fun outputWithABackslashComesBackUnchanged() = runTest {
        val fake = FakeBinder(handler = { output("a\\b", "a\\\\b", "a\\nb") })
        assertEquals(lines("a\\b", "a\\\\b", "a\\nb"), shell(fake).run("printf '%s' 'a\\b'", 2.seconds))
    }

    // A blank command

    @Test
    fun aBlankCommandIsAProgrammingError() = runTest {
        val fake = FakeBinder()
        val shell = shell(fake)
        for (command in listOf("", " ", "\n\t ")) {
            assertFailsWith<IllegalArgumentException> { shell.run(command, 2.seconds) }
        }
        assertEquals(emptyList(), fake.commands)
    }

    // Command length

    @Test
    fun aWrappedCommandOneByteOverTheLimitGoesThroughAScriptFile() = runTest {
        var script = ""
        val fake = FakeBinder(handler = { script = File(it.split(" ")[2]).readText(); output("ok") })
        assertEquals(lines("ok"), shell(fake).run("a".repeat(181), 2.seconds))
        assertEquals(256, wrap("a".repeat(181)).encodeToByteArray().size)
        assertEquals(listOf(probeCommand), fake.commands.filter { !it.startsWith("sh ") })
        assertEquals("a".repeat(181), script)
    }

    @Test
    fun aWrappedCommandOfTheLimitRuns() = runTest {
        val fake = FakeBinder(handler = { output("ok") })
        assertEquals(lines("ok"), shell(fake).run("a".repeat(180), 2.seconds))
        assertEquals(255, fake.commands.last().encodeToByteArray().size)
    }

    // One command at a time

    @Test
    fun theSecondOfTwoRequestsStartsAfterTheFirstReturned() = runTest {
        val gate = CompletableDeferred<Unit>()
        val fake = FakeBinder(handler = { command ->
            if ("first" in command) {
                gate.await()
                output("1")
            } else {
                output("2")
            }
        })
        val shell = shell(fake)
        val first = async { shell.run("echo first", 5.seconds) }
        val second = async { shell.run("echo second", 5.seconds) }
        runCurrent()
        assertEquals(listOf(probeCommand, wrap("echo first")), fake.commands)
        gate.complete(Unit)
        assertEquals(lines("1"), first.await())
        assertEquals(lines("2"), second.await())
        assertEquals(listOf(probeCommand, wrap("echo first"), wrap("echo second")), fake.commands)
        assertEquals(1, fake.maxActive)
    }

    @Test
    fun aRequestBehindACallInsideItsLimitStillGetsItsResult() = runTest {
        val fake = FakeBinder(handler = { command ->
            if ("first" in command) delay(500.milliseconds)
            output(if ("first" in command) "1" else "2")
        })
        val shell = shell(fake)
        val first = async { shell.run("echo first", 2.seconds) }
        val second = async { shell.run("echo second", 2.seconds) }
        assertEquals(lines("1"), first.await())
        assertEquals(lines("2"), second.await())
        assertEquals(500, currentTime)
        assertEquals(1, fake.maxActive)
    }

    @Test
    fun aRequestWhoseWaitUsesItsLimitTimesOutAndSendsNothing() = runTest {
        val hang = CompletableDeferred<ByteArray?>()
        val fake = FakeBinder(handler = { command ->
            when {
                "first" in command -> hang.await()
                "third" in command -> output("3")
                else -> output("2")
            }
        })
        val shell = shell(fake)
        val first = async { shell.run("echo first", 5.seconds) }
        runCurrent()
        val second = async { shell.run("echo second", 1.seconds) }
        assertEquals(failure(RootFailure.Timeout), second.await())
        assertEquals(1000, currentTime)
        assertEquals(listOf(probeCommand, wrap("echo first")), fake.commands)

        val third = async { shell.run("echo third", 5.seconds) }
        advanceTimeBy(1.seconds)
        runCurrent()
        hang.complete(output("1"))
        assertEquals(lines("1"), first.await())
        assertEquals(lines("3"), third.await())
    }

    // Time limit

    @Test
    fun aHangingHelperGivesATimeoutAtTheLimit() = runTest {
        val fake = FakeBinder(handler = { CompletableDeferred<ByteArray?>().await() })
        assertEquals(failure(RootFailure.Timeout), shell(fake).run("echo a", 2.seconds))
        assertEquals(2000, currentTime)
    }

    @Test
    fun aCallThatPassesItsLimitMakesEveryRequestBusyUntilItReturns() = runTest {
        val hang = CompletableDeferred<ByteArray?>()
        val fake = FakeBinder(handler = { command -> if ("first" in command) hang.await() else output("next") })
        val shell = shell(fake)
        val first = async { shell.run("echo first", 2.seconds) }
        runCurrent()
        val waiting = async { shell.run("echo waiting", 10.seconds) }
        runCurrent()

        assertEquals(failure(RootFailure.Timeout), first.await())
        assertEquals(failure(RootFailure.Busy), waiting.await())
        assertEquals(2000, currentTime)

        val sent = fake.commands.toList()
        assertEquals(failure(RootFailure.Busy), shell.run("echo new", 2.seconds))
        assertFalse(shell.probe())
        assertEquals(2000, currentTime)
        assertEquals(sent, fake.commands)

        hang.complete(output("late"))
        runCurrent()
        assertEquals(lines("next"), shell.run("echo next", 2.seconds))
        assertEquals(sent + listOf(probeCommand, wrap("echo next")), fake.commands)
        assertEquals(1, fake.maxActive)
    }

    @Test
    fun theResultOfACallPastItsLimitIsDropped() = runTest {
        val hang = CompletableDeferred<ByteArray?>()
        val fake = FakeBinder(handler = { hang.await() })
        val shell = shell(fake)
        assertEquals(failure(RootFailure.Timeout), shell.run("echo first", 1.seconds))
        hang.complete(output("late"))
        runCurrent()
        fake.handler = { output("fresh") }
        assertEquals(lines("fresh"), shell.run("echo second", 1.seconds))
    }

    @Test
    fun aProbeThatPassesItsLimitSendsNoCommandWhenItReturns() = runTest {
        val hang = CompletableDeferred<ByteArray?>()
        val fake = FakeBinder(probe = { hang.await() })
        val shell = shell(fake)
        assertEquals(failure(RootFailure.Timeout), shell.run("echo first", 1.seconds))
        hang.complete(output("0"))
        runCurrent()
        assertEquals(listOf(probeCommand), fake.commands)
        fake.probe = { output("0") }
        assertEquals(lines(), shell.run("echo second", 1.seconds))
        assertEquals(listOf(probeCommand, probeCommand, wrap("echo second")), fake.commands)
    }
}
