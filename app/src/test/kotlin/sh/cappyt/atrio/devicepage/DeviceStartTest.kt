package sh.cappyt.atrio.devicepage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.Page
import sh.cappyt.atrio.PageStack

class DeviceStartTest {
    @Test
    fun aNewStartHoldsNoRequest() {
        assertNull(DeviceStart().take())
    }

    @Test
    fun thePageReadsTheRequestOnce() {
        val start = DeviceStart()
        start.set(Section.AppProfiles, "org.dolphinemu")
        assertEquals(DeviceStartRequest(Section.AppProfiles, "org.dolphinemu"), start.take())
        assertNull(start.take())
    }

    @Test
    fun aNewRequestReplacesTheOneThatWaits() {
        val start = DeviceStart()
        start.set(Section.AppProfiles, "a")
        start.set(Section.AppProfiles, "b")
        assertEquals("b", start.take()?.packageName)
    }

    @Test
    fun theStackKeepsTheOrderOfTheHubCall() {
        val pages = PageStack()
        val start = DeviceStart()
        pages.push(Page.Library)
        start.set(Section.AppProfiles, "a")
        pages.push(Page.Device)
        assertEquals(Page.Device, pages.top)
        assertEquals(Section.AppProfiles, start.take()?.section)
        pages.pop()
        assertEquals(Page.Library, pages.top)
    }
}
