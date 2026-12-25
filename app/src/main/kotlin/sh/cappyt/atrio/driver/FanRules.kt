package sh.cappyt.atrio.driver

import sh.cappyt.atrio.device.FanCurve

/** What the fan nodes get. [nextTick] is the time to the next order in ms, or null while the fan rests. */
data class FanOrder(val state: Int, val duty: Int, val nextTick: Long?)

/** The fan rules of the vendor driver, with a guard for heat and for a temperature that does not read. */
object FanRules {
    const val Off = 0
    const val Quiet = 1
    const val Smart = 4
    const val Sport = 5
    const val Custom = 6

    const val MaxDuty = 50_000
    const val SportDuty = 25_000
    private const val QUIET_DUTY = 12_000
    private const val DEFAULT_SPEED = 25_000

    /** From this mean temperature of the CPU or of the GPU on, the fan runs with [SportDuty] at least, in every mode. */
    const val HotDegrees = 90.0

    /** The duty of Smart. The formula in Float and the percent with no fraction are those of the vendor driver. */
    fun smart(degrees: Double?, shares: FanCurve = FanCurve.Default): Int {
        val curve = FanCurve.Degrees.zip(shares.shares)
        if (degrees == null || degrees.isNaN()) return SportDuty
        if (degrees < curve.first().first) return 0
        val above = curve.firstOrNull { degrees <= it.first } ?: return MaxDuty
        val below = curve.lastOrNull { it.first < above.first } ?: above
        val slope = if (above == below) 0f else (above.second - below.second).toFloat() / (above.first - below.first)
        val percent = degrees.toFloat() * slope + (below.second - below.first * slope)
        return MaxDuty / 100 * percent.toInt()
    }

    /** `fan_speed` from 0 to 100 is a share of the upper half. Another value is a raw duty. */
    fun custom(speed: Int?): Int {
        val value = speed ?: DEFAULT_SPEED
        return if (value in 0..100) SportDuty + SportDuty * value / 100 else value.coerceIn(0, MaxDuty)
    }

    fun duty(mode: Int, speed: Int?, curve: FanCurve, degrees: () -> Double?): Int = when (mode) {
        Off -> 0
        Quiet -> QUIET_DUTY
        Sport -> SportDuty
        Custom -> custom(speed)
        else -> smart(degrees(), curve)
    }
}

/**
 * What decides the fan. [mode], [speed] and [source] are the stored keys, null when they are absent or do not parse.
 * [smartForCharge] is true from the start of a charge until its end or until the owner changes the mode. It counts only
 * while [chargeSmart], the choice of the owner, is true.
 */
data class FanMachine(
    val mode: Int? = null,
    val speed: Int? = null,
    val source: String? = null,
    val curve: FanCurve = FanCurve.Default,
    val screenOn: Boolean = true,
    val charging: Boolean = false,
    val smartForCharge: Boolean = false,
    val chargeSmart: Boolean = true,
) {
    fun withKeys(mode: Int?, speed: Int?, source: String?, curve: FanCurve = FanCurve.Default): FanMachine = copy(
        mode = mode,
        speed = speed,
        source = source,
        curve = curve,
        smartForCharge = smartForCharge && mode == this.mode && speed == this.speed,
    )

    fun withCharging(on: Boolean): FanMachine =
        if (on == charging) this else copy(charging = on, smartForCharge = on)

    /** The order for this moment. [temperature] gives the mean of the zones `cpu` or `gpu`. */
    fun order(temperature: (String) -> Double?): FanOrder {
        if (!screenOn && !charging) return FanOrder(0, 0, null)
        val active = if (smartForCharge && chargeSmart) FanRules.Smart else mode ?: FanRules.Quiet
        val zones = if (source == null || source == "CPU") CPU else GPU
        val degrees = mapOf(CPU to temperature(CPU), GPU to temperature(GPU))
        val asked = FanRules.duty(active, speed, curve) { degrees[zones] }
        val hot = degrees.values.any { it != null && it >= FanRules.HotDegrees }
        val duty = if (hot) maxOf(asked, FanRules.SportDuty) else asked
        val fixed = active == FanRules.Off || active == FanRules.Quiet || active == FanRules.Sport || active == FanRules.Custom
        return FanOrder(
            state = if (active == FanRules.Off && !hot) 0 else 1,
            duty = duty,
            nextTick = if (fixed) FIXED_TICK else SMART_TICK,
        )
    }

    companion object {
        const val CPU = "cpu"
        const val GPU = "gpu"
        private const val SMART_TICK = 4_000L
        private const val FIXED_TICK = 10_000L
    }
}
