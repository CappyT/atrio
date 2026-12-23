package sh.cappyt.atrio.driver

import kotlin.math.abs
import kotlin.math.ln

/** The gains of the equalizer, from -[MaxGain] to [MaxGain], at ten frequencies. */
object EqualizerRules {
    const val MaxGain = 10
    const val OwnPreset = 7
    val Frequencies = listOf(32, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)

    private val presets: Map<Int, List<Int>> = mapOf(
        1 to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        2 to listOf(0, 0, 0, 5, 4, 0, -1, -1, -1, -1),
        3 to listOf(0, 0, 0, 2, 1, -1, -2, -2, -3, -5),
        4 to listOf(0, 0, 0, 5, 4, 1, -1, 1, 4, 5),
        5 to listOf(0, 0, 0, -1, 0, 1, 4, 2, 0, 2),
        6 to listOf(0, 0, 0, -2, 0, 1, 0, 1, 4, 5),
    )
    val Presets: List<Int> = presets.keys.toList() + OwnPreset

    fun own(text: String?): List<Int> {
        val gains = text?.split(',')?.map { it.trim().toIntOrNull() ?: return Flat } ?: return Flat
        return if (gains.size == Frequencies.size && gains.all { it in -MaxGain..MaxGain }) gains else Flat
    }

    fun gains(preset: Int?, own: String?): List<Int> = if (preset == OwnPreset) own(own) else presets[preset] ?: Flat

    /** The level in millibel of a band with the centre [hertz]. [lowest] and [highest] are the range of the effect. */
    fun level(gains: List<Int>, hertz: Int, lowest: Int, highest: Int): Int {
        val nearest = Frequencies.indices.minBy { abs(ln(Frequencies[it].toDouble()) - ln(hertz.coerceAtLeast(1).toDouble())) }
        val gain = gains[nearest]
        return if (gain >= 0) highest * gain / MaxGain else lowest * -gain / MaxGain
    }

    private val Flat: List<Int> get() = List(Frequencies.size) { 0 }
}
