package sh.cappyt.atrio.device

import androidx.annotation.StringRes
import sh.cappyt.atrio.R

object VendorKeys {
    const val FanMode = "fan_mode"
    const val PerformanceMode = "performance_mode"
    const val ControllerStyle = "temp_abxy_layout_mode"
    const val PerformanceProperty = "persist.vendor.debug.mode"
    const val FanSpeed = "fan_speed"
    const val FanSource = "fan_thermal_management_area"
    const val LedsOn = "joystick_light_enabled"
    const val LedColour = "joystick_led_light_picker_color"
    const val LedBrightness = "led_light_brightness_percent"
    const val ChargeLimit = "percent_80_charge_limit"
    const val ChargeSeparation = "is_charging_separation"
    const val MinRefreshRate = "min_refresh_rate"
    const val PeakRefreshRate = "peak_refresh_rate"
    const val FlipButtonLayout = "flip_button_layout"
    const val NoCreateGamepadButtonLayout = "no_create_gamepad_button_layout"
    const val TriggerMode = "trigger_input_mode"
    const val ScreenBrightness = "screen_brightness"
    const val HomeProtection = "prevent_press_home_accidentally"
    const val MouseMode = "global_gamepad_to_mouse_mode"
}

/** [name] is a stable identifier that a page turns into text. It is null for a value that has no name: show [value]. */
data class ModeValue(val value: Int, val name: String?)

/** [texts] maps a mode value to the string resource of its name. */
class ModeNames(private val names: Map<Int, String>, private val texts: Map<Int, Int> = emptyMap()) {
    fun of(value: Int): ModeValue = ModeValue(value, names[value])

    /** The string resource of the name of [value], or null for a value that has no name. */
    @StringRes
    fun text(value: Int): Int? = texts[value]
}

object VendorModes {
    val Fan = ModeNames(
        mapOf(0 to "off", 1 to "quiet", 4 to "smart", 5 to "sport", 6 to "custom"),
        mapOf(
            0 to R.string.hub_fan_off,
            1 to R.string.hub_fan_quiet,
            4 to R.string.hub_fan_smart,
            5 to R.string.hub_fan_sport,
            6 to R.string.hub_fan_custom,
        ),
    )
    val Performance = ModeNames(
        mapOf(0 to "standard", 1 to "performance", 2 to "high_performance"),
        mapOf(
            0 to R.string.hub_performance_standard,
            1 to R.string.hub_performance_performance,
            2 to R.string.hub_performance_high,
        ),
    )
}
