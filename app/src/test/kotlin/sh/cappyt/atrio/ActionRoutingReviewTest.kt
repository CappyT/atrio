package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class ActionRoutingReviewTest {
    /** A page registers its handler when it composes, one frame after the push. [compose] is that frame. */
    private class Rig {
        val pages = PageStack()
        val reported = mutableListOf<Outcome>()
        val router = ActionRouter(pages, { reported += it })
        val seen = mutableListOf<Pair<Int, Action>>()

        fun compose() {
            val id = pages.topId
            router.register(id) { action ->
                seen += id to action
                if (action.isMove) Outcome.Moved else Outcome.NotHandled
            }
        }
    }

    // Accepted (review finding 4): between a page change and the first frame of the new page, an action gets the
    // default of its action, and the Hub does not queue it. On the device, `input keyevent BUTTON_R1 DPAD_RIGHT`
    // (7 ms apart) logs `action=MoveRight page=Library outcome=NotHandled`.
    @Test
    fun aMoveThatComesBeforeTheLibraryComposesGetsTheDefaultOfAMove() {
        val rig = Rig()
        rig.compose()
        assertEquals(Outcome.Opened, rig.router.act(Action.Library))
        val library = rig.pages.topId
        assertEquals(Outcome.NotHandled, rig.router.act(Action.MoveRight))
        rig.compose()
        assertEquals(emptyList(), rig.seen.filter { it.first == library })
    }

    // On the device, `input keyevent BUTTON_L1 DPAD_RIGHT` (24 ms apart) logs `action=MoveRight page=Home outcome=NotHandled`.
    @Test
    fun aMoveThatComesBeforeTheNewHomeEntryComposesGetsTheDefaultOfAMove() {
        val rig = Rig()
        rig.compose()
        rig.router.act(Action.Library)
        rig.compose()
        assertEquals(Outcome.Silent, rig.router.act(Action.Home))
        val home = rig.pages.topId
        assertEquals(Outcome.NotHandled, rig.router.act(Action.MoveRight))
        rig.compose()
        assertEquals(emptyList(), rig.seen.filter { it.first == home })
    }

    @Test
    fun theHandlerOfTheEntryBelowNeverAnswersForThePageOnTop() {
        val rig = Rig()
        rig.compose()
        val home = rig.pages.topId
        rig.router.act(Action.Library)
        val afterPush = rig.seen.size
        rig.router.act(Action.MoveDown)
        rig.router.act(Action.Confirm)
        assertEquals(emptyList(), rig.seen.drop(afterPush).filter { it.first == home })
    }

    @Test
    fun backBeforeTheLibraryComposesClosesIt() {
        val rig = Rig()
        rig.compose()
        rig.router.act(Action.Library)
        assertEquals(Outcome.Closed, rig.router.act(Action.Back))
        assertEquals(Page.Home, rig.pages.top)
    }
}
