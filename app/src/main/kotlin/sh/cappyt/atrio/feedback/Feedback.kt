package sh.cappyt.atrio.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.BuildConfig

/**
 * Sounds and haptics. The sounds are rendered once. The audio tracks exist only between [acquire] and [release]:
 * a track of the low-latency kind takes one of the few fast mixer slots of the device, and a game in front needs them.
 */
class Feedback(
    context: Context,
    sounds: Flow<Boolean>,
    haptics: Flow<Boolean>,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
) : AutoCloseable {
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val samples = Sound.entries.associateWith(Synthesis::render)
    private val lock = Any()
    private var wanted = false
    private var building: Job? = null

    @Volatile private var tracks = emptyMap<Sound, AudioTrack>()

    @Volatile private var soundsOn = false

    @Volatile private var hapticsOn = false
    private val soundCount = AtomicInteger()
    private val hapticCount = AtomicInteger()

    init {
        scope.launch { sounds.collect { soundsOn = it } }
        scope.launch { haptics.collect { hapticsOn = it } }
    }

    fun focusMove() {
        play(Sound.FocusMove)
        vibrate("tick", VibrationEffect.EFFECT_TICK)
    }

    fun confirm() {
        play(Sound.Confirm)
        vibrate("click", VibrationEffect.EFFECT_CLICK)
    }

    fun back() = play(Sound.Back)

    fun pageOpen() = play(Sound.PageOpen)

    /** Builds the tracks off the calling thread. A sound that is asked for before they are ready does not play. */
    fun acquire() {
        synchronized(lock) {
            if (wanted) return
            wanted = true
            building = scope.launch(Dispatchers.Default) {
                val built = samples.mapValues { track(it.value) }
                synchronized(lock) {
                    if (wanted && tracks.isEmpty()) tracks = built else built.values.forEach(AudioTrack::release)
                }
            }
        }
    }

    /** Releases the tracks and their fast mixer slots. */
    fun release() {
        synchronized(lock) {
            wanted = false
            building?.cancel()
            building = null
            tracks.values.forEach(AudioTrack::release)
            tracks = emptyMap()
        }
    }

    override fun close() {
        scope.cancel()
        release()
    }

    internal fun soundPlays(): Int = soundCount.get()

    internal fun hapticPlays(): Int = hapticCount.get()

    internal fun playState(sound: Sound): Int? = synchronized(lock) { tracks[sound]?.playState }

    internal fun hasTracks(): Boolean = tracks.isNotEmpty()

    private fun play(sound: Sound) {
        if (!soundsOn) return
        synchronized(lock) {
            val track = tracks[sound] ?: return
            track.stop()
            if (track.reloadStaticData() != AudioTrack.SUCCESS) return
            track.play()
        }
        soundCount.incrementAndGet()
        if (BuildConfig.DEBUG) Log.d(TAG, "sound ${sound.name}")
    }

    private fun vibrate(name: String, effect: Int) {
        if (!hapticsOn) return
        vibrator.vibrate(VibrationEffect.createPredefined(effect))
        hapticCount.incrementAndGet()
        if (BuildConfig.DEBUG) Log.d(TAG, "haptic $name")
    }

    private fun track(samples: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(Synthesis.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        track.write(samples, 0, samples.size)
        return track
    }

    private companion object {
        const val TAG = "AtrioFeedback"
    }
}
