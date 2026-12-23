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
        Regex("echo (\\d):(\\d+) >").findAll(cpu.command(value)).associate { it.groupValues[1].toInt() to it.groupValues[2].toLong() }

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
