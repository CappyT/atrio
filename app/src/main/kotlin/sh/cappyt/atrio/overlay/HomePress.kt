package sh.cappyt.atrio.overlay

/** What is in front at the down of Home. The lock screen comes from the keyguard, not from [FrontApp]. */
enum class Foreground { Hub, App, Lock, Nothing }

enum class KeyAnswer { Consume, Pass }

sealed interface HomeEffect {
    data object None : HomeEffect
    data class StartTimer(val millis: Long) : HomeEffect
    data object OpenOverlay : HomeEffect
    data object GoHome : HomeEffect
    data object CloseOverlayAndGoHome : HomeEffect
    data class ShowWarning(val millis: Long) : HomeEffect
}

data class HomeResult(val answer: KeyAnswer, val effect: HomeEffect = HomeEffect.None)

const val StaleDownMillis = 500L
const val WarningMillis = 2000L

/**
 * The rule for the Home key. The times are in one clock, in milliseconds. The service starts the timer that
 * [down] asks for, calls [timerEnded] when it ends, and cancels it at each up.
 */
class HomePress(private val longPressMillis: Long) {
    private sealed interface Press {
        data object Idle : Press
        data object Passed : Press
        data class Waiting(val protect: Boolean) : Press
        data object LongPressed : Press
        data object CloseAndHome : Press
    }

    private var press: Press = Press.Idle
    private var warnedAt: Long? = null

    fun down(eventAt: Long, now: Long, front: Foreground, overlayOpen: Boolean, homeProtection: Boolean?): HomeResult {
        val consume = HomeResult(KeyAnswer.Consume)
        val pass = HomeResult(KeyAnswer.Pass)
        return when {
            press == Press.Passed -> pass
            press != Press.Idle -> consume
            now - eventAt > StaleDownMillis -> pass.also { press = Press.Passed }
            overlayOpen -> consume.also { press = Press.CloseAndHome }
            front != Foreground.App -> pass.also { press = Press.Passed }
            else -> {
                press = Press.Waiting(homeProtection == true)
                HomeResult(KeyAnswer.Consume, HomeEffect.StartTimer(longPressMillis))
            }
        }
    }

    /** The screen went off: an open press ends, and the up that may never come changes nothing. */
    fun cancel() {
        press = Press.Idle
    }

    fun timerEnded(): HomeEffect {
        if (press !is Press.Waiting) return HomeEffect.None
        press = Press.LongPressed
        return HomeEffect.OpenOverlay
    }

    fun up(now: Long): HomeResult {
        val ended = press
        press = Press.Idle
        return when (ended) {
            Press.Idle, Press.Passed -> HomeResult(KeyAnswer.Pass)
            Press.CloseAndHome -> HomeResult(KeyAnswer.Consume, HomeEffect.CloseOverlayAndGoHome).also { warnedAt = null }
            Press.LongPressed -> HomeResult(KeyAnswer.Consume)
            is Press.Waiting -> HomeResult(KeyAnswer.Consume, shortPress(ended.protect, now))
        }
    }

    private fun shortPress(protect: Boolean, now: Long): HomeEffect {
        if (!protect) return HomeEffect.GoHome.also { warnedAt = null }
        val warned = warnedAt
        if (warned != null && now - warned < WarningMillis) {
            warnedAt = null
            return HomeEffect.GoHome
        }
        warnedAt = now
        return HomeEffect.ShowWarning(WarningMillis)
    }
}
