package sh.cappyt.atrio.root

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Runs scripts through the Root Helper. Every test runs only with the instrumentation argument `deviceWrite`: it
 * writes a marker or starts a process. Each test removes what it starts, and each client uses a folder of its own.
 */
class RootShellScriptDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.filesDir, "root/test-1-1")
    private lateinit var shell: RootShell

    @Before
    fun setUp() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("deviceWrite"))
        shell = RootShell(folder = folder)
    }

    @After
    fun tearDown() {
        if (!::shell.isInitialized) return
        try {
            assertEquals(listOf("limit.sh"), folder.list().orEmpty().sorted())
        } finally {
            folder.deleteRecursively()
            run("rm -f $MARKER")
        }
    }

    private fun run(command: String): RootResult = runBlocking { shell.run(command, 10.seconds) }

    private fun runScript(command: String, limit: Int): RootResult = runBlocking { shell.runScript(command, limit.seconds) }

    @Test
    fun aCommandOf2000BytesWritesItsMarker() {
        val padding = "echo padding-padding-padding-padding-padding-padding > /dev/null\n".repeat(32)
        val command = padding + "echo done > $MARKER"
        assertTrue("${command.length} bytes", command.length in 2000..2200)
        assertEquals(RootResult.Output(emptyList(), 0), run(command))
        assertEquals(RootResult.Output(emptyList(), 0), run("test -e $MARKER"))
    }

    @Test
    fun aSleepEndsAtTheLimitAndLeavesNoProcess() {
        try {
            val start = System.nanoTime()
            val result = runScript("sleep 300", 5)
            val seconds = (System.nanoTime() - start) / 1e9
            Log.i(TAG, "sleep 300 with a limit of 5 s returned after $seconds s: $result")
            assertEquals(RootResult.Failure(RootFailure.Timeout), result)
            assertTrue("returned after $seconds s", seconds < 7)
            assertEquals(RootResult.Output(listOf("0"), 1), run("ps -A -o ARGS | grep -c '[s]leep 300'"))
            assertEquals(RootResult.Output(listOf("next"), 0), run("echo next"))
        } finally {
            run("kill -9 \$(ps -A -o PID,ARGS | grep '[s]leep 300' | grep -o '^ *[0-9]*')")
        }
    }

    @Test
    fun aLargeOutputComesBackAsAtMost4000Bytes() {
        val result = runScript("head -c 100000 /dev/zero | tr '\\0' 'a'", 10) as RootResult.Output
        val bytes = result.lines.joinToString("\u001e").toByteArray().size
        Log.i(TAG, "100000 bytes of output came back as $bytes bytes, exit code ${result.exitCode}")
        assertEquals(0, result.exitCode)
        assertTrue("$bytes bytes", bytes in 3900..4000)
    }

    @Test
    fun aCutThatBreaksACharacterGivesNoBrokenCharacter() {
        val result = runScript("yes '€' | tr -d '\\n' | head -c 99999", 10) as RootResult.Output
        val text = result.lines.joinToString("\u001e")
        Log.i(TAG, "multibyte output came back as ${text.toByteArray().size} bytes")
        assertTrue(text.toByteArray().size in 3900..4000)
        assertFalse(text.contains('\uFFFD'))
        assertTrue(text.all { it == '€' })
    }

    @Test
    fun theExitCodeAndTheLinesOfAScriptComeBack() {
        assertEquals(RootResult.Output(listOf("a", "b"), 3), runScript("echo a\necho b\nexit 3", 5))
    }

    private companion object {
        const val MARKER = "/data/local/tmp/atrio-1-1"
        const val TAG = "AtrioRootScript"
    }
}
