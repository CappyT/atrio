package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import sh.cappyt.atrio.overlay.Foreground
import sh.cappyt.atrio.overlay.HomePress

private class FakeSystem : OverlaySystem {
    val calls = mutableListOf<String>()

    fun take(): List<String> = calls.toList().also { calls.clear() }

    override fun addOverlayWindow() { calls += "overlay+" }

    override fun fadeOverlayWindow() { calls += "overlay-fade" }

    override fun removeOverlayWindow() { calls += "overlay-" }

    override fun addBarWindow() { calls += "bar+" }

    override fun removeBarWindow() { calls += "bar-" }

    override fun goHome() { calls += "home" }

    override fun warnHomeAgain(millis: Long) { calls += "warn $millis" }

    override fun clearWarning() { calls += "warning-clear" }

    override fun startLongPressTimer(millis: Long) { calls += "timer $millis" }

    override fun cancelLongPressTimer() { calls += "timer-cancel" }
}

class OverlayControllerTest {
    private val system = FakeSystem()
    private var time = 10_000L
    private var foreground = Foreground.App
    private var protection: Boolean? = false
    private val controller = OverlayController(system, HomePress(400), { foreground }, { protection }, { time })

    private fun down(): Boolean {
        controller.setUnlocked(true)
        return controller.homeKey(true, time)
    }

    private fun up() = controller.homeKey(false, time)

    @Test
    fun aLongPressOverAnAppOpensTheOverlay() {
        assertTrue(down())
        assertEquals(listOf("timer 400"), system.take())
        time += 400
        controller.longPressTimerEnded()
        assertEquals(listOf("overlay+"), system.take())
        assertTrue(controller.overlayOpen)
        assertTrue(up())
        assertEquals(listOf("timer-cancel"), system.take())
        assertTrue(controller.overlayOpen)
    }

    @Test
    fun aShortPressWithNoProtectionGoesHomeAtTheUp() {
        assertTrue(down())
        system.take()
        time += 100
        assertTrue(up())
        assertEquals(listOf("timer-cancel", "warning-clear", "home"), system.take())
        assertFalse(controller.overlayOpen)
    }

    @Test
    fun withProtectionTheFirstShortPressWarnsAndTheSecondGoesHome() {
        protection = true
        down()
        up()
        assertEquals(listOf("timer 400", "timer-cancel", "warn 2000"), system.take())
        time += 1_500
        down()
        up()
        assertEquals(listOf("timer 400", "timer-cancel", "warning-clear", "home"), system.take())
    }

    @Test
    fun aSecondPressAfter2SecondsWarnsAgain() {
        protection = true
        down()
        up()
        system.take()
        time += 2_000
        down()
        up()
        assertEquals(listOf("timer 400", "timer-cancel", "warn 2000"), system.take())
    }

    @Test
    fun aLongPressOpensTheOverlayAlsoWithProtection() {
        protection = true
        down()
        time += 400
        controller.longPressTimerEnded()
        up()
        assertEquals(listOf("timer 400", "overlay+", "timer-cancel"), system.take())
    }

    @Test
    fun theHomeButtonInTheOverlayClosesItAndGoesHome() {
        down()
        time += 400
        controller.longPressTimerEnded()
        up()
        system.take()
        time += 1_000
        assertTrue(down())
        assertEquals(emptyList(), system.take())
        assertTrue(up())
        assertEquals(listOf("timer-cancel", "overlay-fade", "warning-clear", "home"), system.take())
        assertFalse(controller.overlayOpen)
    }

    @Test
    fun theHubTheLockScreenAndNothingGetTheKeyBack() {
        for (front in listOf(Foreground.Hub, Foreground.Lock, Foreground.Nothing)) {
            foreground = front
            assertFalse(down(), "down over $front")
            assertFalse(up(), "up over $front")
        }
        assertEquals(listOf("timer-cancel", "timer-cancel", "timer-cancel"), system.take())
    }

    @Test
    fun aDownThatWaitedTooLongPasses() {
        assertFalse(controller.homeKey(true, time - 600))
        assertEquals(emptyList(), system.take())
    }

    @Test
    fun theTimerOfAReleasedPressOpensNothing() {
        down()
        up()
        system.take()
        controller.longPressTimerEnded()
        assertEquals(emptyList(), system.take())
        assertFalse(controller.overlayOpen)
    }

    private fun barOn() {
        controller.setReadingsOverApps(true)
        controller.setUnlocked(true)
        controller.setAppInFront(true)
    }

    @Test
    fun theBarShowsOverAnAppWithTheSwitchOnAndTheScreenUnlocked() {
        controller.setReadingsOverApps(true)
        controller.setAppInFront(true)
        assertEquals(emptyList(), system.take())
        assertFalse(controller.barShown)
        controller.setUnlocked(true)
        assertEquals(listOf("bar+"), system.take())
        assertTrue(controller.barShown)
    }

    @Test
    fun theBarGoesWithTheHubTheSwitchOrTheLock() {
        barOn()
        system.take()
        controller.setAppInFront(false)
        controller.setAppInFront(true)
        controller.setReadingsOverApps(false)
        controller.setReadingsOverApps(true)
        controller.setUnlocked(false)
        controller.setUnlocked(true)
        assertEquals(listOf("bar-", "bar+", "bar-", "bar+", "bar-", "bar+"), system.take())
    }

    @Test
    fun theBarGoesWhileTheOverlayIsOpenAndComesBackBeforeTheCloseFades() {
        barOn()
        system.take()
        down()
        time += 400
        controller.longPressTimerEnded()
        assertEquals(listOf("timer 400", "overlay+", "bar-"), system.take())
        controller.close()
        assertEquals(listOf("bar+", "overlay-fade"), system.take())
    }

    @Test
    fun theScreenOffRemovesTheOverlayAndTheBarAtOnce() {
        barOn()
        down()
        time += 400
        controller.longPressTimerEnded()
        system.take()
        controller.screenOff()
        assertEquals(listOf("timer-cancel", "overlay-"), system.take())
        assertFalse(controller.overlayOpen)
        controller.setUnlocked(true)
        assertEquals(listOf("bar+"), system.take())
    }

    @Test
    fun theBarStaysAwayAfterTheScreenOffUntilTheOwnerUnlocks() {
        barOn()
        system.take()
        controller.screenOff()
        assertEquals(listOf("timer-cancel", "bar-"), system.take())
        controller.setAppInFront(true)
        assertEquals(emptyList(), system.take())
    }

    @Test
    fun aCloseWithNoOpenOverlayDoesNothing() {
        controller.close()
        assertEquals(emptyList(), system.take())
    }

    @Test
    fun stopRemovesEveryWindow() {
        barOn()
        system.take()
        controller.stop()
        assertEquals(listOf("timer-cancel", "bar-"), system.take())
    }
}
