package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowSlotTest {
    private val calls = mutableListOf<String>()
    private var gone = 0
    private val slot = WindowSlot<String, Int>({ view, _ -> calls += "add $view" }, { calls += "remove $it" }, { gone++ })

    @Test
    fun aViewThatWasAddedIsRemoved() {
        slot.replace("a", 0)
        slot.clear()
        assertEquals(listOf("add a", "remove a"), calls)
        assertNull(slot.current)
    }

    @Test
    fun aSecondClearRemovesNothing() {
        slot.replace("a", 0)
        slot.clear()
        slot.clear()
        assertEquals(listOf("add a", "remove a"), calls)
        assertEquals(1, gone)
    }

    @Test
    fun aReplacedViewGoesWithoutTheGoneCallback() {
        slot.replace("a", 0)
        slot.replace("b", 0)
        assertEquals(listOf("add a", "remove a", "add b"), calls)
        assertEquals(0, gone)
        assertEquals("b", slot.current)
    }

    @Test
    fun theGoneCallbackRunsForTheCurrentViewOnly() {
        slot.replace("a", 0)
        slot.replace("b", 0)
        slot.clear()
        assertEquals(1, gone)
    }
}
