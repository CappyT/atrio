package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Keys

class InputAdapterTest {
    private val ran = mutableListOf<Action>()
    private var textFocus = false

    private fun adapter(scope: CoroutineScope) = InputAdapter(scope, { 0L }, ran::add) { textFocus }

    @Test
    fun aFirstPressRunsItsActionAndTheUpAndTheRepeatDoNot() = runTest {
        val input = adapter(backgroundScope)
        assertTrue(input.key(Keys.BUTTON_A, down = true, repeatCount = 0, eventTime = 1000))
        assertTrue(input.key(Keys.BUTTON_A, down = true, repeatCount = 1, eventTime = 1500))
        assertTrue(input.key(Keys.BUTTON_A, down = false, repeatCount = 0, eventTime = 1600))
        assertEquals(listOf(Action.Confirm), ran)
    }

    @Test
    fun aRepeatOfAMovePassesTheLimit() = runTest {
        val input = adapter(backgroundScope)
        input.key(Keys.DPAD_DOWN, down = true, repeatCount = 0, eventTime = 1000)
        input.key(Keys.DPAD_DOWN, down = true, repeatCount = 1, eventTime = 1050)
        input.key(Keys.DPAD_DOWN, down = true, repeatCount = 2, eventTime = 1130)
        assertEquals(listOf(Action.MoveDown, Action.MoveDown), ran)
    }

    @Test
    fun aStickClickIsTakenWithNoAction() = runTest {
        val input = adapter(backgroundScope)
        assertTrue(input.key(Keys.BUTTON_THUMBL, down = true, repeatCount = 0, eventTime = 1000))
        assertEquals(emptyList(), ran)
    }

    @Test
    fun aKeyWithNoActionGoesBackToTheWindow() = runTest {
        val input = adapter(backgroundScope)
        assertFalse(input.key(keyCode = 29, down = true, repeatCount = 0, eventTime = 1000))
        assertEquals(emptyList(), ran)
    }

    @Test
    fun withTheTextFocusEachKeyButBackGoesToTheField() = runTest {
        val input = adapter(backgroundScope)
        textFocus = true
        assertFalse(input.key(Keys.BUTTON_A, down = true, repeatCount = 0, eventTime = 1000))
        assertTrue(input.key(Keys.BUTTON_B, down = true, repeatCount = 0, eventTime = 1001))
        assertEquals(listOf(Action.Back), ran)
    }
}
