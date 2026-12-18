package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class ActionRoutingTest {
    private class Rig {
        val pages = PageStack()
        val reported = mutableListOf<Outcome>()
        val logged = mutableListOf<Triple<Action, Page, Outcome>>()
        val panel = PanelLayer(pages)
        val router = ActionRouter(pages, { reported += it }, { a, p, o -> logged += Triple(a, p, o) }, panel)
    }

    private fun Rig.at(page: Page) {
        pages.reset()
        if (page != Page.Home) pages.push(page)
    }

    @Test
    fun defaultOfEachActionForEachPage() {
        val expected = mapOf(
            Action.Back to mapOf(Page.Home to Fallback.Nothing, Page.Library to Fallback.Pop, Page.Settings to Fallback.Pop, Page.Device to Fallback.Pop),
            Action.Home to Page.entries.associateWith { Fallback.Reset },
            Action.Settings to mapOf(
                Page.Home to Fallback.OpenSettings,
                Page.Library to Fallback.OpenSettings,
                Page.Settings to Fallback.Nothing,
                Page.Device to Fallback.OpenSettings,
            ),
            Action.Library to mapOf(Page.Home to Fallback.OpenLibrary),
            Action.Secondary to mapOf(Page.Home to Fallback.OpenPanel, Page.Library to Fallback.OpenPanel),
        )
        for (action in Action.entries) {
            for (page in Page.entries) {
                assertEquals(expected[action]?.get(page) ?: Fallback.Nothing, fallbackFor(action, page), "$action on $page")
            }
        }
    }

    @Test
    fun feedbackOfEachOutcome() {
        assertNull(feedbackFor(Outcome.NotHandled))
        assertNull(feedbackFor(Outcome.Silent))
        assertEquals(FeedbackCall.FocusMove, feedbackFor(Outcome.Moved))
        assertEquals(FeedbackCall.Confirm, feedbackFor(Outcome.Confirmed))
        assertEquals(FeedbackCall.Back, feedbackFor(Outcome.Closed))
        assertEquals(FeedbackCall.PageOpen, feedbackFor(Outcome.Opened))
        assertEquals(Outcome.entries.size, 6)
    }

    @Test
    fun libraryOpensFromHomeThenBackReturns() {
        val rig = Rig()
        assertEquals(Outcome.Opened, rig.router.act(Action.Library))
        assertEquals(Page.Library, rig.pages.top)
        assertEquals(Outcome.Closed, rig.router.act(Action.Back))
        assertEquals(Page.Home, rig.pages.top)
        assertEquals(Outcome.NotHandled, rig.router.act(Action.Back))
        assertEquals(Page.Home, rig.pages.top)
        assertEquals(listOf(Outcome.Opened, Outcome.Closed, Outcome.NotHandled), rig.reported)
    }

    @Test
    fun homeResetsTheStackWithNoFeedback() {
        val rig = Rig()
        rig.at(Page.Library)
        rig.pages.push(Page.Settings)
        assertEquals(Outcome.Silent, rig.router.act(Action.Home))
        assertEquals(Page.Home, rig.pages.top)
        assertEquals(false, rig.pages.pop())
        assertNull(feedbackFor(rig.reported.last()))
    }

    @Test
    fun settingsOpensOnceAndLibraryOnlyFromHome() {
        val rig = Rig()
        assertEquals(Outcome.Opened, rig.router.act(Action.Settings))
        assertEquals(Outcome.NotHandled, rig.router.act(Action.Settings))
        assertEquals(Outcome.NotHandled, rig.router.act(Action.Library))
        assertEquals(Page.Settings, rig.pages.top)
    }

    @Test
    fun anOtherActionDoesNothingByDefault() {
        val rig = Rig()
        for (action in listOf(Action.Confirm, Action.Options, Action.MoveLeft)) {
            assertEquals(Outcome.NotHandled, rig.router.act(action))
        }
        assertEquals(Page.Home, rig.pages.top)
    }

    @Test
    fun eachOpenOfThePanelCountsAsANewOpeningAndARefusedOpenDoesNot() {
        val rig = Rig()
        assertEquals(0, rig.panel.openings)
        assertTrue(rig.panel.show())
        assertEquals(1, rig.panel.openings)
        assertEquals(false, rig.panel.show())
        assertEquals(1, rig.panel.openings)
        rig.panel.close()
        assertTrue(rig.panel.show())
        assertEquals(2, rig.panel.openings)
        rig.panel.close()
        rig.pages.push(Page.Device)
        assertEquals(false, rig.panel.show())
        assertEquals(2, rig.panel.openings)
    }

    @Test
    fun theSecondaryActionOpensThePanelOnAPageThatDoesNotHandleIt() {
        for (page in listOf(Page.Home, Page.Library)) {
            val rig = Rig()
            rig.at(page)
            assertEquals(Outcome.Opened, rig.router.act(Action.Secondary), "$page")
            assertEquals(true, rig.panel.open)
            assertEquals(page, rig.pages.top)
            assertEquals(listOf(Outcome.Opened), rig.reported)
        }
        for (page in listOf(Page.Settings, Page.Device)) {
            val rig = Rig()
            rig.at(page)
            assertEquals(Outcome.NotHandled, rig.router.act(Action.Secondary), "$page")
            assertEquals(false, rig.panel.open)
        }
    }

    @Test
    fun aPageThatHandlesTheSecondaryActionKeepsIt() {
        val rig = Rig()
        rig.router.register(rig.pages.topId) { if (it == Action.Secondary) Outcome.Silent else Outcome.NotHandled }
        assertEquals(Outcome.Silent, rig.router.act(Action.Secondary))
        assertEquals(false, rig.panel.open)
    }

    // The layer of the panel

    private fun Rig.opened(): Rig = also { check(router.act(Action.Secondary) == Outcome.Opened) }

    @Test
    fun thePanelHandlerGetsEachActionAndThePageHandlerGetsNone() {
        val rig = Rig()
        val page = mutableListOf<Action>()
        val panel = mutableListOf<Action>()
        rig.router.register(rig.pages.topId) { page += it; Outcome.Moved }
        rig.router.registerPanel { panel += it; Outcome.Silent }
        rig.panel.show()
        for (action in Action.entries) assertEquals(Outcome.Silent, rig.router.act(action), "$action")
        assertEquals(Action.entries.toList(), panel)
        assertEquals(emptyList<Action>(), page)
        assertEquals(Page.Home, rig.pages.top)
    }

    @Test
    fun theDefaultsOfThePageDoNotRunWhileThePanelIsOpen() {
        val rig = Rig().opened()
        for (action in listOf(Action.Library, Action.Settings, Action.Home, Action.Confirm, Action.MoveLeft)) {
            assertEquals(Outcome.NotHandled, rig.router.act(action), "$action")
        }
        assertEquals(Page.Home, rig.pages.top)
        assertEquals(1, rig.pages.ids.size)
        assertEquals(true, rig.panel.open)
    }

    @Test
    fun backClosesThePanel() {
        val rig = Rig().opened()
        assertEquals(Outcome.Closed, rig.router.act(Action.Back))
        assertEquals(false, rig.panel.open)
        assertEquals(Page.Home, rig.pages.top)
    }

    @Test
    fun theSecondaryActionClosesThePanel() {
        val rig = Rig().opened()
        assertEquals(Outcome.Closed, rig.router.act(Action.Secondary))
        assertEquals(false, rig.panel.open)
    }

    @Test
    fun theOptionsActionClosesThePanelAndOpensTheDevicePage() {
        val rig = Rig()
        rig.at(Page.Library)
        rig.opened()
        assertEquals(Outcome.Opened, rig.router.act(Action.Options))
        assertEquals(false, rig.panel.open)
        assertEquals(Page.Device, rig.pages.top)
        assertEquals(Outcome.Closed, rig.router.act(Action.Back))
        assertEquals(Page.Library, rig.pages.top)
    }

    @Test
    fun aHomeIntentClosesThePanelAndResetsTheStack() {
        val rig = Rig()
        rig.at(Page.Library)
        rig.opened()
        rig.panel.onHomeIntent()
        assertEquals(false, rig.panel.open)
        assertEquals(Page.Home, rig.pages.top)
        assertEquals(1, rig.pages.ids.size)
    }

    @Test
    fun theStopOfTheActivityClosesThePanel() {
        val rig = Rig().opened()
        rig.panel.onStop()
        assertEquals(false, rig.panel.open)
        assertEquals(Page.Home, rig.pages.top)
    }

    @Test
    fun aPanelHandlerThatHandlesBackKeepsTheClose() {
        val rig = Rig().opened()
        rig.router.registerPanel { if (it == Action.Back) Outcome.Silent else Outcome.NotHandled }
        assertEquals(Outcome.Silent, rig.router.act(Action.Back))
        assertEquals(true, rig.panel.open)
        assertEquals(Outcome.Closed, rig.router.act(Action.Secondary))
    }

    @Test
    fun theHandlerOfAClosedPanelIsNotUsed() {
        val rig = Rig()
        rig.router.registerPanel { Outcome.Confirmed }
        assertEquals(Outcome.NotHandled, rig.router.act(Action.Confirm))
    }

    @Test
    fun unregisterRemovesOnlyItsOwnPanelHandler() {
        val rig = Rig().opened()
        val first = rig.router.registerPanel { Outcome.Confirmed }
        val second = rig.router.registerPanel { Outcome.Moved }
        first()
        assertEquals(Outcome.Moved, rig.router.act(Action.MoveUp))
        second()
        assertEquals(Outcome.NotHandled, rig.router.act(Action.MoveUp))
    }

    @Test
    fun thePanelOpensOnlyOverTheHomeScreenAndTheLibrary() {
        val rig = Rig()
        rig.at(Page.Settings)
        assertEquals(false, rig.panel.show())
        rig.at(Page.Device)
        assertEquals(false, rig.panel.show())
        rig.at(Page.Home)
        assertEquals(true, rig.panel.show())
        assertEquals(false, rig.panel.show())
    }

    @Test
    fun theHandlerOfThePageInFrontAnswersFirst() {
        val rig = Rig()
        rig.at(Page.Library)
        rig.router.register(rig.pages.topId) { if (it == Action.Back) Outcome.Silent else Outcome.Moved }
        assertEquals(Outcome.Silent, rig.router.act(Action.Back))
        assertEquals(Page.Library, rig.pages.top)
        assertEquals(Outcome.Moved, rig.router.act(Action.MoveDown))
    }

    @Test
    fun aHandlerThatDoesNotHandleLeavesTheDefault() {
        val rig = Rig()
        rig.at(Page.Settings)
        rig.router.register(rig.pages.topId) { Outcome.NotHandled }
        assertEquals(Outcome.Closed, rig.router.act(Action.Back))
        assertEquals(Page.Home, rig.pages.top)
    }

    @Test
    fun aHandlerOfAPageUnderTheTopIsNotUsed() {
        val rig = Rig()
        rig.router.register(rig.pages.topId) { Outcome.Confirmed }
        rig.at(Page.Library)
        assertEquals(Outcome.NotHandled, rig.router.act(Action.Confirm))
    }

    @Test
    fun unregisterRemovesOnlyItsOwnHandler() {
        val rig = Rig()
        val id = rig.pages.topId
        val first = rig.router.register(id) { Outcome.Confirmed }
        val second = rig.router.register(id) { Outcome.Moved }
        first()
        assertEquals(Outcome.Moved, rig.router.act(Action.Confirm))
        second()
        assertEquals(Outcome.NotHandled, rig.router.act(Action.Confirm))
    }

    @Test
    fun eachActionIsLoggedWithItsPageAndOutcome() {
        val rig = Rig()
        rig.router.act(Action.Library)
        assertEquals(listOf(Triple(Action.Library, Page.Home, Outcome.Opened)), rig.logged)
        assertTrue(rig.reported.single() == Outcome.Opened)
    }

    @Test
    fun readingsRunOnlyWhenResumedOnHomeOrLibrary() {
        assertEquals(true, readingsActive(true, Page.Home))
        assertEquals(true, readingsActive(true, Page.Library))
        assertEquals(true, readingsActive(true, Page.Device))
        assertEquals(false, readingsActive(true, Page.Settings))
        for (page in Page.entries) assertEquals(false, readingsActive(false, page))
    }

    @Test
    fun theDeviceFunctionsRunOnlyWhileASurfaceWithThemIsInFront() {
        assertEquals(true, functionsActive(true, Page.Device, false))
        assertEquals(true, functionsActive(true, Page.Home, true))
        assertEquals(true, functionsActive(true, Page.Library, true))
        for (page in Page.entries) {
            assertEquals(false, functionsActive(false, page, true), "paused on $page")
            if (page != Page.Device) assertEquals(false, functionsActive(true, page, false), "$page")
        }
    }
}
