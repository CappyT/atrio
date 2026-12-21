package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import sh.cappyt.atrio.overlay.Foreground
import sh.cappyt.atrio.overlay.HomePress

/** Adversarial checks of the wiring of the Overlay (review of task 4.x). */
class ReviewOverlayWiringTest {
    private class Recorded : OverlaySystem {
        val calls = mutableListOf<String>()

        /** True while a long press timer is posted and not cancelled: the Handler of the service would fire it. */
        var timerPending = false

        override fun addOverlayWindow() { calls += "overlay+" }

        override fun fadeOverlayWindow() { calls += "overlay-fade" }

        override fun removeOverlayWindow() { calls += "overlay-" }

        override fun addBarWindow() { calls += "bar+" }

        override fun removeBarWindow() { calls += "bar-" }

        override fun goHome() { calls += "home" }

        override fun warnHomeAgain(millis: Long) { calls += "warn" }

        override fun clearWarning() { calls += "warning-clear" }

        override fun startLongPressTimer(millis: Long) {
            timerPending = true
            calls += "timer"
        }

        override fun cancelLongPressTimer() {
            timerPending = false
            calls += "timer-cancel"
        }

        override fun acquireFeedback() { calls += "feedback+" }

        override fun releaseFeedback() { calls += "feedback-" }

        override fun reportClose() { calls += "close-sound" }
    }

    private val system = Recorded()
    private var time = 10_000L
    private var foreground = Foreground.App
    private val controller = OverlayController(system, HomePress(400), { foreground }, { false }, { time })

    /**
     * Home goes down over the game, and the screen turns off (power button) before the 400 ms of the long press. The
     * service runs `controller.screenOff()` and nothing else: the Handler then fires the timer unless it was cancelled.
     * The spec: the Overlay opens only while the screen is unlocked, and it is closed when the screen turns on again.
     */
    @Test
    fun screenOffWhileHomeIsHeldDoesNotOpenTheOverlayLater() {
        controller.setUnlocked(true)
        assertTrue(controller.homeKey(true, time))
        time += 150
        controller.screenOff()
        time += 250
        if (system.timerPending) controller.longPressTimerEnded()
        assertFalse(controller.overlayOpen, "the Overlay opened while the screen was off: calls ${system.calls}")
        assertFalse("overlay+" in system.calls, "the Overlay window was added while the screen was off")
    }

    /**
     * The owner presses B, the Overlay fades (120 ms) and holds the focus, and the screen turns off in that time.
     * `screenOff` removes nothing: the window stays until its fade ends, which needs frames.
     */
    @Test
    fun screenOffDuringTheCloseRemovesTheWindowAtOnce() {
        controller.setUnlocked(true)
        controller.homeKey(true, time)
        time += 400
        controller.longPressTimerEnded()
        controller.homeKey(false, time)
        controller.close()
        system.calls.clear()
        controller.screenOff()
        assertTrue("overlay-" in system.calls, "screen off during the fade left the window to the fade: ${system.calls}")
    }

    @Test
    fun aTimerThatFiresWhileTheScreenIsLockedOpensNothing() {
        controller.setUnlocked(true)
        controller.homeKey(true, time)
        controller.setUnlocked(false)
        time += 400
        controller.longPressTimerEnded()
        assertFalse(controller.overlayOpen)
        assertFalse("overlay+" in system.calls)
    }

    @Test
    fun screenOffEndsThePressSoTheNextHomePressStartsAFreshTimer() {
        controller.setUnlocked(true)
        controller.homeKey(true, time)
        controller.screenOff()
        assertTrue("timer-cancel" in system.calls)
        system.calls.clear()
        controller.setUnlocked(true)
        assertTrue(controller.homeKey(true, time))
        assertEquals(listOf("feedback+", "timer"), system.calls)
    }

    @Test
    fun screenOffAfterTheFadeEndedRemovesNothingMore() {
        controller.setUnlocked(true)
        controller.homeKey(true, time)
        time += 400
        controller.longPressTimerEnded()
        controller.homeKey(false, time)
        controller.close()
        controller.overlayGone()
        system.calls.clear()
        controller.screenOff()
        assertFalse("overlay-" in system.calls, "the window was gone already: ${system.calls}")
    }
}
