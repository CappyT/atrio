package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PageStackTest {
    @Test
    fun startsOnHome() {
        assertEquals(Page.Home, PageStack().top)
    }

    @Test
    fun pushShowsPageAndPopReturnsToHome() {
        val stack = PageStack()
        stack.push(Page.Library)
        assertEquals(Page.Library, stack.top)
        assertTrue(stack.pop())
        assertEquals(Page.Home, stack.top)
    }

    @Test
    fun popOnHomeReturnsFalseAndStays() {
        val stack = PageStack()
        assertFalse(stack.pop())
        assertEquals(Page.Home, stack.top)
    }

    @Test
    fun popGoesBackOnePageAtATime() {
        val stack = PageStack()
        stack.push(Page.Library)
        stack.push(Page.Settings)
        stack.pop()
        assertEquals(Page.Library, stack.top)
    }

    @Test
    fun resetShowsHomeFromAnyDepth() {
        val stack = PageStack()
        stack.push(Page.Library)
        stack.push(Page.Settings)
        stack.reset()
        assertEquals(Page.Home, stack.top)
        assertFalse(stack.pop())
    }

    @Test
    fun pushOfTheTopPageAddsNoEntry() {
        val stack = PageStack()
        stack.push(Page.Library)
        val id = stack.topId
        stack.push(Page.Library)
        assertEquals(id, stack.topId)
        stack.pop()
        assertEquals(Page.Home, stack.top)
        stack.push(Page.Home)
        assertFalse(stack.pop())
    }

    @Test
    fun resetGivesHomeANewId() {
        val stack = PageStack()
        val id = stack.topId
        stack.push(Page.Library)
        stack.reset()
        assertNotEquals(id, stack.topId)
        assertEquals(listOf(stack.topId), stack.ids)
    }

    @Test
    fun popReturnsTheEarlierId() {
        val stack = PageStack()
        val home = stack.topId
        stack.push(Page.Library)
        stack.pop()
        assertEquals(home, stack.topId)
    }

    @Test
    fun pageOpenedAgainGetsANewId() {
        val stack = PageStack()
        stack.push(Page.Library)
        val first = stack.topId
        stack.pop()
        stack.push(Page.Library)
        assertNotEquals(first, stack.topId)
    }

    @Test
    fun aSavedStackComesBackWithItsPagesAndIds() {
        val stack = PageStack()
        stack.push(Page.Library)
        stack.push(Page.Settings)
        val restored = PageStack(stack.save())
        assertEquals(stack.ids, restored.ids)
        assertEquals(Page.Settings, restored.top)
        assertEquals(stack.topId, restored.topId)
        assertTrue(restored.pop())
        assertEquals(Page.Library, restored.top)
        assertTrue(restored.pop())
        assertEquals(Page.Home, restored.top)
        assertFalse(restored.pop())
    }

    @Test
    fun aRestoredStackNeverGivesAnIdThatTheSavedOneUsed() {
        val stack = PageStack()
        stack.push(Page.Library)
        stack.pop()
        val restored = PageStack(stack.save())
        restored.push(Page.Library)
        assertEquals(listOf(0, 2), restored.ids)
        restored.reset()
        assertEquals(listOf(3), restored.ids)
    }

    @Test
    fun aSavedStackThatCannotBeReadGivesAFreshStack() {
        val bad = listOf(
            intArrayOf(),
            intArrayOf(1, 0),
            intArrayOf(5, 1, 0),
            intArrayOf(5, 9, 0),
            intArrayOf(5, 0, 0, 1, 0),
            intArrayOf(2, 0, 0, 1, 7),
        )
        for (saved in bad) {
            val stack = PageStack(saved)
            assertEquals(Page.Home, stack.top, saved.joinToString())
            assertEquals(listOf(0), stack.ids, saved.joinToString())
        }
    }
}
