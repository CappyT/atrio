package sh.cappyt.atrio

import androidx.annotation.StringRes

private val failedWriteTexts: Map<String, Int> = mapOf(
    "performance_mode" to R.string.hub_failed_performance_mode,
    "fan_mode" to R.string.hub_failed_fan_mode,
    "fan_speed" to R.string.hub_failed_fan_speed,
    "fan_source" to R.string.hub_failed_fan_source,
    "leds_on" to R.string.hub_failed_leds_on,
    "led_colour" to R.string.hub_failed_led_colour,
    "led_brightness" to R.string.hub_failed_led_brightness,
    "charge_limit" to R.string.hub_failed_charge_limit,
    "charge_separation" to R.string.hub_failed_charge_separation,
    "refresh_rate" to R.string.hub_failed_refresh_rate,
    "controller_style" to R.string.hub_failed_controller_style,
    "trigger_mode" to R.string.hub_failed_trigger_mode,
    "cpu_limit" to R.string.hub_failed_cpu_limit,
    "gpu_limit" to R.string.hub_failed_gpu_limit,
    "screen_brightness" to R.string.hub_failed_screen_brightness,
) + listOf(
    "fan_curve", "button_m1", "button_m2", "button_back", "left_stick_zone",
    "right_stick_zone", "l2_zone", "r2_zone", "mouse", "mouse_speed",
    "mouse_scroll", "mouse_stick", "slow_charge", "keep_awake", "force_landscape",
    "network_speed", "vibration", "equalizer", "equalizer_preset", "equalizer_curve",
    "swap_file", "tv_landscape", "tv_screen_off", "tv_awake", "tv_audio",
    "tv_mode", "ultra_black", "hide_home_bar", "charge_fan", "process_limit",
    "boot_music", "sticks_off",
).associateWith { R.string.parity_not_changed }

/** The message of a write that did not reach the device, by the name of its Device Function. Null for an unknown name. */
@StringRes
fun failedWriteText(function: String): Int? = failedWriteTexts[function]
