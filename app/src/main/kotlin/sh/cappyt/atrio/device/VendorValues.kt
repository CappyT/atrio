package sh.cappyt.atrio.device

object VendorKeys {
    const val FanMode = "fan_mode"
    const val PerformanceMode = "performance_mode"
    const val ControllerStyle = "temp_abxy_layout_mode"
}

/** [name] is a stable identifier that a page turns into text. It is null for a value that has no name: show [value]. */
data class ModeValue(val value: Int, val name: String?)

class ModeNames(private val names: Map<Int, String>) {
    fun of(value: Int): ModeValue = ModeValue(value, names[value])
}

object VendorModes {
    val Fan = ModeNames(mapOf(0 to "off", 1 to "quiet", 4 to "smart", 5 to "sport", 6 to "custom"))
    val Performance = ModeNames(mapOf(0 to "standard", 1 to "performance", 2 to "high_performance"))
}
