package sh.cappyt.atrio.feedback

import android.content.Context
import android.media.AudioTrack
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val sounds = MutableStateFlow(false)
    private val haptics = MutableStateFlow(false)
    private val feedback = Feedback(context, sounds, haptics)

    @After
    fun release() = feedback.close()

    private fun acquired() {
        feedback.acquire()
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!feedback.hasTracks() && System.nanoTime() < deadline) Thread.sleep(20)
        assertTrue("the tracks are ready", feedback.hasTracks())
    }

    @Test
    fun deviceSupportsTheTickAndClickEffects() {
        val vibrator = context.getSystemService(Vibrator::class.java)
        val all = vibrator.areAllEffectsSupported(VibrationEffect.EFFECT_TICK, VibrationEffect.EFFECT_CLICK)
        val each = vibrator.areEffectsSupported(VibrationEffect.EFFECT_TICK, VibrationEffect.EFFECT_CLICK)
        Log.i("AtrioHaptics", "hasVibrator=${vibrator.hasVibrator()} amplitude=${vibrator.hasAmplitudeControl()} all=$all each=${each.toList()}")
        assertEquals(Vibrator.VIBRATION_EFFECT_SUPPORT_YES, all)
        assertEquals(listOf(Vibrator.VIBRATION_EFFECT_SUPPORT_YES, Vibrator.VIBRATION_EFFECT_SUPPORT_YES), each.toList())
    }

    @Test
    fun soundsPlayOnlyWhileTheSwitchIsOn() {
        acquired()
        feedback.focusMove()
        feedback.confirm()
        feedback.back()
        feedback.pageOpen()
        assertEquals(0, feedback.soundPlays())

        sounds.value = true
        feedback.focusMove()
        feedback.confirm()
        feedback.back()
        feedback.pageOpen()
        feedback.settle()
        assertEquals(4, feedback.soundPlays())
        for (sound in Sound.entries) assertEquals(sound.name, AudioTrack.PLAYSTATE_PLAYING, feedback.playState(sound))

        feedback.focusMove()
        feedback.settle()
        assertEquals(5, feedback.soundPlays())
        assertEquals(AudioTrack.PLAYSTATE_PLAYING, feedback.playState(Sound.FocusMove))
        assertEquals(0, feedback.hapticPlays())
    }

    @Test
    fun hapticsPlayOnlyWhileTheSwitchIsOn() {
        feedback.focusMove()
        feedback.confirm()
        assertEquals(0, feedback.hapticPlays())

        haptics.value = true
        feedback.focusMove()
        Thread.sleep(100)
        feedback.confirm()
        feedback.settle()
        assertEquals(2, feedback.hapticPlays())
        assertTrue(feedback.soundPlays() == 0)
    }

    @Test
    fun noSoundPlaysWhileTheTracksAreNotThere() {
        sounds.value = true
        Thread.sleep(100)
        feedback.focusMove()
        feedback.settle()
        assertEquals(0, feedback.soundPlays())

        acquired()
        feedback.release()
        assertFalse(feedback.hasTracks())
        feedback.confirm()
        feedback.settle()
        assertEquals(0, feedback.soundPlays())
    }

    @Test
    fun theTracksComeBackAfterARelease() {
        sounds.value = true
        acquired()
        feedback.release()
        acquired()
        feedback.back()
        feedback.settle()
        assertEquals(1, feedback.soundPlays())
        assertEquals(AudioTrack.PLAYSTATE_PLAYING, feedback.playState(Sound.Back))
    }

    @Test
    fun fivePressesStartOnTime() = fastPresses(presses = 5, gapMs = 50)

    @Test
    fun twentyPressesStartOnTime() = fastPresses(presses = 20, gapMs = 60)

    /** Each press starts its sound within [Feedback.LATE_START_MILLIS] ms, and no call blocks its caller for 4 ms. */
    private fun fastPresses(presses: Int, gapMs: Long) {
        sounds.value = true
        haptics.value = true
        acquired()
        feedback.settle()
        Thread.sleep(100)
        feedback.resetStartStats()
        val slowestCall = (0 until presses).maxOf {
            val start = System.nanoTime()
            feedback.focusMove()
            val took = System.nanoTime() - start
            Thread.sleep(gapMs)
            took
        }
        feedback.settle()
        Log.i(
            "AtrioFeedbackTest",
            "$presses presses $gapMs ms apart: slowest call ${slowestCall / 1000} us, " +
                "slowest start ${feedback.slowestStartMicros()} us, late starts ${feedback.lateStarts()}",
        )
        assertEquals(presses, feedback.soundPlays())
        assertEquals(presses, feedback.hapticPlays())
        assertTrue("the slowest call took ${slowestCall / 1000} us", slowestCall < 4_000_000)
        assertEquals("sounds that started late, the slowest after ${feedback.slowestStartMicros()} us", 0, feedback.lateStarts())
    }

    private fun pressAfter(idleMs: Long): Long {
        Thread.sleep(idleMs)
        feedback.resetStartStats()
        feedback.focusMove()
        feedback.settle()
        return feedback.slowestStartMicros()
    }

    @Test
    fun pressesInsideTheLoopTimeStartOnTime() {
        sounds.value = true
        acquired()
        feedback.settle()
        val starts = listOf(300L, 500, 1000, 2000, 4000, 8000).associateWith(::pressAfter)
        Log.i("AtrioFeedbackTest", "start after an idle of ms: $starts")
        assertTrue("an idle of ms and the start in us: $starts", starts.values.all { it < Feedback.LATE_START_MILLIS * 1000 })
    }

    @Test
    fun aPressAfterTheLoopTimeStartsWithinTheWakeBoundAndRestartsTheLoop() {
        sounds.value = true
        acquired()
        feedback.settle()
        Thread.sleep(Feedback.IDLE_LOOP_MILLIS + 1_000)
        assertFalse("the loop stopped", feedback.idleLoopPlaying())
        val first = pressAfter(2_000)
        assertTrue("the loop plays again", feedback.idleLoopPlaying())
        val second = pressAfter(300)
        Log.i("AtrioFeedbackTest", "start after 13 s idle $first us, then after 300 ms $second us")
        assertTrue("the first press started after $first us", first < 150_000)
        assertTrue("the next press started after $second us", second < Feedback.LATE_START_MILLIS * 1000)
    }

    @Test
    fun theLoopPlaysOnlyWhileTheSoundsAreOnAndTheTracksExist() {
        acquired()
        feedback.settle()
        assertFalse("sounds off at acquire", feedback.idleLoopPlaying())

        sounds.value = true
        feedback.focusMove()
        feedback.settle()
        assertTrue("a sound starts the loop", feedback.idleLoopPlaying())

        sounds.value = false
        feedback.settle()
        assertFalse("sounds off stop the loop", feedback.idleLoopPlaying())

        sounds.value = true
        feedback.confirm()
        feedback.settle()
        assertTrue(feedback.idleLoopPlaying())
        feedback.release()
        feedback.settle()
        assertFalse("release stops the loop", feedback.idleLoopPlaying())
    }

    @Test
    fun theLoopStartsAtAcquireWhileTheSoundsAreOn() {
        sounds.value = true
        acquired()
        feedback.settle()
        assertTrue(feedback.idleLoopPlaying())
    }
}
