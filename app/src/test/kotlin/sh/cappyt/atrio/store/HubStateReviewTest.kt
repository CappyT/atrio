package sh.cappyt.atrio.store

import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.apps.cleanStore
import sh.cappyt.atrio.apps.joinLevels

class HubStateReviewTest {
    private val a = "com.a/com.a.Main"
    private val b = "com.b/com.b.Main"
    private val c = "com.c/com.c.Main"

    @Test
    fun moveAtTheEdgesAndOfAnUnknownAppKeepsTheState() {
        val state = HubState(pinned = listOf(a, b))
        assertSame(state, state.moveLeft(a))
        assertSame(state, state.moveRight(b))
        assertSame(state, state.moveRight(c))
        assertEquals(listOf(b, a), state.moveRight(a).pinned)
    }

    @Test
    fun hideOfAPinnedAppAndPinOfAHiddenAppLeaveOneLevel() {
        val hidden = HubState(pinned = listOf(a, b)).hide(a)
        assertEquals(listOf(b), hidden.pinned)
        assertEquals(setOf(a), hidden.hidden)
        val pinned = hidden.pin(a)
        assertEquals(listOf(b, a), pinned.pinned)
        assertEquals(emptySet(), pinned.hidden)
    }

    @Test
    fun cleanupDropsDuplicatesThatTheFileHolds() {
        val state = cleanStore(HubState(pinned = listOf(a, b, a)), listOf(AppEntry(a, "A"), AppEntry(b, "B")))
        assertEquals(listOf(a, b), state.pinned)
    }

    @Test
    fun cleanupOfAnEmptyListKeepsTheNonLevelSettings() {
        val state = HubState(pinned = listOf(a), backdrop = "wallpaper", iconPack = "p", sounds = false)
        val clean = cleanStore(state, emptyList())
        assertEquals("wallpaper", clean.backdrop)
        assertEquals("p", clean.iconPack)
        assertEquals(false, clean.sounds)
    }

    @Test
    fun renameKeepsThePlaceAndTheLatestOpenedTime() {
        val old = "com.a/com.a.Old"
        val new = "com.a/com.a.New"
        val state = HubState(pinned = listOf(b, old, c), opened = mapOf(old to 5L, new to 3L))
        val clean = cleanStore(state, listOf(AppEntry(b, "B"), AppEntry(new, "A"), AppEntry(c, "C")))
        assertEquals(listOf(b, new, c), clean.pinned)
        assertEquals(mapOf(new to 5L), clean.opened)
    }

    @Test
    fun renameDoesNotGuessWhenThePackageHasTwoLaunchActivities() {
        val old = "com.a/com.a.Old"
        val clean = cleanStore(HubState(pinned = listOf(old)), listOf(AppEntry("com.a/com.a.X", "X"), AppEntry("com.a/com.a.Y", "Y")))
        assertEquals(emptyList(), clean.pinned)
    }

    // A package had two launch activities: Old was pinned and Other was hidden. An update removes Old.
    @Ignore("review finding 4")
    @Test
    fun renameIntoAHiddenActivityLeavesTheAppInOneLevel() {
        val old = "com.a/com.a.Old"
        val other = "com.a/com.a.Other"
        val clean = cleanStore(HubState(pinned = listOf(old), hidden = setOf(other)), listOf(AppEntry(other, "A")))
        assertFalse(other in clean.pinned && other in clean.hidden, "pinned ${clean.pinned}, hidden ${clean.hidden}")
    }

    @Ignore("review finding 4")
    @Test
    fun removeFromHomeAfterSuchARenameReturnsTheAppToTheLibrary() {
        val old = "com.a/com.a.Old"
        val other = "com.a/com.a.Other"
        val apps = listOf(AppEntry(other, "A"))
        val clean = cleanStore(HubState(pinned = listOf(old), hidden = setOf(other)), apps)
        assertEquals(listOf(other), joinLevels(apps, clean.unpin(other)).library.map { it.component })
    }
}
