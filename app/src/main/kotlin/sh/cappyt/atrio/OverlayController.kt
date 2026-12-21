package sh.cappyt.atrio

import sh.cappyt.atrio.overlay.Foreground
import sh.cappyt.atrio.overlay.HomeEffect
import sh.cappyt.atrio.overlay.HomePress
import sh.cappyt.atrio.overlay.KeyAnswer

/** What the service does to the system. A JVM test gives a fake that records the calls. */
interface OverlaySystem {
    fun addOverlayWindow()

    /** The app takes the focus at once. The window stays until its close animation ends. */
    fun fadeOverlayWindow()

    fun removeOverlayWindow()

    fun addBarWindow()

    fun removeBarWindow()

    fun goHome()

    fun warnHomeAgain(millis: Long)

    fun clearWarning()

    fun startLongPressTimer(millis: Long)

    fun cancelLongPressTimer()

    /** Builds the sound tracks. Each call is matched by one [releaseFeedback]. */
    fun acquireFeedback()

    fun releaseFeedback()

    /** The sound and the haptic of `Back`, for a close that no key of the Overlay asked for. */
    fun reportClose()
}

/**
 * The state of the Overlay and the rule for the Home button, apart from the system. The service gives it the Home key
 * events, the end of the long press timer and the facts that the bar window depends on, and [system] does what it asks.
 * The bar window shows when the switch is on, the Overlay is closed, an app is in front, and the screen is on and unlocked.
 */
class OverlayController(
    private val system: OverlaySystem,
    private val press: HomePress,
    private val foreground: () -> Foreground,
    private val homeProtection: () -> Boolean?,
    private val now: () -> Long,
) {
    var overlayOpen = false
        private set

    private var readingsOverApps = false
    private var appInFront = false
    private var unlocked = false
    private var windowPresent = false
    private var feedbackHeld = false
    var barShown = false
        private set

    /** True when the service consumes the Home event. [eventAt] is the time of the event in the clock of [now]. */
    fun homeKey(down: Boolean, eventAt: Long): Boolean {
        val result = if (down) {
            press.down(eventAt, now(), foreground(), overlayOpen, homeProtection())
        } else {
            system.cancelLongPressTimer()
            press.up(now())
        }
        run(result.effect)
        if (!down && !overlayOpen) releaseFeedback()
        return result.answer == KeyAnswer.Consume
    }

    fun longPressTimerEnded() {
        if (unlocked) run(press.timerEnded())
    }

    fun close() {
        if (!overlayOpen) return
        overlayOpen = false
        // The bar window comes first: the bar readings then keep running through the close.
        syncBar()
        releaseFeedback()
        system.fadeOverlayWindow()
    }

    /** The Overlay window is gone: its close and its focus hold are over. */
    fun overlayGone() {
        windowPresent = false
    }

    /**
     * The screen went off: the press ends, the Overlay window goes at once (also during its close), and the bar window
     * stays away until the owner unlocks.
     */
    fun screenOff() {
        system.cancelLongPressTimer()
        press.cancel()
        releaseFeedback()
        unlocked = false
        closeAtOnce()
        syncBar()
    }

    /** The service disconnects: no window stays. */
    fun stop() {
        system.cancelLongPressTimer()
        releaseFeedback()
        closeAtOnce()
        unlocked = false
        appInFront = false
        syncBar()
    }

    fun setUnlocked(on: Boolean) {
        unlocked = on
        syncBar()
    }

    fun setReadingsOverApps(on: Boolean) {
        readingsOverApps = on
        syncBar()
    }

    fun setAppInFront(on: Boolean) {
        appInFront = on
        syncBar()
    }

    private fun run(effect: HomeEffect) {
        when (effect) {
            HomeEffect.None -> Unit
            is HomeEffect.StartTimer -> {
                acquireFeedback()
                system.startLongPressTimer(effect.millis)
            }
            HomeEffect.OpenOverlay -> open()
            HomeEffect.GoHome -> goHome()
            HomeEffect.CloseOverlayAndGoHome -> {
                system.reportClose()
                close()
                goHome()
            }
            is HomeEffect.ShowWarning -> system.warnHomeAgain(effect.millis)
        }
    }

    private fun open() {
        if (overlayOpen) return
        overlayOpen = true
        windowPresent = true
        system.addOverlayWindow()
        syncBar()
    }

    private fun acquireFeedback() {
        if (feedbackHeld) return
        feedbackHeld = true
        system.acquireFeedback()
    }

    private fun releaseFeedback() {
        if (!feedbackHeld) return
        feedbackHeld = false
        system.releaseFeedback()
    }

    private fun goHome() {
        system.clearWarning()
        system.goHome()
    }

    private fun closeAtOnce() {
        if (!windowPresent) return
        overlayOpen = false
        windowPresent = false
        releaseFeedback()
        system.removeOverlayWindow()
    }

    private fun syncBar() {
        val wanted = readingsOverApps && !overlayOpen && appInFront && unlocked
        if (wanted == barShown) return
        barShown = wanted
        if (wanted) system.addBarWindow() else system.removeBarWindow()
    }
}
