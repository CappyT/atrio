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
)

/** The message of a write that did not reach the device, by the name of its Device Function. Null for an unknown name. */
@StringRes
fun failedWriteText(function: String): Int? = failedWriteTexts[function]
