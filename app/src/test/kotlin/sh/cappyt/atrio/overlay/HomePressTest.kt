package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals

class HomePressTest {
    private val longPress = 400L
    private val press = HomePress(longPress)

    private val consume = KeyAnswer.Consume
    private val pass = KeyAnswer.Pass

    private fun down(
        at: Long = 1000,
        front: Foreground = Foreground.App,
        open: Boolean = false,
        protect: Boolean? = false,
        eventAt: Long = at,
    ) = press.down(eventAt, at, front, open, protect)

    // The rows of the table, in order

    @Test
    fun aRepeatDownIsConsumedWithNoEffect() {
        down()
        assertEquals(HomeResult(consume), down(at = 1050))
    }

    @Test
    fun aSecondDownWhileAPressIsOpenIsConsumed() {
        down(front = Foreground.App, open = true)
        assertEquals(HomeResult(consume), down(at = 1010, front = Foreground.Hub))
    }

    @Test
    fun aDownMoreThan500MsOldPasses() {
        assertEquals(HomeResult(pass), down(at = 1600, eventAt = 1000))
    }

    @Test
    fun aDownExactly500MsOldIsStillHandled() {
        assertEquals(HomeResult(consume, HomeEffect.StartTimer(longPress)), down(at = 1500, eventAt = 1000))
    }

    @Test
    fun aStaleDownBeatsAnOpenOverlay() {
        assertEquals(HomeResult(pass), down(at = 1600, eventAt = 1000, open = true))
    }

    @Test
    fun aDownWithTheOverlayOpenIsConsumedAndTheUpClosesAndGoesHome() {
        assertEquals(HomeResult(consume), down(open = true))
        assertEquals(HomeResult(consume, HomeEffect.CloseOverlayAndGoHome), press.up(1100))
    }

    @Test
    fun aDownWithTheOverlayOpenBeatsTheFront() {
        for (front in Foreground.entries) {
            val each = HomePress(longPress)
            assertEquals(HomeResult(consume), each.down(1000, 1000, front, true, false))
            assertEquals(HomeResult(consume, HomeEffect.CloseOverlayAndGoHome), each.up(1100))
        }
    }

    @Test
    fun aDownWithTheHubTheLockScreenOrNothingInFrontPasses() {
        for (front in listOf(Foreground.Hub, Foreground.Lock, Foreground.Nothing)) {
            val each = HomePress(longPress)
            assertEquals(HomeResult(pass), each.down(1000, 1000, front, false, true))
            assertEquals(HomeResult(pass), each.up(1100))
        }
    }

    @Test
    fun aDownWithAnAppInFrontIsConsumedAndStartsTheTimer() {
        assertEquals(HomeResult(consume, HomeEffect.StartTimer(longPress)), down())
    }

    @Test
    fun theTimerOpensTheOverlayAndTheUpIsConsumedWithNoEffect() {
        down()
        assertEquals(HomeEffect.OpenOverlay, press.timerEnded())
        assertEquals(HomeResult(consume), press.up(1500))
    }

    @Test
    fun aUpWithNoDownPasses() {
        assertEquals(HomeResult(pass), press.up(1000))
    }

    @Test
    fun anUpAfterAPassedDownPasses() {
        down(front = Foreground.Hub)
        assertEquals(HomeResult(pass), press.up(1100))
        assertEquals(HomeResult(pass), press.up(1200))
    }

    @Test
    fun aShortPressWithNoHomeProtectionGoesHome() {
        down(protect = false)
        assertEquals(HomeResult(consume, HomeEffect.GoHome), press.up(1100))
    }

    @Test
    fun aShortPressWithAnUnknownHomeProtectionGoesHome() {
        down(protect = null)
        assertEquals(HomeResult(consume, HomeEffect.GoHome), press.up(1100))
    }

    @Test
    fun theFirstShortPressWithHomeProtectionShowsTheWarning() {
        down(protect = true)
        assertEquals(HomeResult(consume, HomeEffect.ShowWarning(2000)), press.up(1100))
    }

    // Sequences

    private fun shortPress(at: Long, protect: Boolean? = true): HomeResult {
        down(at = at, protect = protect)
        return press.up(at + 100)
    }

    @Test
    fun aSecondShortPressAt1900MsAfterTheWarningGoesHome() {
        assertEquals(HomeEffect.ShowWarning(2000), shortPress(1000).effect)
        assertEquals(HomeResult(consume, HomeEffect.GoHome), shortPress(1100 + 1900 - 100))
    }

    @Test
    fun aSecondShortPressAt2100MsAfterTheWarningShowsItAgain() {
        assertEquals(HomeEffect.ShowWarning(2000), shortPress(1000).effect)
        assertEquals(HomeEffect.ShowWarning(2000), shortPress(1100 + 2100 - 100).effect)
    }

    @Test
    fun aWarningCountsFromTheUpThatShowedIt() {
        shortPress(1000)
        assertEquals(HomeEffect.ShowWarning(2000), shortPress(1000 + 2000).effect)
    }

    @Test
    fun goingHomeClearsTheWarning() {
        shortPress(1000)
        assertEquals(HomeEffect.GoHome, shortPress(1500).effect)
        assertEquals(HomeEffect.ShowWarning(2000), shortPress(2000).effect)
    }

    @Test
    fun aLongPressDoesNotCountAsAWarning() {
        down(protect = true)
        press.timerEnded()
        press.up(1500)
        assertEquals(HomeEffect.ShowWarning(2000), shortPress(1600).effect)
    }

    // Edge events

    @Test
    fun aRepeatDownDoesNotRestartTheTimer() {
        assertEquals(HomeEffect.StartTimer(longPress), down().effect)
        assertEquals(HomeEffect.None, down(at = 1100).effect)
        assertEquals(HomeEffect.None, down(at = 1200).effect)
    }

    @Test
    fun aRepeatOfAPassedDownPasses() {
        down(front = Foreground.Hub)
        assertEquals(HomeResult(pass), down(at = 1050, front = Foreground.App))
        assertEquals(HomeResult(pass), press.up(1100))
    }

    @Test
    fun aTimerAfterTheUpDoesNothing() {
        down()
        press.up(1100)
        assertEquals(HomeEffect.None, press.timerEnded())
    }

    @Test
    fun aTimerEndsOnceForOnePress() {
        down()
        assertEquals(HomeEffect.OpenOverlay, press.timerEnded())
        assertEquals(HomeEffect.None, press.timerEnded())
    }

    @Test
    fun aTimerWithNoPressDoesNothing() {
        assertEquals(HomeEffect.None, press.timerEnded())
    }

    @Test
    fun aLongHoldWithTheOverlayOpenStartsNoTimerAndOpensNothing() {
        assertEquals(HomeEffect.None, down(open = true).effect)
        assertEquals(HomeEffect.None, press.timerEnded())
        assertEquals(HomeEffect.None, down(at = 1500, open = true).effect)
        assertEquals(HomeResult(consume, HomeEffect.CloseOverlayAndGoHome), press.up(2000))
    }

    @Test
    fun aNewPressWorksAfterTheUp() {
        down(open = true)
        press.up(1100)
        assertEquals(HomeResult(consume, HomeEffect.StartTimer(longPress)), down(at = 2000))
    }

    @Test
    fun theTimerLengthIsTheParameter() {
        assertEquals(HomeEffect.StartTimer(750), HomePress(750).down(0, 0, Foreground.App, false, false).effect)
    }

    @Test
    fun closeAndGoHomeClearsTheWarning() {
        val press = HomePress(400)
        fun short(at: Long, open: Boolean = false): HomeResult {
            press.down(at, at, Foreground.App, open, true)
            return press.up(at + 50)
        }
        assertEquals(HomeEffect.ShowWarning(2000), short(0).effect)
        press.down(200, 200, Foreground.App, false, true)
        assertEquals(HomeEffect.OpenOverlay, press.timerEnded())
        press.up(700)
        assertEquals(HomeEffect.CloseOverlayAndGoHome, short(900, open = true).effect)
        assertEquals(HomeEffect.ShowWarning(2000), short(1600).effect)
    }

    @Test
    fun cancelEndsAWaitingPressAndItsTimerGivesNoEffect() {
        down()
        press.cancel()
        assertEquals(HomeEffect.None, press.timerEnded())
        assertEquals(HomeResult(pass), press.up(1100))
    }

    @Test
    fun cancelEndsAPressThatWasAlreadyLong() {
        down()
        press.timerEnded()
        press.cancel()
        assertEquals(HomeResult(consume, HomeEffect.StartTimer(longPress)), down(at = 2000))
    }
}
