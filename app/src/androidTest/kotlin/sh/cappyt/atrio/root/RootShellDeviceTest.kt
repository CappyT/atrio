package sh.cappyt.atrio.root

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every command is `echo`, `printf`, `id` or `(exit 3)`: the helper runs them as root. */
class RootShellDeviceTest {
    private val shell = RootShell()

    private fun run(command: String): RootResult = runBlocking { shell.run(command, 5.seconds) }

    @Test
    fun probeReportsAvailable() {
        assertTrue(runBlocking { shell.probe() })
    }

    @Test
    fun threeLinesComeBackInOrder() {
        assertEquals(RootResult.Output(listOf("a", "b", "c"), 0), run("printf 'a\\nb\\nc'"))
    }

    @Test
    fun exitCodeThreeComesBack() {
        assertEquals(RootResult.Output(emptyList(), 3), run("(exit 3)"))
    }

    @Test
    fun stderrComesBackInTheOutput() {
        assertEquals(RootResult.Output(listOf("atrio-stderr"), 0), run("echo atrio-stderr 1>&2"))
    }

    @Test
    fun rootRunsTheCommand() {
        assertEquals(RootResult.Output(listOf("0"), 0), run("id -u"))
    }
}
