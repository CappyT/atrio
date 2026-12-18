package sh.cappyt.atrio

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StartOptionsTest {
    @Test
    fun aTimeIsParsedAndABadOneIsIgnored() {
        assertEquals(LocalTime.of(19, 0), optionTime("19:00"))
        assertEquals(LocalTime.of(5, 30), optionTime("05:30"))
        assertNull(optionTime("25:99"))
        assertNull(optionTime("noon"))
        assertNull(optionTime(""))
    }

    @Test
    fun aPageIsFoundByNameWithAnyCase() {
        assertEquals(Page.Home, optionPage("home"))
        assertEquals(Page.Library, optionPage("Library"))
        assertEquals(Page.Settings, optionPage("SETTINGS"))
        assertEquals(Page.Device, optionPage("device"))
        assertNull(optionPage("panel"))
        assertNull(optionPage(""))
    }

    @Test
    fun thePanelOptionOpensOnTheTextOpenOnly() {
        assertEquals(true, optionPanel("open"))
        assertEquals(true, optionPanel("OPEN"))
        assertEquals(false, optionPanel("closed"))
        assertEquals(false, optionPanel(""))
    }

    @Test
    fun theHomePageOfASecondStartShowsTheHomeScreen() {
        val stack = PageStack()
        stack.push(Page.Library)
        stack.push(Page.Settings)
        stack.show(Page.Home)
        assertEquals(Page.Home, stack.top)
        assertEquals(1, stack.ids.size)
    }

    @Test
    fun anotherPageOpensOverTheStack() {
        val stack = PageStack()
        stack.show(Page.Library)
        assertEquals(Page.Library, stack.top)
        stack.show(Page.Library)
        assertEquals(2, stack.ids.size)
    }
}
