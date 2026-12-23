package sh.cappyt.atrio.device

import java.io.File
import java.io.IOException

/**
 * The upper limits of the clocks. The vendor writes `scaling_max_freq` and `max_pwrlevel` again every 10 s, so the limits
 * go to two other nodes of the kernel (`docs/device/clocks.md`). The kernel starts with no limit.
 */
object ClockLimits {
    const val None = 0
    const val CPU_NODE = "/sys/kernel/msm_performance/parameters/cpu_max_freq"
    const val GPU_NODE = "/sys/class/kgsl/kgsl-3d0/thermal_pwrlevel"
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

    internal fun cpuCommand(value: Int): String = apply(CPU_NODE, VendorKeys.CpuLimit, value, cpuWrites(value), cpuText(value), cpuWrites(None))

    private fun cpuWrites(value: Int) = (0..7).joinToString("; ") { "echo $it:${cpu.getValue(value).of(it)} > \$n" }

    /** What the node reads with the limit [value]. */
    private fun cpuText(value: Int) =
        (0..7).joinToString(" ") { "$it:${cpu.getValue(value).of(it).let { kHz -> if (kHz == NO_LIMIT) NO_LIMIT_READ else kHz }}" }

    fun cpuHolds(value: Int, node: String?): Boolean = node?.trim()?.split(Regex("\\s+"))?.joinToString(" ") == cpuText(value)

    /** A higher power level is a lower clock: the heat protection of the vendor can ask for more, and it wins. */
    fun gpuHolds(value: Int, node: String?): Boolean = (node?.trim()?.toIntOrNull() ?: 0) >= value

    /** Writes the limit again, only while the key still asks for it. */
    fun cpuRepair(value: Int, bootId: String): String = repair(VendorKeys.CpuLimit, "$value $bootId", CPU_NODE, cpuWrites(value))

    fun gpuRepair(value: Int, bootId: String): String = repair(VendorKeys.GpuLimit, "$value $bootId", GPU_NODE, gpuWrite(value))

    private fun repair(key: String, text: String, node: String, writes: String) =
        "[ \"\$(settings get system $key)\" = \"$text\" ] || exit 0; n=$node; $writes"

    private fun gpuWrite(value: Int) = "echo $value > \$n"

    internal fun gpuCommand(value: Int): String =
        apply(GPU_NODE, VendorKeys.GpuLimit, value, gpuWrite(value), "$value", gpuWrite(None))

    /**
     * The vendor writes the CPU node when an app starts, so the write and its check run up to 3 times. The key names the
     * start of the console, because a restart ends the limit. A failure leaves no limit: no surface would show it.
     */
    private fun apply(node: String, key: String, value: Int, writes: String, expected: String, clears: String) =
        "n=$node; i=0; until { $writes; [ \"\$(echo \$(cat \$n))\" = \"$expected\" ]; }; do i=\$((i + 1)); " +
            "[ \$i -lt 3 ] || { $clears; exit 1; }; sleep 0.3; done; " +
            "settings put system $key \"$value \$(cat $BOOT_ID)\" || { $clears; exit 1; }"

    /** The command for a switch that a restart ends. */
    internal fun untilRestart(key: String, on: Boolean): String =
        if (on) "settings put system $key \"1 \$(cat $BOOT_ID)\"" else "settings put system $key 0"

    /** The value of a key that a restart ends. A key of another start of the console counts as 0. */
    fun read(text: String?, bootId: String?): Int? {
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
