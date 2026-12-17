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
        assertEquals(4, feedback.soundPlays())
        for (sound in Sound.entries) assertEquals(sound.name, AudioTrack.PLAYSTATE_PLAYING, feedback.playState(sound))

        feedback.focusMove()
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
        assertEquals(2, feedback.hapticPlays())
        assertTrue(feedback.soundPlays() == 0)
    }

    @Test
    fun noSoundPlaysWhileTheTracksAreNotThere() {
        sounds.value = true
        Thread.sleep(100)
        feedback.focusMove()
        assertEquals(0, feedback.soundPlays())

        acquired()
        feedback.release()
        assertFalse(feedback.hasTracks())
        feedback.confirm()
        assertEquals(0, feedback.soundPlays())
    }

    @Test
    fun theTracksComeBackAfterARelease() {
        sounds.value = true
        acquired()
        feedback.release()
        acquired()
        feedback.back()
        assertEquals(1, feedback.soundPlays())
        assertEquals(AudioTrack.PLAYSTATE_PLAYING, feedback.playState(Sound.Back))
    }
}
