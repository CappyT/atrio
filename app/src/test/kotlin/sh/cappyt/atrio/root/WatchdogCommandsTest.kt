package sh.cappyt.atrio.root

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import sh.cappyt.atrio.driver.WatchdogCommands

/** Runs the two commands in the wrapper of [RootShell] with a real shell. The loop here is a short stand-in. */
class WatchdogCommandsTest {
    private fun exitCode(command: String): Int? {
        val process = ProcessBuilder("sh", "-c", wrap(command)).start()
        assertTrue(process.waitFor(3, TimeUnit.SECONDS), "the call waits for the loop")
        return parseReply(process.inputStream.readBytes())?.exitCode
    }

    @Test
    fun theStartReturnsAtOnceAndTheCheckFindsOnlyALoopOfThisStartAndVersion() {
        val folder = Files.createTempDirectory("atrio-watchdog").toFile()
        try {
            val commands = WatchdogCommands(folder.path, "3")
            assertTrue(exitCode(commands.check) != 0)
            val lock = File(folder, "lock")
            File(folder, "watchdog.sh").writeText(
                "echo \"\$\$ \$(cat /proc/sys/kernel/random/boot_id) 3\" > \$1/new; mv \$1/new \$1/lock\ni=0; while [ \$i -lt 40 ]; do sleep 0.1; i=\$((i + 1)); done\n",
            )
            assertEquals(0, exitCode(commands.start))
            val until = System.nanoTime() + 3_000_000_000
            while (!lock.exists() && System.nanoTime() < until) Thread.sleep(20)
            assertEquals(0, exitCode(commands.check))
            assertTrue(exitCode(WatchdogCommands(folder.path, "4").check) != 0)
            val (pid, boot) = lock.readText().split(' ')
            lock.writeText("$pid other-start 3\n")
            assertTrue(exitCode(commands.check) != 0)
            lock.writeText("1 $boot 3\n")
            assertTrue(exitCode(commands.check) != 0)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun theVersionComesFromTheScript() {
        assertTrue(WatchdogCommands.version(File("src/main/assets/driver/watchdog.sh").readText()).toInt() > 0)
    }
}
