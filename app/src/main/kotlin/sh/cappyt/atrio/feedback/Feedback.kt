package sh.cappyt.atrio.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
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
 *
 * The calls of the tracks and of the vibrator run on one thread, in the order of the presses, so the caller never
 * waits for them. A restart of a fast track that plays stalls for 20 to 95 ms (measured), so the focus move sound has
 * two tracks. A start of a track while the fast mixer sleeps takes about 100 ms, so a silent loop keeps the output
 * awake for [IDLE_LOOP_MILLIS] after each sound and after [acquire]. The loop asks for a fast track and gets a normal
 * track on this device, because the five tracks of the sounds are built first and take the five fast tracks.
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
    private val player = HandlerThread("atrio-sound", Process.THREAD_PRIORITY_AUDIO).apply { start() }
    private val sounder = Handler(player.looper)

    @Volatile private var tracks = emptyMap<Sound, List<AudioTrack>>()

    @Volatile private var soundsOn = false

    @Volatile private var hapticsOn = false
    private val soundCount = AtomicInteger()
    private val hapticCount = AtomicInteger()
    private val turns = HashMap<Sound, Int>()
    private val window = IdleLoop(IDLE_LOOP_MILLIS, SystemClock::uptimeMillis, ::startLoop, ::stopLoop)
    private val expire = Runnable { window.expire() }

    @Volatile private var idleLoop: AudioTrack? = null

    private val slowestStart = AtomicLong()
    private val lateStarts = AtomicInteger()

    init {
        scope.launch {
            sounds.collect {
                soundsOn = it
                // The setting can arrive after the tracks are built: the post of acquire then found it off.
                sounder.post { if (soundsOn) touchLoop() else endLoop() }
            }
        }
        scope.launch { haptics.collect { hapticsOn = it } }
    }

    fun focusMove() = timed("focusMove") {
        play(Sound.FocusMove)
        vibrate("tick", VibrationEffect.EFFECT_TICK)
    }

    fun confirm() = timed("confirm") {
        play(Sound.Confirm)
        vibrate("click", VibrationEffect.EFFECT_CLICK)
    }

    fun back() = timed("back") { play(Sound.Back) }

    fun pageOpen() = timed("pageOpen") { play(Sound.PageOpen) }

    /** Builds the tracks off the calling thread. A sound that is asked for before they are ready does not play. */
    fun acquire() {
        synchronized(lock) {
            if (wanted) return
            wanted = true
            building = scope.launch(Dispatchers.Default) {
                val built = samples.mapValues { (sound, wave) -> List(trackCount(sound)) { track(wave) } }
                val loop = silentLoop()
                val installed = synchronized(lock) {
                    (wanted && tracks.isEmpty()).also {
                        if (it) {
                            tracks = built
                            idleLoop = loop
                        }
                    }
                }
                if (installed) {
                    sounder.post { if (soundsOn) touchLoop() }
                } else {
                    built.values.flatten().forEach(AudioTrack::release)
                    loop.release()
                }
            }
        }
    }

    /** Releases the tracks and their fast mixer slots. The release runs after the sounds that are already asked for. */
    fun release() {
        val (old, loop) = synchronized(lock) {
            wanted = false
            building?.cancel()
            building = null
            tracks.also { tracks = emptyMap() } to idleLoop.also { idleLoop = null }
        }
        sounder.post {
            endLoop()
            loop?.release()
        }
        old.values.flatten().forEach { track -> sounder.post(track::release) }
    }

    override fun close() {
        scope.cancel()
        release()
        player.quitSafely()
    }

    internal fun soundPlays(): Int = soundCount.get()

    internal fun hapticPlays(): Int = hapticCount.get()

    /** The longest time from the call that asks for a sound to the return of `play`, in microseconds. */
    internal fun slowestStartMicros(): Long = slowestStart.get() / 1000

    /** The number of sounds that started more than [LATE_START_MILLIS] ms after their call. */
    internal fun lateStarts(): Int = lateStarts.get()

    internal fun resetStartStats() {
        slowestStart.set(0)
        lateStarts.set(0)
    }

    internal fun playState(sound: Sound): Int? = tracks[sound]?.maxOfOrNull { it.playState }

    /** Returns when each sound and each haptic that was asked for before the call has started. */
    internal fun settle() {
        val done = CountDownLatch(1)
        sounder.post(done::countDown)
        done.await()
    }

    internal fun hasTracks(): Boolean = tracks.isNotEmpty()

    internal fun idleLoopPlaying(): Boolean = idleLoop?.playState == AudioTrack.PLAYSTATE_PLAYING

    private fun play(sound: Sound) {
        if (!soundsOn) return
        val asked = System.nanoTime()
        sounder.post { start(sound, asked) }
    }

    private fun start(sound: Sound, asked: Long) {
        val list = tracks[sound] ?: return
        touchLoop()
        val turn = turns.getOrDefault(sound, 0)
        turns[sound] = turn + 1
        val track = list[turn % list.size]
        val began = System.nanoTime()
        track.stop()
        val reload = track.reloadStaticData()
        if (reload != AudioTrack.SUCCESS) {
            if (BuildConfig.DEBUG) Log.d(TAG, "reload failed ${sound.name} code=$reload")
            return
        }
        track.play()
        soundCount.incrementAndGet()
        val delay = System.nanoTime() - asked
        slowestStart.accumulateAndGet(delay, ::maxOf)
        if (delay > LATE_START_MILLIS * 1_000_000) lateStarts.incrementAndGet()
        if (BuildConfig.DEBUG) Log.d(TAG, "sound ${sound.name} ${(System.nanoTime() - began) / 1000}us delay=${delay / 1000}us")
    }

    private inline fun timed(name: String, call: () -> Unit) {
        if (!BuildConfig.DEBUG) return call()
        val began = System.nanoTime()
        call()
        Log.d(TAG, "call $name ${(System.nanoTime() - began) / 1000}us")
    }

    private fun touchLoop() {
        if (idleLoop == null) return
        window.touch()
        sounder.removeCallbacks(expire)
        sounder.postDelayed(expire, IDLE_LOOP_MILLIS)
    }

    private fun endLoop() {
        sounder.removeCallbacks(expire)
        window.cancel()
    }

    private fun startLoop() {
        val loop = idleLoop ?: return
        loop.reloadStaticData()
        loop.setLoopPoints(0, LOOP_FRAMES, -1)
        loop.play()
        if (BuildConfig.DEBUG) Log.d(TAG, "loop start")
    }

    private fun stopLoop() {
        idleLoop?.stop()
        if (BuildConfig.DEBUG) Log.d(TAG, "loop stop")
    }

    /** A sound that repeats fast has two tracks, used in turn: the next press does not stop the track that plays. */
    private fun trackCount(sound: Sound) = if (sound == Sound.FocusMove) 2 else 1

    private fun vibrate(name: String, effect: Int) {
        if (!hapticsOn) return
        sounder.post {
            vibrator.vibrate(VibrationEffect.createPredefined(effect))
            hapticCount.incrementAndGet()
            if (BuildConfig.DEBUG) Log.d(TAG, "haptic $name")
        }
    }

    private fun silentLoop(): AudioTrack = track(ShortArray(LOOP_FRAMES))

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

    internal companion object {
        const val LATE_START_MILLIS = 20

        /** How long the silent loop plays after a sound or after [acquire]. */
        const val IDLE_LOOP_MILLIS = 10_000L
        private const val LOOP_FRAMES = Synthesis.SAMPLE_RATE / 10
        private const val TAG = "AtrioFeedback"
    }
}
