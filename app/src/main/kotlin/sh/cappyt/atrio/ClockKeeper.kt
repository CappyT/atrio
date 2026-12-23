package sh.cappyt.atrio

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSource

/**
 * Keeps the clock limits of the owner: the vendor clears the CPU limit when an app starts (measured). It reads the nodes
 * every 2 s, only with a limit set and the screen on, and it asks for root only when a node lost its limit. [root] must be
 * the client that writes the limits of the owner: its one slot puts a repair before or after such a write.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClockKeeper(
    private val vendor: VendorSource,
    private val read: (String) -> String?,
    private val root: suspend (String) -> Unit,
    private val bootId: () -> String?,
) {
    suspend fun run(screenOn: Flow<Boolean>) {
        combine(limit(VendorKeys.CpuLimit), limit(VendorKeys.GpuLimit), screenOn, ::Triple).distinctUntilChanged()
            .collectLatest { (cpu, gpu, on) ->
                val boot = bootId()
                if (!on || boot == null || (cpu == ClockLimits.None && gpu == ClockLimits.None)) return@collectLatest
                while (true) {
                    if (cpu != ClockLimits.None && !ClockLimits.cpuHolds(cpu, read(ClockLimits.CPU_NODE))) root(ClockLimits.cpuRepair(cpu, boot))
                    if (gpu != ClockLimits.None && !ClockLimits.gpuHolds(gpu, read(ClockLimits.GPU_NODE))) root(ClockLimits.gpuRepair(gpu, boot))
                    delay(2.seconds)
                }
            }
    }

    /** A value that the table does not hold counts as none: the keeper repeats only what the owner can set. */
    private fun limit(key: String): Flow<Int> = vendor.observe(key).map { text ->
        val values = if (key == VendorKeys.CpuLimit) ClockLimits.CpuValues else ClockLimits.GpuValues
        ClockLimits.read(text, bootId())?.takeIf { it in values } ?: ClockLimits.None
    }
}
