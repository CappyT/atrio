package sh.cappyt.atrio.root

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/**
 * Runs the limit script with bash in place of the helper shell of the device. The script needs `$'...'` and `${a//b/c}`,
 * which mksh of the device and bash have, and dash, the `sh` of Ubuntu, does not. So `sh` is a link to bash here. Without
 * bash or `setsid` the tests are skipped.
 */
class RootShellScriptReviewTest {
    @get:Rule val tmp = TemporaryFolder()

    private val nowhere = File("/dev/null")

    private val bin: File by lazy {
        tmp.newFolder("bin").also { Files.createSymbolicLink(File(it, "sh").toPath(), File("/bin/bash").toPath()) }
    }

    private fun sh(vararg arguments: String): ProcessBuilder = ProcessBuilder("${bin.path}/sh", *arguments)
        .apply { environment()["PATH"] = "${bin.path}:${System.getenv("PATH")}" }

    private fun localShellWorks(): Boolean = try {
        val check = sh("-c", "command -v setsid >/dev/null && printf '%s' \$'x'")
            .apply { redirectErrorStream(true) }
            .start()
        check.waitFor(5, TimeUnit.SECONDS) && check.exitValue() == 0 && check.inputStream.readBytes().decodeToString() == "x"
    } catch (e: java.io.IOException) {
        false
    }

    /** The helper: it runs the command as a shell line and returns its stdout. The probe answers uid 0. */
    private val localBinder: BinderCall = { command, _ ->
        if (command == probeCommand) {
            output("0")
        } else {
            val process = sh("-c", command).apply { redirectError(nowhere) }.start()
            val bytes = process.inputStream.readBytes()
            process.waitFor()
            bytes
        }
    }

    private fun shell(folder: File) = RootShell(localBinder, Dispatchers.IO, TimeSource.Monotonic, folder)

    @Test
    fun theLimitScriptEndsACommandAndItsChildrenAtTheLimit() = runBlocking {
        assumeTrue(localShellWorks())
        val shell = shell(tmp.newFolder("commands"))
        val start = TimeSource.Monotonic.markNow()
        assertEquals(RootResult.Failure(RootFailure.Timeout), shell.runScript("sleep 30 & wait", 1.seconds))
        assertTrue(start.elapsedNow() < 5.seconds, "the call returned after ${start.elapsedNow()}")
        assertEquals(RootResult.Output(listOf("a", "b"), 3), shell.runScript("echo a\necho b\nexit 3", 5.seconds))
    }

    /**
     * The process of the Hub dies while a tile runs a command past its limit: the limit script goes on as root. The
     * next process builds a new client, which deletes the files of the folder. Then the watchdog of the old run creates
     * `1.sh.end`. The first run of the new process is `1.sh` again: it ends with code 0 and must not be a timeout.
     */
    @Test
    fun anEndFileOfTheWatchdogOfADeadProcessDoesNotMakeTheNextRunATimeout() = runBlocking {
        assumeTrue(localShellWorks())
        val folder = tmp.newFolder("commands")
        File(folder, LIMIT_SCRIPT_NAME).writeText(LIMIT_SCRIPT)
        File(folder, "1.sh").writeText("sleep 30")
        val old = sh(LIMIT_SCRIPT_NAME, "1.sh", "1")
            .apply {
                directory(folder)
                redirectOutput(nowhere)
                redirectError(nowhere)
            }
            .start()
        Thread.sleep(300)
        val shell = shell(folder)
        assertTrue(old.waitFor(10, TimeUnit.SECONDS), "the old watchdog ended the old command")
        assertEquals(listOf("1.sh.end"), folder.list().orEmpty().sorted(), "the old watchdog left its end file")

        assertEquals(RootResult.Output(listOf("done"), 0), shell.runScript("echo done", 5.seconds))
    }
}
