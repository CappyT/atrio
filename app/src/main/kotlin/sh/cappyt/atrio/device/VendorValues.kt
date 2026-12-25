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

    /** Keys of Atrio, not of the vendor: `<value> <boot id>`. A restart ends them. */
    const val CpuLimit = "atrio_cpu_limit"
    const val GpuLimit = "atrio_gpu_limit"
    const val Mouse = "atrio_mouse"
    const val KeepAwake = "atrio_keep_awake"
    const val SticksOff = "atrio_sticks_off"

    /** Keys of Atrio that survive a restart. */
    const val MouseSpeed = "atrio_mouse_speed"
    const val MouseScroll = "atrio_mouse_scroll"
    const val MouseStick = "atrio_mouse_stick"
    const val FanCurve = "atrio_fan_curve"
    const val Equalizer = "atrio_equalizer"
    const val EqualizerPreset = "atrio_equalizer_preset"
    const val EqualizerCurve = "atrio_equalizer_curve"
    const val ChargeFan = "atrio_charge_fan"
    const val TvAudio = "atrio_tv_audio"
    const val TvMode = "atrio_tv_mode"
    const val UltraBlack = "atrio_ultra_black"
    const val BootMusic = "atrio_boot_music"

    /** In `Settings.Global`: System UI reads it. */
    const val HideHomeBar = "global:hide_nav_bar"

    const val ForceLandscape = "force_landscape"
    const val NetworkSpeed = "status_bar_network_speed"
    const val ChargePower = "charging_limit_power_limit"
    const val HapticStrength = "vibrate_strength_value"
    const val M1 = "remap_custom_to_m1_value"
    const val M2 = "remap_custom_to_m2_value"
    const val Back = "remap_custom_to_back_value"
    const val LeftDeadZone = "left_joystick_dead_zone_radius"
    const val RightDeadZone = "right_joystick_dead_zone_radius"
    const val L2DeadZone = "l2_dead_zone_radius"
    const val R2DeadZone = "r2_dead_zone_radius"
    const val CloseScreenOnVideo = "close_screen_when_output_video"
    const val AwakeOnVideo = "no_auto_sleep_when_output_video"
    const val LandscapeOnVideo = "force_landscape_when_output_video"
    const val SwapMode = "virtual_memory_mode"
    const val ProcessLimit = "process_limit"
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
