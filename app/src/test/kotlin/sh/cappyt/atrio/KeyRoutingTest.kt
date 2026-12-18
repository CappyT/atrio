package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.input.Action

class KeyRoutingTest {
    @Test
    fun withTheTextFocusEachKeyGoesToTheFieldButBack() {
        for (action in Action.entries) {
            assertEquals(action != Action.Back, keyGoesToText(true, action), "$action")
        }
        assertEquals(true, keyGoesToText(true, null))
    }

    @Test
    fun withNoTextFocusNoKeyGoesToTheField() {
        for (action in Action.entries + null) assertEquals(false, keyGoesToText(false, action), "$action")
    }
}
