package sh.cappyt.atrio.root

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Review checks of [RootShell] on the real Root Helper. Every command is `echo`, `printf`, `id`, `true`, `false`,
 * `(exit N)` or `sleep` of at most 2 s: nothing writes and nothing changes a setting.
 */
class RootShellReviewDeviceTest {
    private val shell = RootShell()

    private fun run(command: String, limit: Duration = 5.seconds): RootResult = runBlocking { shell.run(command, limit) }

    private fun out(vararg lines: String, exitCode: Int = 0) = RootResult.Output(lines.toList(), exitCode)

    private fun failure(kind: RootFailure) = RootResult.Failure(kind)

    // Output that the wrapper must pass unchanged

    @Test
    fun aBackslashNInTheOutputComesBackUnchanged() {
        assertEquals(out("a\\nb"), run("printf '%s' 'a\\nb'"))
    }

    @Test
    fun aBackslashCInTheOutputComesBackUnchanged() {
        assertEquals(out("a\\cb"), run("printf '%s' 'a\\cb'"))
    }

    @Test
    fun aDoubleBackslashInTheOutputComesBackUnchanged() {
        assertEquals(out("a\\\\b"), run("printf '%s' 'a\\\\b'"))
    }

    @Test
    fun aBackslashBetweenTwoLettersComesBackUnchanged() {
        assertEquals(out("a\\b"), run("printf '%s' 'a\\b'"))
    }

    /** Accepted: the wrapper joins the lines, and the shell drops the empty lines at the end of the output. */
    @Test
    fun trailingEmptyLinesAreLost() {
        assertEquals(out("a"), run("printf 'a\\n\\n\\n'"))
    }

    /** Accepted: 0x1E is the separator of the wrapper, so a 0x1E byte in the output splits a line. */
    @Test
    fun aRecordSeparatorInTheOutputSplitsALine() {
        assertEquals(out("a", "b"), run("printf 'a\\036b'"))
    }

    @Test
    fun aLeadingEmptyLineAndACarriageReturnComeBack() {
        assertEquals(out("", "a\r", "b"), run("printf '\\na\\r\\nb'"))
    }

    @Test
    fun barsQuotesBracesAndDollarsComeBack() {
        assertEquals(out("a|b"), run("echo 'a|b'"))
        assertEquals(out("it's \"q\""), run("echo \"it's \\\"q\\\"\""))
        assertEquals(out("}"), run("echo }"))
        assertEquals(out("#x"), run("echo '#x'"))
        assertEquals(out("\$c 5"), run("echo '\$c' \"\$((2+3))\""))
        assertEquals(out("piped"), run("true | echo piped"))
    }

    @Test
    fun theVariablesOfTheWrapperDoNotReachTheCommandOrTheNextCall() {
        assertEquals(out("first"), run("echo first"))
        assertEquals(out("[][][]"), run("echo \"[\$o][\$c][\$s]\""))
    }

    @Test
    fun aNewlineInTheCommandSeparatesTwoCommands() {
        assertEquals(out("a", "b"), run("echo a\necho b"))
    }

    @Test
    fun exitCodesComeBack() {
        assertEquals(out(exitCode = 1), run("false"))
        assertEquals(out(exitCode = 255), run("(exit 255)"))
        assertEquals(out("err", exitCode = 2), run("echo err 1>&2; (exit 2)"))
    }

    @Test
    fun aLineLongerThanTheCommandLimitComesBackWhole() {
        assertEquals(out(" ".repeat(299) + "x"), run("printf '%300s' x"))
    }

    // Commands that the shell cannot parse inside the wrapper

    @Test
    fun aBlankCommandIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { run("") }
        assertThrows(IllegalArgumentException::class.java) { run(" \n") }
    }

    @Test
    fun anUnquotedHashIsACommentAsInTheShell() {
        assertEquals(out("a"), run("echo a #b"))
        assertEquals(out("a", "c"), run("echo a #b\necho c #d"))
    }

    // Length in UTF-8 bytes

    @Test
    fun aWrappedCommandOf255AsciiBytesRunsWhole() {
        assertEquals(out("a".repeat(172) + "ZZZ"), run("echo " + "a".repeat(172) + "ZZZ"))
    }

    @Test
    fun aWrappedCommandOf255BytesWithTwoByteCharactersRunsWhole() {
        val text = "è".repeat(87) + "Z"
        assertEquals(255, wrap("echo $text").encodeToByteArray().size)
        assertEquals(out(text), run("echo $text"))
    }

    @Test
    fun aWrappedCommandOf255BytesWithThreeByteCharactersRunsWhole() {
        val text = "€".repeat(57) + "ZZZZ"
        assertEquals(255, wrap("echo $text").encodeToByteArray().size)
        assertEquals(out(text), run("echo $text"))
    }

    @Test
    fun aWrappedCommandOf255BytesWithFourByteCharactersRunsWhole() {
        val text = "😀".repeat(43) + "ZZZ"
        assertEquals(255, wrap("echo $text").encodeToByteArray().size)
        assertEquals(out(text), run("echo $text"))
    }

    @Test
    fun aWrappedCommandOf255BytesWithLoneSurrogatesRunsWhole() {
        val command = "echo " + "\uD800".repeat(172) + "ZZZ"
        assertEquals(255, wrap(command).encodeToByteArray().size)
        val result = run(command)
        assertTrue("$result", result is RootResult.Output && result.lines.size == 1 && result.lines[0].endsWith("ZZZ"))
    }

    // One call at a time and the time limit

    @Test
    fun aRequestWhileATimedOutCallStillRunsIsBusyAndTheHelperWorksAfterIt() = runBlocking {
        assertTrue(shell.probe())
        val start = TimeSource.Monotonic.markNow()
        assertEquals(failure(RootFailure.Timeout), shell.run("sleep 2", 500.milliseconds))
        assertTrue("timeout after ${start.elapsedNow()}", start.elapsedNow() < 700.milliseconds)
        val busyStart = TimeSource.Monotonic.markNow()
        assertEquals(failure(RootFailure.Busy), shell.run("echo busy", 2.seconds))
        assertFalse(shell.probe())
        assertTrue("busy after ${busyStart.elapsedNow()}", busyStart.elapsedNow() < 100.milliseconds)
        delay(2.seconds)
        assertEquals(out("back"), shell.run("echo back", 2.seconds))
    }

    @Test
    fun theWaitForTheSlotCountsAgainstTheLimit() = runBlocking {
        assertTrue(shell.probe())
        val first = async(Dispatchers.Default) { shell.run("sleep 1", 3.seconds) }
        delay(100)
        val start = TimeSource.Monotonic.markNow()
        assertEquals(failure(RootFailure.Timeout), shell.run("echo second", 500.milliseconds))
        val waited = start.elapsedNow()
        assertTrue("waited $waited", waited >= 450.milliseconds && waited < 700.milliseconds)
        assertEquals(out(), first.await())
    }

    @Test
    fun manyRequestsAtOnceEachGetItsOwnOutput() = runBlocking {
        val results = List(30) { i -> async(Dispatchers.Default) { shell.run("echo n$i", 20.seconds) } }.awaitAll()
        assertEquals(List(30) { out("n$it") }, results)
    }
}
