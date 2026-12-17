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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.BuildConfig

class Feedback(
    context: Context,
    sounds: Flow<Boolean>,
    haptics: Flow<Boolean>,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
) : AutoCloseable {
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val tracks = Sound.entries.associateWith(::track)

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

    override fun close() {
        scope.cancel()
        tracks.values.forEach(AudioTrack::release)
    }

    internal fun soundPlays(): Int = soundCount.get()

    internal fun hapticPlays(): Int = hapticCount.get()

    internal fun playState(sound: Sound): Int = tracks.getValue(sound).playState

    private fun play(sound: Sound) {
        if (!soundsOn) return
        val track = tracks.getValue(sound)
        synchronized(track) {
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

    private fun track(sound: Sound): AudioTrack {
        val samples = Synthesis.render(sound)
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
