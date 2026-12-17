package sh.cappyt.atrio.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class HubStateTest {
    private val a = "com.a/com.a.Main"
    private val b = "com.b/com.b.Main"
    private val c = "com.c/com.c.Main"

    @Test
    fun pinAppendsAtTheEnd() {
        assertEquals(listOf(a, b), HubState().pin(a).pin(b).pinned)
    }

    @Test
    fun pinTwiceKeepsOneEntry() {
        assertEquals(listOf(a), HubState().pin(a).pin(a).pinned)
    }

    @Test
    fun pinLeavesTheHiddenLevel() {
        val state = HubState().hide(a).pin(a)
        assertEquals(listOf(a), state.pinned)
        assertEquals(emptySet(), state.hidden)
    }

    @Test
    fun unpinRemovesTheEntryAndKeepsTheOrder() {
        assertEquals(listOf(a, c), HubState(pinned = listOf(a, b, c)).unpin(b).pinned)
    }

    @Test
    fun hideLeavesThePinnedLevel() {
        val state = HubState(pinned = listOf(a, b)).hide(a)
        assertEquals(listOf(b), state.pinned)
        assertEquals(setOf(a), state.hidden)
    }

    @Test
    fun unhideReturnsTheAppToTheLibrary() {
        val state = HubState().hide(a).unhide(a)
        assertEquals(emptySet(), state.hidden)
        assertEquals(emptyList(), state.pinned)
    }

    @Test
    fun moveLeftSwapsWithTheLeftNeighbour() {
        assertEquals(listOf(a, c, b), HubState(pinned = listOf(a, b, c)).moveLeft(c).pinned)
    }

    @Test
    fun moveRightSwapsWithTheRightNeighbour() {
        assertEquals(listOf(b, a, c), HubState(pinned = listOf(a, b, c)).moveRight(a).pinned)
    }

    @Test
    fun moveAtTheEdgeOrOfAnUnknownAppChangesNothing() {
        val state = HubState(pinned = listOf(a, b))
        assertSame(state, state.moveLeft(a))
        assertSame(state, state.moveRight(b))
        assertSame(state, state.moveLeft(c))
    }

    @Test
    fun removedAppLeavesEveryList() {
        val state = HubState(pinned = listOf(a, b), hidden = setOf(c), opened = mapOf(a to 5L, b to 6L))
            .removeGone(setOf(b))
        assertEquals(listOf(b), state.pinned)
        assertEquals(emptySet(), state.hidden)
        assertEquals(mapOf(b to 6L), state.opened)
    }

    @Test
    fun renamedLaunchActivityKeepsLevelAndPlace() {
        val renamed = "com.b/com.b.Start"
        val state = HubState(pinned = listOf(a, b, c), hidden = setOf("com.d/com.d.Old"), opened = mapOf(b to 9L))
            .renameLaunch(setOf(a, renamed, c, "com.d/com.d.New"))
        assertEquals(listOf(a, renamed, c), state.pinned)
        assertEquals(setOf("com.d/com.d.New"), state.hidden)
        assertEquals(mapOf(renamed to 9L), state.opened)
    }

    @Test
    fun renameNeedsExactlyOneLaunchActivityInThePackage() {
        val state = HubState(pinned = listOf(b))
        val two = setOf("com.b/com.b.One", "com.b/com.b.Two")
        assertEquals(listOf(b), state.renameLaunch(two).pinned)
        assertEquals(listOf(b), state.renameLaunch(emptySet()).pinned)
    }

    @Test
    fun renameThenRemoveKeepsARenamedAppAndDropsAGoneOne() {
        val renamed = "com.b/com.b.Start"
        val installed = setOf(a, renamed)
        val state = HubState(pinned = listOf(a, b, c)).renameLaunch(installed).removeGone(installed)
        assertEquals(listOf(a, renamed), state.pinned)
    }

    @Test
    fun openedKeepsTheLastStart() {
        assertEquals(mapOf(a to 8L), HubState().opened(a, 3L).opened(a, 8L).opened)
    }
}
