package sh.cappyt.atrio

import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.input.Action

class OverlayKeyTest {
    private val actions = mutableListOf<Action>()
    private val heldEnded = mutableListOf<String>()
    private val hold = FocusHold({ heldEnded += "start" }, { heldEnded += "cancel" }, { heldEnded += "release" })

    private fun key(input: InputAdapter, code: Int, action: Int = KeyEvent.ACTION_DOWN) =
        overlayKey(input, hold, code, action, 0, 1000)

    @Test
    fun theVolumeKeysGoBackToTheSystem() = runTest {
        val input = InputAdapter(backgroundScope, { 0L }, { actions += it })
        assertFalse(key(input, KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(key(input, KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(emptyList(), actions)
    }

    @Test
    fun aKeyOfTheKeyMapIsHandledAndRunsItsAction() = runTest {
        val input = InputAdapter(backgroundScope, { 0L }, { actions += it })
        assertTrue(key(input, KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(listOf(Action.MoveUp), actions)
    }

    @Test
    fun theFocusHoldSeesAKeyThatGoesBackToTheSystem() = runTest {
        val input = InputAdapter(backgroundScope, { 0L }, { actions += it })
        key(input, KeyEvent.KEYCODE_VOLUME_UP)
        hold.closing()
        assertEquals(listOf("start"), heldEnded)
        key(input, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_UP)
        assertEquals(listOf("start", "cancel", "release"), heldEnded)
    }
}
