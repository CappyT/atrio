package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.VendorSource

@OptIn(ExperimentalCoroutinesApi::class)
class ClockKeeperTest {
    private val free = (0..7).joinToString(" ") { "$it:2147483647" }
    private val limited = "0:1344000 1:1344000 2:1344000 3:1536000 4:1536000 5:1536000 6:1536000 7:1593600"
    private val keys = MutableStateFlow(mapOf<String, String>())
    private val nodes = mutableMapOf(ClockLimits.CPU_NODE to free, ClockLimits.GPU_NODE to "0")
    private val screen = MutableStateFlow(true)
    private val commands = mutableListOf<String>()
    private var reads = 0
    private val vendor = object : VendorSource {
        override fun read(key: String): String? = keys.value[key]
        override fun observe(key: String): Flow<String?> = keys.map { it[key] }
    }
    private val keeper = ClockKeeper(vendor, { reads++; nodes[it] }, { commands += it; repairNode(it) }, { "boot-a" })

    private fun repairNode(command: String) {
        if ("cpu_max_freq" in command) nodes[ClockLimits.CPU_NODE] = limited else nodes[ClockLimits.GPU_NODE] = "4"
    }

    private fun TestScope.start(vararg stored: Pair<String, String>) {
        keys.value = mapOf(*stored)
        backgroundScope.launch { keeper.run(screen) }
        runCurrent()
    }

    private fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun withNoLimitItReadsAndWritesNothing() = runTest {
        for (text in listOf("0 boot-a", "3 boot-old", "9 boot-a")) {
            start("atrio_cpu_limit" to text)
            pass(20_000)
        }
        assertEquals(0, reads)
        assertEquals(emptyList(), commands)
    }

    @Test
    fun aLimitThatTheVendorClearedComesBackOnce() = runTest {
        nodes[ClockLimits.CPU_NODE] = limited
        start("atrio_cpu_limit" to "3 boot-a")
        pass(10_000)
        assertEquals(emptyList(), commands)
        nodes[ClockLimits.CPU_NODE] = free
        pass(2_000)
        assertEquals(listOf(ClockLimits.cpuRepair(3, "boot-a")), commands)
        pass(20_000)
        assertEquals(1, commands.size)
    }

    @Test
    fun theHeatProtectionStaysAndTheLimitReturnsAfterIt() = runTest {
        nodes[ClockLimits.GPU_NODE] = "7"
        start("atrio_gpu_limit" to "4 boot-a")
        pass(10_000)
        assertEquals(emptyList(), commands)
        nodes[ClockLimits.GPU_NODE] = "0"
        pass(2_000)
        assertEquals(listOf(ClockLimits.gpuRepair(4, "boot-a")), commands)
    }

    @Test
    fun itRestsWithTheScreenOffAndAfterTheLimitIsRemoved() = runTest {
        nodes[ClockLimits.CPU_NODE] = limited
        start("atrio_cpu_limit" to "3 boot-a")
        screen.value = false
        runCurrent()
        nodes[ClockLimits.CPU_NODE] = free
        pass(20_000)
        assertEquals(emptyList(), commands)
        screen.value = true
        runCurrent()
        assertEquals(1, commands.size)
        keys.value = mapOf("atrio_cpu_limit" to "0 boot-a")
        runCurrent()
        nodes[ClockLimits.CPU_NODE] = free
        val before = reads
        pass(20_000)
        assertEquals(before, reads)
        assertTrue(commands.size == 1)
    }
}
