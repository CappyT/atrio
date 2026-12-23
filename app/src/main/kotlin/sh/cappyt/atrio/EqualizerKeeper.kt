package sh.cappyt.atrio

import android.media.audiofx.Equalizer
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSource
import sh.cappyt.atrio.driver.EqualizerRules

/** The equalizer on the sound of all apps. Each call throws a [RuntimeException] when the effect is dead. */
interface SoundEffect {
    /** The centre of each band in Hz. */
    val bands: List<Int>

    /** The range of a band in millibel. */
    val range: IntRange

    /** False while another app with a higher priority holds the equalizer. */
    fun hasControl(): Boolean

    fun apply(levels: List<Int>)

    fun release()
}

/** Holds the effect only while the equalizer is on. [open] gets a call back for each change of the control. */
@OptIn(ExperimentalCoroutinesApi::class)
class EqualizerKeeper(private val vendor: VendorSource, private val open: (onControl: () -> Unit) -> SoundEffect) {
    private val lost = MutableStateFlow(false)

    /** True while the equalizer is on and another app holds the sound. */
    val heldByAnother: StateFlow<Boolean> = lost

    suspend fun run() {
        val control = MutableStateFlow(0)
        var effect: SoundEffect? = null
        fun close() {
            try {
                effect?.release()
            } catch (_: RuntimeException) {
            }
            effect = null
        }
        val keys = combine(
            vendor.observe(VendorKeys.Equalizer), vendor.observe(VendorKeys.EqualizerPreset), vendor.observe(VendorKeys.EqualizerCurve),
        ) { on, preset, own ->
            if (on?.trim() == "1") EqualizerRules.gains(preset?.trim()?.toIntOrNull() ?: EqualizerRules.Presets.first(), own) else null
        }
        try {
            combine(keys, control, ::Pair).distinctUntilChanged().collectLatest { (gains, _) ->
                if (gains == null) {
                    close()
                    lost.value = false
                    return@collectLatest
                }
                // The audio server can die with the effect. The next turn then makes a new one.
                while (true) {
                    // The delay stays outside: a cancellation is a RuntimeException too.
                    val wait = try {
                        val live = effect ?: open { control.update { it + 1 } }.also { effect = it }
                        lost.value = !live.hasControl()
                        if (!lost.value) {
                            live.apply(live.bands.map { EqualizerRules.level(gains, it, live.range.first, live.range.last) })
                        }
                        30.seconds
                    } catch (_: RuntimeException) {
                        close()
                        2.seconds
                    }
                    delay(wait)
                }
            }
        } finally {
            close()
            lost.value = false
        }
    }
}

/** Session 0 is the mix of all apps. The priority is the one of the vendor, so an equalizer app of the owner wins. */
class AndroidEqualizer(onControl: () -> Unit) : SoundEffect {
    private val effect = Equalizer(-1, 0).also { it.setControlStatusListener { _, _ -> onControl() } }

    override val bands: List<Int> = List(effect.numberOfBands.toInt()) { effect.getCenterFreq(it.toShort()) / 1000 }
    override val range: IntRange = effect.bandLevelRange.let { it[0]..it[1] }

    // A dead effect answers "no control" too. A read of a level throws on it, and works while another app has the control.
    override fun hasControl(): Boolean {
        if (effect.hasControl()) return true
        effect.getBandLevel(0)
        return false
    }

    override fun apply(levels: List<Int>) {
        levels.forEachIndexed { band, level -> effect.setBandLevel(band.toShort(), level.toShort()) }
        if (!effect.enabled) effect.setEnabled(true)
    }

    override fun release() = effect.release()
}
