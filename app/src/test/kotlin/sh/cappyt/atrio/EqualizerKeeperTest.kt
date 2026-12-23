package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.device.VendorSource

@OptIn(ExperimentalCoroutinesApi::class)
class EqualizerKeeperTest {
    private val keys = MutableStateFlow(mapOf<String, String>())
    private val vendor = object : VendorSource {
        override fun read(key: String): String? = keys.value[key]
        override fun observe(key: String): Flow<String?> = keys.map { it[key] }
    }

    private class Fake(val onControl: () -> Unit) : SoundEffect {
        override val bands = listOf(250, 1000)
        override val range = -1500..1500
        var control = true
        var dead = false
        var levels: List<Int>? = null
        var released = false

        override fun hasControl() = if (dead) error("dead") else control

        override fun apply(levels: List<Int>) {
            this.levels = levels
        }

        override fun release() {
            released = true
        }
    }

    private val made = mutableListOf<Fake>()
    private val keeper = EqualizerKeeper(vendor) { onControl -> Fake(onControl).also { made += it } }

    private fun TestScope.start(vararg stored: Pair<String, String>) = backgroundScope.launch {
        keys.value = mapOf(*stored)
        keeper.run()
    }.also { runCurrent() }

    @Test
    fun offHoldsNoEffect() = runTest {
        start("atrio_equalizer_preset" to "2")
        assertEquals(0, made.size)
        keys.value += "atrio_equalizer" to "1"
        runCurrent()
        assertEquals(listOf(750, 0), made.single().levels)
        keys.value += "atrio_equalizer" to "0"
        runCurrent()
        assertTrue(made.single().released)
    }

    @Test
    fun aChangeWritesTheSameEffectAgain() = runTest {
        start("atrio_equalizer" to "1", "atrio_equalizer_preset" to "7")
        assertEquals(listOf(0, 0), made.single().levels)
        keys.value += "atrio_equalizer_curve" to "0,0,0,10,0,-10,0,0,0,0"
        runCurrent()
        assertEquals(listOf(1500, -1500), made.single().levels)
    }

    @Test
    fun anotherAppKeepsTheSoundAndTheBandsReturnAfterIt() = runTest {
        start("atrio_equalizer" to "1", "atrio_equalizer_preset" to "2")
        val fake = made.single()
        fake.control = false
        fake.levels = null
        fake.onControl()
        runCurrent()
        assertTrue(keeper.heldByAnother.value)
        assertEquals(null, fake.levels)
        fake.control = true
        fake.onControl()
        runCurrent()
        assertFalse(keeper.heldByAnother.value)
        assertEquals(listOf(750, 0), fake.levels)
    }

    @Test
    fun aDeadEffectIsReplacedAndTheStopReleasesTheLastOne() = runTest {
        val job = start("atrio_equalizer" to "1")
        made.single().dead = true
        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(2, made.size)
        assertTrue(made.first().released)
        job.cancel()
        runCurrent()
        assertTrue(made.last().released)
    }
}
