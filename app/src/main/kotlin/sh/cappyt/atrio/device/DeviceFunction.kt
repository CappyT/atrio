package sh.cappyt.atrio.device

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The description of one Device Function: its values, the command that writes a value, and the rule that
 * reads the value from the settings. [values] is the closed set in the order of its control, or the places
 * of a slider. [readWith] gets a function that reads the text of a setting.
 *
 * A function that has a [distance] is a slider: [indexOf] gives the nearest place for any value.
 */
class DeviceFunction<T : Any>(
    val name: String,
    val readKey: String,
    private val valuesOf: () -> List<T>,
    private val commandOf: (T) -> String,
    private val readWith: ((String) -> String?) -> T?,
    private val equal: (T, T) -> Boolean = { a, b -> a == b },
    private val outputOf: ((T) -> String)? = null,
    private val distance: ((T, T) -> Double)? = null,
    private val accepts: ((T) -> Boolean)? = null,
) {
    val values: List<T> get() = valuesOf()

    /**
     * The command for a value of [values], or for a value that [accepts] takes. Another value is a bug: no other text
     * reaches the shell.
     */
    fun command(value: T): String {
        require(accepts?.invoke(value) ?: values.any { equal(it, value) }) { "$name has no value $value" }
        return commandOf(value)
    }

    fun read(settings: (String) -> String?): T? = readWith(settings)

    fun matches(asked: T, read: T): Boolean = equal(asked, read)

    /** The output that the command of [value] must print, or null when the output does not matter. */
    fun expectedOutput(value: T): String? = outputOf?.invoke(value)

    /** The place of [value] in [values]. Null when a table has no such value. A slider always has a place. */
    fun indexOf(value: T): Int? {
        val all = values
        if (distance != null) return all.indices.minByOrNull { distance.invoke(all[it], value) }
        return all.indexOfFirst { equal(it, value) }.takeIf { it >= 0 }
    }
}

object DeviceFunctionTable {
    const val SliderPlaces = 21
    private const val SET = "settings put system"
    const val Cpu = "CPU"
    const val Gpu = "GPU"
    const val XboxStyle = 0
    const val RetroStyle = 1

    val LedColours = listOf("ffffff", "ffff00", "ff6700", "ff008c", "ff0000", "0000ff", "00ff00")

    private fun text(settings: (String) -> String?, key: String): String? = settings(key)?.trim()?.ifEmpty { null }

    private fun number(settings: (String) -> String?, key: String): Int? = text(settings, key)?.toIntOrNull()

    private fun places(place: (Int) -> Int): List<Int> = List(SliderPlaces, place)

    private fun gap(a: Number, b: Number) = abs(a.toDouble() - b.toDouble())

    val PerformanceMode = DeviceFunction(
        name = "performance_mode",
        readKey = VendorKeys.PerformanceMode,
        valuesOf = { listOf(0, 1, 2) },
        commandOf = {
            "$SET ${VendorKeys.PerformanceMode} $it && setprop ${VendorKeys.PerformanceProperty} $it" +
                " && getprop ${VendorKeys.PerformanceProperty}"
        },
        readWith = { number(it, VendorKeys.PerformanceMode) },
        outputOf = { it.toString() },
    )

    val FanMode = DeviceFunction(
        name = "fan_mode",
        readKey = VendorKeys.FanMode,
        valuesOf = { listOf(0, 1, 4, 5, 6) },
        commandOf = { "$SET ${VendorKeys.FanMode} $it" },
        readWith = { settings ->
            if (text(settings, VendorKeys.FanMode) == null) 1 else number(settings, VendorKeys.FanMode)
        },
    )

    /** A number over 100 is a raw duty from 0 to 50000, and 25000 is the speed 0. */
    val FanSpeed = DeviceFunction(
        name = "fan_speed",
        readKey = VendorKeys.FanSpeed,
        valuesOf = { places { it * 5 } },
        commandOf = { "$SET ${VendorKeys.FanSpeed} $it" },
        readWith = { settings ->
            if (text(settings, VendorKeys.FanSpeed) == null) {
                0
            } else {
                number(settings, VendorKeys.FanSpeed)?.let { n -> if (n > 100) ((n - 25000) / 250).coerceIn(0, 100) else n }
            }
        },
        distance = ::gap,
    )

    val FanSource = DeviceFunction(
        name = "fan_source",
        readKey = VendorKeys.FanSource,
        valuesOf = { listOf(Cpu, Gpu) },
        commandOf = { "$SET ${VendorKeys.FanSource} $it" },
        readWith = { text(it, VendorKeys.FanSource) ?: Cpu },
    )

    val LedsOn = DeviceFunction(
        name = "leds_on",
        readKey = VendorKeys.LedsOn,
        valuesOf = { listOf(false, true) },
        commandOf = { "$SET ${VendorKeys.LedsOn} ${if (it) "1,1" else "0,0"}" },
        readWith = { settings -> text(settings, VendorKeys.LedsOn)?.let { '1' in it } },
    )

    private val colourDigits = Regex("[0-9a-fA-F]{6}$")

    val LedColour = DeviceFunction(
        name = "led_colour",
        readKey = VendorKeys.LedColour,
        valuesOf = { LedColours },
        commandOf = { "$SET ${VendorKeys.LedColour} '#ff$it,#ff$it'" },
        accepts = StickColour::isColour,
        readWith = { settings ->
            text(settings, VendorKeys.LedColour)?.substringBefore(',')?.trim()
                ?.let { colourDigits.find(it)?.value?.lowercase(Locale.ROOT) }
        },
    )

    val LedBrightness = DeviceFunction(
        name = "led_brightness",
        readKey = VendorKeys.LedBrightness,
        valuesOf = { List(SliderPlaces) { it / 20.0 } },
        commandOf = { "$SET ${VendorKeys.LedBrightness} ${String.format(Locale.ROOT, "%.2f", it)}" },
        readWith = { text(it, VendorKeys.LedBrightness)?.toDoubleOrNull() },
        equal = { a, b -> abs(a - b) < 0.01 },
        distance = ::gap,
    )

    val ChargeLimit = onOff("charge_limit", VendorKeys.ChargeLimit)

    val ChargeSeparation = onOff("charge_separation", VendorKeys.ChargeSeparation)

    private fun onOff(name: String, key: String) = DeviceFunction(
        name = name,
        readKey = key,
        valuesOf = { listOf(false, true) },
        commandOf = { "$SET $key ${if (it) 1 else 0}" },
        readWith = { settings ->
            when (number(settings, key)) {
                1 -> true
                0 -> false
                else -> null
            }
        },
    )

    /** The values are 60 and the highest rate of the display. The system gives the highest rate as `120.00001`. */
    fun refreshRate(highestRate: () -> Float) = DeviceFunction(
        name = "refresh_rate",
        readKey = VendorKeys.PeakRefreshRate,
        valuesOf = { listOf(60, highestRate().roundToInt()).distinct() },
        commandOf = { rate ->
            val text = if (rate == 60) "60.0" else highestRate().toString()
            "$SET ${VendorKeys.MinRefreshRate} $text && $SET ${VendorKeys.PeakRefreshRate} $text"
        },
        readWith = { text(it, VendorKeys.PeakRefreshRate)?.toFloatOrNull()?.roundToInt() },
    )

    /** The style 0 is Xbox, and the style 1 is Retro. */
    val ControllerStyle = DeviceFunction(
        name = "controller_style",
        readKey = VendorKeys.ControllerStyle,
        valuesOf = { listOf(XboxStyle, RetroStyle) },
        commandOf = { style ->
            val flip = if (style == XboxStyle) 1 else 0
            "$SET ${VendorKeys.ControllerStyle} $style && $SET ${VendorKeys.FlipButtonLayout} $flip" +
                " && $SET ${VendorKeys.NoCreateGamepadButtonLayout} 0"
        },
        readWith = { number(it, VendorKeys.ControllerStyle) },
    )

    /** 0 Analog, 1 Digital, 2 Both. */
    val TriggerMode = DeviceFunction(
        name = "trigger_mode",
        readKey = VendorKeys.TriggerMode,
        valuesOf = { listOf(0, 1, 2) },
        commandOf = { "$SET ${VendorKeys.TriggerMode} $it" },
        readWith = { settings ->
            if (text(settings, VendorKeys.TriggerMode) == null) 2 else number(settings, VendorKeys.TriggerMode)
        },
    )

    /** [bootId] names this start of the console: a limit of an earlier start is gone. */
    fun cpuLimit(bootId: () -> String?) = DeviceFunction(
        name = "cpu_limit",
        readKey = VendorKeys.CpuLimit,
        valuesOf = { ClockLimits.CpuValues },
        commandOf = ClockLimits::cpuCommand,
        readWith = { ClockLimits.read(it(VendorKeys.CpuLimit), bootId()) },
    )

    fun gpuLimit(bootId: () -> String?) = DeviceFunction(
        name = "gpu_limit",
        readKey = VendorKeys.GpuLimit,
        valuesOf = { ClockLimits.GpuValues },
        commandOf = ClockLimits::gpuCommand,
        readWith = { ClockLimits.read(it(VendorKeys.GpuLimit), bootId()) },
    )

    /** Place n writes 1 + 254 x n / 20, rounded. The display ignores a write of 0, so the Hub never writes it. */
    fun brightnessValue(place: Int): Int = 1 + (254 * place + 10) / 20

    val ScreenBrightness = DeviceFunction(
        name = "screen_brightness",
        readKey = VendorKeys.ScreenBrightness,
        valuesOf = { places(::brightnessValue) },
        commandOf = { "$SET ${VendorKeys.ScreenBrightness} $it" },
        readWith = { number(it, VendorKeys.ScreenBrightness) },
        distance = ::gap,
    )
}
