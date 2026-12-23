package sh.cappyt.atrio.device

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClockLimitsTest {
    private val cpu = DeviceFunctionTable.cpuLimit { "boot-a" }
    private val gpu = DeviceFunctionTable.gpuLimit { "boot-a" }

    /** The highest step of each policy that is not over the factory clock (`docs/device/clocks.md`). */
    private val steps = mapOf(
        0 to listOf(307200, 441600, 556800, 672000, 787200, 902400, 1017600, 1113600, 1228800, 1344000, 1459200, 1555200, 1670400, 1785600, 1900800, 2016000),
        3 to listOf(499200, 614400, 729600, 844800, 940800, 1056000, 1171200, 1286400, 1401600, 1536000, 1651200, 1785600, 1920000, 2054400, 2188800, 2323200, 2457600, 2592000, 2707200),
        7 to listOf(595200, 729600, 864000, 998400, 1132800, 1248000, 1363200, 1478400, 1593600, 1708800, 1843200, 1977600, 2092800, 2227200, 2342400, 2476800, 2592000, 2726400, 2841600, 2956800),
    )

    private fun clocks(value: Int): Map<Int, Long> =
        Regex("echo (\\d):(\\d+) >").findAll(cpu.command(value)).take(8).associate { it.groupValues[1].toInt() to it.groupValues[2].toLong() }

    @Test
    fun eachCpuLimitIsAStepOfItsPolicyForEachCore() {
        for (value in listOf(1, 2, 3)) {
            val clocks = clocks(value)
            assertEquals((0..7).toSet(), clocks.keys)
            for ((core, clock) in clocks) {
                val policy = if (core < 3) 0 else if (core < 7) 3 else 7
                assertTrue(clock.toInt() in steps.getValue(policy), "core $core at $clock")
            }
        }
        assertEquals(setOf(4294967295L), clocks(0).values.toSet())
    }

    @Test
    fun aHigherValueIsALowerClock() {
        for (core in 0..7) assertEquals(listOf(1, 2, 3).map { clocks(it).getValue(core) }.sortedDescending(), listOf(1, 2, 3).map { clocks(it).getValue(core) })
    }

    @Test
    fun theReadTakesOnlyALimitOfThisStart() {
        fun read(text: String?) = cpu.read { text.takeIf { _ -> it == "atrio_cpu_limit" } }
        assertEquals(2, read("2 boot-a"))
        for (text in listOf("2 boot-b", "2", "", null)) assertEquals(0, read(text), "for $text")
        assertEquals(0, DeviceFunctionTable.gpuLimit { null }.read { "4 boot-a" })
        assertNull(read("x boot-a"))
    }

    @Test
    fun onlyTheKnownValuesReachTheShell() {
        assertFailsWith<IllegalArgumentException> { cpu.command(4) }
        assertFailsWith<IllegalArgumentException> { gpu.command(1) }
    }

    @Test
    fun theNamesAreTheClocks() {
        assertEquals(listOf(null, 2.4768, 2.0928, 1.5936), ClockLimits.CpuValues.map(ClockLimits::cpuGigahertz))
        assertEquals(listOf(null, 550, 475, 401, 295), ClockLimits.GpuValues.map(ClockLimits::gpuMegahertz))
    }

    /** Runs the command with a real shell. A script stands in for the kernel node of the CPU, which keeps one clock for each core. */
    private fun run(command: String, node: String, accepts: Boolean): Pair<Int, String?> {
        val root = Files.createTempDirectory("atrio-clocks").toFile()
        try {
            val file = File(root, "node").apply { writeText("start\n") }
            val key = File(root, "key")
            File(root, "settings").apply { writeText("#!/bin/sh\necho \"$4 $5\" > $key\n".replace("$4 $5", "\$4 \$5")); setExecutable(true) }
            // The kernel joins the writes of all cores. Here each write goes to the end of the file.
            var text = command.replace(node, file.path)
            text = if (accepts) "rm -f $file; " + text.replace("> \$n", ">> \$n").replace("4294967295", "2147483647") else text.replace("> \$n", "> /dev/null")
            val process = ProcessBuilder("sh", "-c", text).apply { environment()["PATH"] = "$root:${System.getenv("PATH")}" }.start()
            return process.waitFor() to (if (key.exists()) key.readText().trim() else null)
        } finally {
            root.deleteRecursively()
        }
    }

    /** Runs [command] with a real shell, a file as the node and a fake `settings`. It gives the exit code and the node. */
    private fun shell(command: String, node: String, settings: String, prepare: (File) -> Unit = {}): Pair<Int, String> {
        val root = Files.createTempDirectory("atrio-shell").toFile()
        try {
            val file = File(root, "node").apply { writeText("untouched\n") }
            File(root, "settings").apply { writeText("#!/bin/sh\n$settings\n"); setExecutable(true) }
            prepare(root)
            val process = ProcessBuilder("sh", "-c", command.replace(node, file.path))
                .apply { environment()["PATH"] = "$root:${System.getenv("PATH")}" }.start()
            return process.waitFor() to file.readText().trim()
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun aRepairWritesOnlyWhatTheKeyStillAsksFor() {
        val gpuRepair = ClockLimits.gpuRepair(4, "boot-a")
        assertEquals(0 to "4", shell(gpuRepair, ClockLimits.GPU_NODE, "echo '4 boot-a'"))
        assertEquals(0 to "untouched", shell(gpuRepair, ClockLimits.GPU_NODE, "echo '0 boot-a'"))
        assertEquals(0 to "7:1593600", shell(ClockLimits.cpuRepair(3, "boot-a"), ClockLimits.CPU_NODE, "echo '3 boot-a'"))
    }

    @Test
    fun aKeyThatIsNotStoredLeavesNoLimit() = assertEquals(1 to "0", shell(gpu.command(4), ClockLimits.GPU_NODE, "exit 1"))

    @Test
    fun aWriteOfTheVendorInBetweenIsTriedAgain() {
        // The first two reads of the node give the value of the vendor.
        val lost: (Int) -> (File) -> Unit = { times ->
            { root ->
                File(root, "cat").apply {
                    writeText("#!/bin/sh\necho x >> $root/reads\n[ \$(wc -l < $root/reads) -le $times ] && { echo 0; exit; }\nexec /bin/cat \"\$@\"\n")
                    setExecutable(true)
                }
            }
        }
        assertEquals(0 to "4", shell(gpu.command(4), ClockLimits.GPU_NODE, "exit 0", lost(2)))
        assertEquals(1 to "0", shell(gpu.command(4), ClockLimits.GPU_NODE, "exit 0", lost(3)))
    }

    @Test
    fun aNodeHoldsItsLimitOrAStricterOneOfTheHeatProtection() {
        val limited = "0:1344000 1:1344000 2:1344000 3:1536000 4:1536000 5:1536000 6:1536000 7:1593600 \n"
        assertTrue(ClockLimits.cpuHolds(3, limited))
        assertFalse(ClockLimits.cpuHolds(2, limited))
        assertFalse(ClockLimits.cpuHolds(3, (0..7).joinToString(" ") { "$it:2147483647" }))
        assertFalse(ClockLimits.cpuHolds(3, null))
        assertEquals(listOf(false, false, true, true), listOf("0\n", "3", "4", "7").map { ClockLimits.gpuHolds(4, it) })
    }

    @Test
    fun theKeyChangesOnlyWhenTheKernelHoldsTheLimit() {
        val boot = File("/proc/sys/kernel/random/boot_id").readText().trim()
        val nodes = listOf(
            cpu.command(3) to "/sys/kernel/msm_performance/parameters/cpu_max_freq",
            gpu.command(4) to "/sys/class/kgsl/kgsl-3d0/thermal_pwrlevel",
        )
        for ((index, entry) in nodes.withIndex()) {
            val (code, key) = run(entry.first, entry.second, accepts = true)
            assertEquals(0, code)
            assertEquals("${if (index == 0) 3 else 4} $boot", key)
            val refused = run(entry.first, entry.second, accepts = false)
            assertFalse(refused.first == 0)
            assertNull(refused.second)
        }
        assertEquals(0, run(cpu.command(0), nodes[0].second, accepts = true).first)
    }
}
