package sh.cappyt.atrio.profiles

/**
 * The eight values that a profile can hold, each as the number of its Device Function. [key] is the name in the
 * codec text. The order is the order of the summary.
 */
enum class ProfileValue(val key: String, private val accepts: (Int) -> Boolean) {
    Performance("performance", { it in 0..2 }),
    CpuLimit("cpu_limit", { it in 0..3 }),
    GpuLimit("gpu_limit", { it in GpuLevels }),
    FanMode("fan_mode", { it in FanModes }),
    FanSpeed("fan_speed", { it in 0..100 && it % 5 == 0 }),
    RefreshRate("refresh_rate", { it in 1..1000 }),
    ControllerStyle("controller_style", { it in 0..1 }),
    TriggerMode("trigger_mode", { it in 0..2 });

    fun takes(value: Int): Boolean = accepts(value)

    companion object {
        const val CustomFanMode = 6
        private val GpuLevels = setOf(0, 2, 3, 4, 6)
        private val FanModes = setOf(0, 1, 4, 5, CustomFanMode)

        /** The style goes first: the controller device takes up to 650 ms to come back. */
        val writeOrder = listOf(ControllerStyle, TriggerMode, Performance, CpuLimit, GpuLimit, FanMode, FanSpeed, RefreshRate)
    }
}

/** A missing key is "do not change". */
data class AppProfile(val values: Map<ProfileValue, Int>) {
    val isValid: Boolean
        get() = values.isNotEmpty() &&
            (ProfileValue.FanSpeed !in values || values[ProfileValue.FanMode] == ProfileValue.CustomFanMode)
}
