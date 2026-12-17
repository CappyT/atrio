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
    fun removedPackageLeavesEveryList() {
        val state = HubState(pinned = listOf(a, b), hidden = setOf(c, "com.a/com.a.Other"), opened = mapOf(a to 5L, b to 6L))
            .removePackage("com.a")
        assertEquals(listOf(b), state.pinned)
        assertEquals(setOf(c), state.hidden)
        assertEquals(mapOf(b to 6L), state.opened)
    }

    @Test
    fun removeOfAPackageWithNoEntryKeepsTheState() {
        val state = HubState(pinned = listOf(a), hidden = setOf(c))
        assertEquals(state, state.removePackage("com.x"))
        // A package name that is the start of another one is not the same package.
        assertEquals(state, state.removePackage("com"))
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
    fun renameKeepsAnEntryWhoseAppIsMissing() {
        val renamed = "com.b/com.b.Start"
        val state = HubState(pinned = listOf(a, b, c)).renameLaunch(setOf(a, renamed))
        assertEquals(listOf(a, renamed, c), state.pinned)
    }

    @Test
    fun launchRenamesNamesEachStoredComponentThatMoved() {
        val renamed = "com.b/com.b.Start"
        val state = HubState(pinned = listOf(a, b), hidden = setOf(c), opened = mapOf(b to 1L))
        assertEquals(mapOf(b to renamed), state.launchRenames(setOf(a, renamed)))
        assertEquals(emptyMap(), state.launchRenames(setOf(a, b, c)))
    }

    @Test
    fun renamedEntryWinsOverAnEntryOfTheNewActivity() {
        val old = "com.a/com.a.Old"
        val new = "com.a/com.a.New"
        val installed = setOf(new)
        // The old entry is pinned and the new one is hidden: the app is pinned.
        val pinned = HubState(pinned = listOf(b, old), hidden = setOf(new)).renameLaunch(installed)
        assertEquals(listOf(b, new), pinned.pinned)
        assertEquals(emptySet(), pinned.hidden)
        // The old entry is hidden and the new one is pinned: the app is hidden.
        val hidden = HubState(pinned = listOf(new, b), hidden = setOf(old)).renameLaunch(installed)
        assertEquals(listOf(b), hidden.pinned)
        assertEquals(setOf(new), hidden.hidden)
        // Both are pinned: one entry, at the first place.
        assertEquals(listOf(new, b), HubState(pinned = listOf(old, new, b)).renameLaunch(installed).pinned)
    }

    @Test
    fun openedKeepsTheLastStart() {
        assertEquals(mapOf(a to 8L), HubState().opened(a, 3L).opened(a, 8L).opened)
    }
}
