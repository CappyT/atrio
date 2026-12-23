package sh.cappyt.atrio.device

import java.io.File
import java.io.IOException

/**
 * The upper limits of the clocks. The vendor writes `scaling_max_freq` and `max_pwrlevel` again every 10 s, so the limits
 * go to two other nodes of the kernel (`docs/device/clocks.md`). The kernel starts with no limit.
 */
object ClockLimits {
    const val None = 0
    private const val CPU_NODE = "/sys/kernel/msm_performance/parameters/cpu_max_freq"
    private const val GPU_NODE = "/sys/class/kgsl/kgsl-3d0/thermal_pwrlevel"
    private const val BOOT_ID = "/proc/sys/kernel/random/boot_id"

    /** A write of [NO_LIMIT] reads back as [NO_LIMIT_READ]. */
    private const val NO_LIMIT = 4294967295L
    private const val NO_LIMIT_READ = 2147483647L

    /** The clocks in kHz of the cores 0 to 2, 3 to 6 and 7. Each one is a step of its policy. */
    private class Cpu(val low: Long, val middle: Long, val high: Long) {
        fun of(core: Int): Long = if (core < 3) low else if (core < 7) middle else high
    }

    private val cpu = mapOf(
        None to Cpu(NO_LIMIT, NO_LIMIT, NO_LIMIT),
        1 to Cpu(1_785_600, 2_323_200, 2_476_800),
        2 to Cpu(1_555_200, 1_920_000, 2_092_800),
        3 to Cpu(1_344_000, 1_536_000, 1_593_600),
    )

    /** The power level of the GPU, and its clock in MHz. */
    private val gpu = mapOf(None to 680, 2 to 550, 3 to 475, 4 to 401, 6 to 295)

    val CpuValues: List<Int> = cpu.keys.toList()
    val GpuValues: List<Int> = gpu.keys.toList()

    /** The limit of the fastest core in GHz, or null for none. */
    fun cpuGigahertz(value: Int): Double? = cpu[value]?.takeIf { value != None }?.let { it.high / 1_000_000.0 }

    fun gpuMegahertz(value: Int): Int? = gpu[value]?.takeIf { value != None }

    internal fun cpuCommand(value: Int): String {
        val clocks = cpu.getValue(value)
        val writes = (0..7).joinToString("; ") { "echo $it:${clocks.of(it)} > \$n" }
        val expected = (0..7).joinToString(" ") { "$it:${clocks.of(it).let { kHz -> if (kHz == NO_LIMIT) NO_LIMIT_READ else kHz }}" }
        return "n=$CPU_NODE; $writes; ${store(VendorKeys.CpuLimit, value, expected)}"
    }

    internal fun gpuCommand(value: Int): String = "n=$GPU_NODE; echo $value > \$n; ${store(VendorKeys.GpuLimit, value, "$value")}"

    /** The key changes only when the kernel holds the limit. It names the start of the console, because a restart ends the limit. */
    private fun store(key: String, value: Int, expected: String) =
        "[ \"\$(echo \$(cat \$n))\" = \"$expected\" ] && settings put system $key \"$value \$(cat $BOOT_ID)\""

    internal fun read(text: String?, bootId: String?): Int? {
        val parts = text?.trim()?.split(' ') ?: return None
        if (parts.size != 2 || bootId == null || parts[1] != bootId) return None
        return parts[0].toIntOrNull()
    }

    fun bootId(): String? = try {
        File(BOOT_ID).readText().trim()
    } catch (_: IOException) {
        null
    }
}
