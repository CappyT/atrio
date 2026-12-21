package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.FrontEvents
import sh.cappyt.atrio.input.Action

class ReturnTargetTest {
    private val component = "game.pkg/game.Main"

    @Test
    fun backWithATaskIdMovesTheTask() {
        val target = ReturnTarget().apply { set(3, component, 1105) }
        assertEquals(ReturnStep.MoveTask(1105), target.after(Action.Back, listOf(0)))
    }

    @Test
    fun backWithOnlyAComponentStartsIt() {
        val target = ReturnTarget().apply { set(3, component, null) }
        assertEquals(ReturnStep.Start(component), target.after(Action.Back, listOf(0)))
    }

    @Test
    fun backWithNoTargetDoesNothing() {
        assertEquals(ReturnStep.None, ReturnTarget().after(Action.Back, listOf(0)))
        val empty = ReturnTarget().apply { set(3, null, null) }
        assertEquals(ReturnStep.None, empty.after(Action.Back, listOf(0)))
    }

    @Test
    fun aHomeIntentClearsTheTarget() {
        val target = ReturnTarget().apply { set(3, component, 1105) }
        target.clear()
        assertEquals(ReturnStep.None, target.after(Action.Back, listOf(0)))
    }

    @Test
    fun theTargetWaitsWhileItsPageIsOpen() {
        val target = ReturnTarget().apply { set(3, component, 1105) }
        assertEquals(ReturnStep.None, target.after(Action.Back, listOf(0, 3)))
        assertEquals(ReturnStep.MoveTask(1105), target.after(Action.Back, listOf(0)))
    }

    @Test
    fun aPageThatClosedAnotherWayDropsTheTarget() {
        val target = ReturnTarget().apply { set(3, component, 1105) }
        assertEquals(ReturnStep.None, target.after(Action.Home, listOf(0)))
        assertEquals(ReturnStep.None, target.after(Action.Back, listOf(0)))
    }

    @Test
    fun theStepComesOnce() {
        val target = ReturnTarget().apply { set(3, component, 1105) }
        target.after(Action.Back, listOf(0))
        assertEquals(ReturnStep.None, target.after(Action.Back, listOf(0)))
    }

    @Test
    fun thePendingTargetIsTakenOnce() {
        val pending = PendingReturn()
        pending.set(component, 1105)
        assertEquals(ReturnRequest(component, 1105), pending.take())
        assertNull(pending.take())
    }

    @Test
    fun aDevicePageIntentOfAnotherAppFindsNoTarget() {
        assertNull(PendingReturn().take())
    }

    @Test
    fun aNewTargetReplacesTheOldOne() {
        val pending = PendingReturn()
        pending.set(component, null)
        pending.set(null, 7)
        assertEquals(ReturnRequest(null, 7), pending.take())
    }

    private fun liveRig(): Pair<PendingReturn, ReturnTarget> {
        val pending = PendingReturn()
        return pending to ReturnTarget(pending::endLive)
    }

    @Test
    fun aSetReturnIsLive() {
        val (pending, _) = liveRig()
        assertFalse(pending.live.value)
        pending.set(component, 1105)
        assertTrue(pending.live.value)
    }

    @Test
    fun anAppInFrontEndsTheLiveReturn() {
        val pending = PendingReturn()
        pending.set(component, 1105)
        val events = mutableListOf<Boolean>()
        FrontEvents(
            { pending.live.value },
            pending::endLive,
            { events += it.returnLive },
        ).onFront(Front.App("game.pkg", "Game"))
        assertEquals(listOf(true), events)
        assertFalse(pending.live.value)
    }

    @Test
    fun aHomeIntentEndsTheLiveReturn() {
        val (pending, target) = liveRig()
        pending.set(component, 1105)
        target.set(3, component, 1105)
        target.clear()
        assertFalse(pending.live.value)
    }

    @Test
    fun backWithAStepKeepsTheReturnLive() {
        val (pending, target) = liveRig()
        pending.set(component, 1105)
        target.set(3, component, 1105)
        assertEquals(ReturnStep.None, target.after(Action.Back, listOf(0, 3)))
        assertTrue(pending.live.value)
        assertEquals(ReturnStep.MoveTask(1105), target.after(Action.Back, listOf(0)))
        assertTrue(pending.live.value)
    }

    @Test
    fun aCloseWithNoReturnEndsTheLiveReturn() {
        val (pending, target) = liveRig()
        pending.set(component, 1105)
        target.set(3, component, 1105)
        assertEquals(ReturnStep.None, target.after(Action.Home, listOf(0)))
        assertFalse(pending.live.value)
    }

    @Test
    fun aTargetWithNoAppEndsTheLiveReturn() {
        val (pending, target) = liveRig()
        pending.set(null, null)
        target.set(3, null, null)
        assertFalse(pending.live.value)
    }

    @Test
    fun anActionWhileNoTargetIsHeldKeepsTheLiveReturn() {
        val (pending, target) = liveRig()
        pending.set(component, 1105)
        assertEquals(ReturnStep.None, target.after(Action.Back, listOf(0)))
        assertTrue(pending.live.value)
    }

    @Test
    fun aNewHomeActivityWithNoPendingTargetEndsTheLiveReturn() {
        val pending = PendingReturn()
        pending.set(component, 1105)
        pending.take()
        pending.activityCreated()
        assertFalse(pending.live.value)
    }

    @Test
    fun aNewHomeActivityWithAPendingTargetKeepsTheLiveReturn() {
        val pending = PendingReturn()
        pending.set(component, 1105)
        pending.activityCreated()
        assertTrue(pending.live.value)
    }
}
