package sh.cappyt.atrio.feedback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SynthesisTest {
    private val peak = Synthesis.PEAK * Short.MAX_VALUE

    private fun power(samples: List<Short>, frequency: Double): Double {
        var re = 0.0
        var im = 0.0
        samples.forEachIndexed { i, s ->
            val angle = 2 * PI * frequency * i / Synthesis.SAMPLE_RATE
            re += s * cos(angle)
            im += s * sin(angle)
        }
        return re * re + im * im
    }

    private fun dominant(samples: List<Short>, candidates: List<Double>) =
        candidates.maxBy { power(samples, it) }

    @Test
    fun lengthInSamples() {
        val expected = mapOf(
            Sound.FocusMove to 2160,
            Sound.Confirm to 4320,
            Sound.Back to 4320,
            Sound.PageOpen to 5760,
        )
        for (sound in Sound.entries) assertEquals(expected.getValue(sound), Synthesis.render(sound).size, sound.name)
    }

    @Test
    fun peakIsHalfOfFullScale() {
        for (sound in Sound.entries) {
            val max = Synthesis.render(sound).maxOf { abs(it.toInt()) }
            assertTrue(abs(max - peak) <= peak * 0.01, "${sound.name} peak $max")
        }
    }

    @Test
    fun noSampleIsOverThePeak() {
        for (sound in Sound.entries) {
            assertTrue(Synthesis.render(sound).all { abs(it.toInt()) <= 16384 }, sound.name)
        }
    }

    @Test
    fun firstAndLastSampleAreSilent() {
        for (sound in Sound.entries) {
            val samples = Synthesis.render(sound)
            assertEquals(0, samples.first().toInt(), sound.name)
            assertEquals(0, samples.last().toInt(), sound.name)
        }
    }

    @Test
    fun singleNoteHoldsItsFrequency() {
        val samples = Synthesis.render(Sound.FocusMove).toList()
        assertEquals(1320.0, dominant(samples, listOf(660.0, 990.0, 1320.0, 1650.0)))
    }

    @Test
    fun twoNoteSoundChangesNoteAtHalfOfItsLength() {
        val expected = mapOf(
            Sound.Confirm to (880.0 to 1320.0),
            Sound.Back to (660.0 to 440.0),
        )
        for ((sound, notes) in expected) {
            val samples = Synthesis.render(sound).toList()
            val half = samples.size / 2
            val candidates = listOf(notes.first, notes.second)
            assertEquals(notes.first, dominant(samples.subList(0, half), candidates), "${sound.name} first half")
            assertEquals(notes.second, dominant(samples.subList(half, samples.size), candidates), "${sound.name} second half")
        }
    }

    @Test
    fun pageOpenHoldsBothNotesTogether() {
        val samples = Synthesis.render(Sound.PageOpen).toList()
        val half = samples.size / 2
        for (part in listOf(samples.subList(0, half), samples.subList(half, samples.size))) {
            val both = minOf(power(part, 660.0), power(part, 990.0))
            assertTrue(both > 10 * power(part, 800.0))
        }
    }
}
