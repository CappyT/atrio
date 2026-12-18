package sh.cappyt.atrio.root

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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
class RootShellScriptTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.shell(fake: FakeBinder) =
        RootShell(fake::call, StandardTestDispatcher(testScheduler), testTimeSource, tmp.root)

    private fun lines(vararg lines: String, exitCode: Int = 0) = RootResult.Output(lines.toList(), exitCode)

    private fun scriptCommands(fake: FakeBinder) = fake.commands.filter { it.startsWith("sh ") }

    private fun files() = tmp.root.list().orEmpty().sorted()

    @Test
    fun runScriptSendsTheLimitScriptWithTheScriptAndTheSecondsAndNoWrapper() = runTest {
        val seen = mutableListOf<String>()
        val fake = FakeBinder(handler = { command ->
            val (_, limitScript, script, seconds) = command.split(" ")
            seen += File(limitScript).readText()
            seen += File(script).readText()
            seen += seconds
            output("ok")
        })
        assertEquals(lines("ok"), shell(fake).runScript("echo a\necho b", 30.seconds))
        val command = scriptCommands(fake).single()
        assertEquals("sh ${tmp.root.path}/limit.sh ${tmp.root.path}/1.sh 30", command)
        assertEquals(listOf(LIMIT_SCRIPT, "echo a\necho b", "30"), seen)
        assertEquals(listOf(probeCommand, command), fake.commands)
    }

    @Test
    fun theLimitIsRoundedUpToWholeSeconds() = runTest {
        val fake = FakeBinder()
        val shell = shell(fake)
        shell.runScript("echo a", 1500.milliseconds)
        shell.runScript("echo a", 2.seconds)
        shell.runScript("echo a", 1.milliseconds)
        assertEquals(listOf("2", "2", "1"), scriptCommands(fake).map { it.substringAfterLast(' ') })
    }

    @Test
    fun aLongCommandOfRunUsesTheLimitOfRoundedUpToWholeSeconds() = runTest {
        val fake = FakeBinder()
        shell(fake).run("a".repeat(181), 2500.milliseconds)
        assertTrue(scriptCommands(fake).single().endsWith(" 3"))
    }

    @Test
    fun aLimitThatIsNotPositiveGivesTimeoutAtOnce() = runTest {
        val fake = FakeBinder()
        assertEquals(RootResult.Failure(RootFailure.Timeout), shell(fake).runScript("echo a", 0.seconds))
        assertEquals(emptyList(), fake.commands)
    }

    @Test
    fun theReplyCodeTBecomesTheTimeoutFailure() = runTest {
        val fake = FakeBinder(handler = { reply("T|partial\n") })
        assertEquals(RootResult.Failure(RootFailure.Timeout), shell(fake).runScript("sleep 300", 5.seconds))
    }

    @Test
    fun theHelperIsFreeForTheNextCommandAfterTheDeviceLimit() = runTest {
        val fake = FakeBinder(handler = { if (it.startsWith("sh ")) reply("T|\n") else output("next") })
        val shell = shell(fake)
        assertEquals(RootResult.Failure(RootFailure.Timeout), shell.runScript("sleep 300", 5.seconds))
        assertEquals(lines("next"), shell.run("echo next", 2.seconds))
    }

    @Test
    fun aReplyWithAnExitCodeAndAnOutputBecomesThatResult() = runTest {
        val fake = FakeBinder(handler = { output("a", "b", exitCode = 3) })
        assertEquals(lines("a", "b", exitCode = 3), shell(fake).runScript("echo a; echo b; exit 3", 5.seconds))
    }

    @Test
    fun aReplyThatIsNotInTheFormatIsNotAvailable() = runTest {
        for (text in listOf("", "no bar\n", "x|a\n")) {
            val fake = FakeBinder(handler = { reply(text) })
            assertEquals(
                RootResult.Failure(RootFailure.NotAvailable),
                shell(fake).runScript("echo a", 5.seconds),
                text,
            )
        }
    }

    @Test
    fun aBrokenFirstCharacterOfACutOutputIsDropped() = runTest {
        // The cut of `tail -c` kept the last 2 bytes of "€" (E2 82 AC) and all of "ab".
        val fake = FakeBinder(handler = { byteArrayOf(0x30, '|'.code.toByte(), 0x82.toByte(), 0xAC.toByte(), 'a'.code.toByte(), 'b'.code.toByte(), 10) })
        assertEquals(lines("ab"), shell(fake).runScript("cat big", 5.seconds))
    }

    @Test
    fun theClientDeletesTheScriptTheOutputFileAndTheEndFileAfterTheCall() = runTest {
        val fake = FakeBinder(handler = { command ->
            val script = command.split(" ")[2]
            File("$script.out").writeText("out")
            File("$script.end").writeText("")
            assertEquals(listOf("1.sh", "1.sh.end", "1.sh.out", "limit.sh"), files())
            output("ok")
        })
        shell(fake).runScript("echo a", 5.seconds)
        assertEquals(listOf("limit.sh"), files())
    }

    @Test
    fun theClientDeletesTheFilesAlsoAfterAFailure() = runTest {
        val fake = FakeBinder(handler = { error("dead") })
        assertEquals(RootResult.Failure(RootFailure.NotAvailable), shell(fake).runScript("echo a", 5.seconds))
        assertEquals(listOf("limit.sh"), files())
    }

    @Test
    fun aNewClientDeletesEachFileInItsFolder() = runTest {
        File(tmp.root, "limit.sh").writeText("old")
        File(tmp.root, "7.sh").writeText("echo a")
        File(tmp.root, "7.sh.out").writeText("a")
        File(tmp.root, "7.sh.end").writeText("")
        shell(FakeBinder())
        assertEquals(emptyList(), files())
    }

    @Test
    fun theLimitScriptIsWrittenOnlyWhenItIsMissing() = runTest {
        val fake = FakeBinder()
        val shell = shell(fake)
        shell.runScript("echo a", 5.seconds)
        val limitScript = File(tmp.root, "limit.sh")
        limitScript.writeText("kept")
        shell.runScript("echo a", 5.seconds)
        assertEquals("kept", limitScript.readText())
    }

    @Test
    fun aFolderThatCannotBeWrittenGivesNotAvailable() = runTest {
        val notAFolder = File(tmp.root, "file").apply { writeText("x") }
        val fake = FakeBinder()
        val shell = RootShell(fake::call, StandardTestDispatcher(testScheduler), testTimeSource, notAFolder)
        assertEquals(RootResult.Failure(RootFailure.NotAvailable), shell.runScript("echo a", 5.seconds))
        assertEquals(emptyList(), scriptCommands(fake))
    }

    @Test
    fun theCallerGetsTimeoutTwoSecondsAfterTheDeviceLimitAndTheFilesGoWhenTheCallReturns() = runTest {
        val gate = CompletableDeferred<Unit>()
        val fake = FakeBinder(handler = { gate.await(); output("late") })
        val shell = shell(fake)
        val call = async { shell.runScript("sleep 300", 5.seconds) }
        advanceTimeBy(6.seconds)
        assertFalse(call.isCompleted)
        advanceTimeBy(1.seconds + 1.milliseconds)
        assertEquals(RootResult.Failure(RootFailure.Timeout), call.await())
        assertEquals(7001, currentTime)
        assertEquals(RootResult.Failure(RootFailure.Busy), shell.run("echo a", 1.seconds))
        assertTrue("1.sh" in files())
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("limit.sh"), files())
    }
}
