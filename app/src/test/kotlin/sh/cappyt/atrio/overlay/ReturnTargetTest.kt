package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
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
}
