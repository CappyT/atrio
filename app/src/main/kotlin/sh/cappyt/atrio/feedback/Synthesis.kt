package sh.cappyt.atrio.feedback

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

enum class Sound(
    internal val wave: Wave,
    internal val notes: List<Double>,
    internal val together: Boolean,
    val millis: Int,
) {
    FocusMove(Wave.Sine, listOf(1320.0), false, 45),
    Confirm(Wave.Triangle, listOf(880.0, 1320.0), false, 90),
    Back(Wave.Triangle, listOf(660.0, 440.0), false, 90),
    PageOpen(Wave.Sine, listOf(660.0, 990.0), true, 120),
}

internal enum class Wave {
    Sine,
    Triangle,
    ;

    fun at(phase: Double): Double = when (this) {
        Sine -> sin(2 * Math.PI * phase)
        Triangle -> 4 * abs(phase + 0.75 - floor(phase + 0.75) - 0.5) - 1
    }
}

object Synthesis {
    const val SAMPLE_RATE = 48_000
    const val PEAK = 0.5
    private const val ATTACK_MILLIS = 4

    fun length(sound: Sound): Int = SAMPLE_RATE * sound.millis / 1000

    /** Renders the sound as mono 16 bit PCM. The note change of a two-note sound keeps the phase. */
    fun render(sound: Sound): ShortArray {
        val length = length(sound)
        val attack = SAMPLE_RATE * ATTACK_MILLIS / 1000
        val decay = length / 4.0
        val voices = if (sound.together) sound.notes.size else 1
        val phase = DoubleArray(voices)
        val raw = DoubleArray(length)
        for (i in 0 until length) {
            val sequential = sound.notes[i * sound.notes.size / length]
            var sum = 0.0
            for (voice in 0 until voices) {
                sum += sound.wave.at(phase[voice])
                val frequency = if (sound.together) sound.notes[voice] else sequential
                phase[voice] = (phase[voice] + frequency / SAMPLE_RATE) % 1.0
            }
            val envelope = if (i < attack) i.toDouble() / attack else exp(-(i - attack) / decay)
            raw[i] = sum * envelope
        }
        val scale = PEAK * Short.MAX_VALUE / raw.maxOf { abs(it) }
        return ShortArray(length) { (raw[it] * scale).roundToInt().toShort() }.also { it[length - 1] = 0 }
    }
}
