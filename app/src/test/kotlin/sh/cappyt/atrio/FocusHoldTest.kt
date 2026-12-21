package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FocusHoldTest {
    private val calls = mutableListOf<String>()
    private val hold = FocusHold({ calls += "timer $it" }, { calls += "cancel" }, { calls += "release" })

    private fun take() = calls.toList().also { calls.clear() }

    @Test
    fun theFocusGoesAtOnceWhenNoKeyIsDown() {
        hold.closing()
        assertEquals(listOf("release"), take())
        assertFalse(hold.holding)
    }

    @Test
    fun theWindowKeepsTheFocusUntilTheUpOfTheKeyThatClosedIt() {
        hold.keyDown(305)
        hold.closing()
        assertEquals(listOf("timer 300"), take())
        assertTrue(hold.holding)
        hold.keyUp(305)
        assertEquals(listOf("cancel", "release"), take())
        assertFalse(hold.holding)
    }

    @Test
    fun theFocusGoesAfter300MsWhenTheKeyStaysDown() {
        hold.keyDown(305)
        hold.closing()
        take()
        hold.timerEnded()
        assertEquals(listOf("cancel", "release"), take())
        hold.keyUp(305)
        assertEquals(emptyList(), take())
    }

    @Test
    fun theHoldEndsWhenEachKeyThatIsDownIsUp() {
        hold.keyDown(304)
        hold.keyDown(305)
        hold.closing()
        take()
        hold.keyUp(304)
        assertEquals(emptyList(), take())
        hold.keyUp(305)
        assertEquals(listOf("cancel", "release"), take())
    }

    @Test
    fun aKeyThatWasUpBeforeTheCloseHoldsNothing() {
        hold.keyDown(305)
        hold.keyUp(305)
        hold.closing()
        assertEquals(listOf("release"), take())
    }

    @Test
    fun aSecondCloseDuringTheHoldReleasesOnce() {
        hold.keyDown(305)
        hold.closing()
        hold.closing()
        take()
        hold.keyUp(305)
        hold.timerEnded()
        assertEquals(listOf("cancel", "release"), take())
    }

    @Test
    fun aResetDropsTheKeysAndTheTimer() {
        hold.keyDown(305)
        hold.closing()
        take()
        hold.reset()
        assertEquals(listOf("cancel"), take())
        hold.keyUp(305)
        hold.timerEnded()
        assertEquals(emptyList(), take())
        hold.closing()
        assertEquals(listOf("release"), take())
    }
}
