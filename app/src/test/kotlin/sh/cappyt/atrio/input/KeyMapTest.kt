package sh.cappyt.atrio.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KeyMapTest {
    private val codes: Map<Action, List<Int>> = mapOf(
        Action.MoveUp to listOf(Keys.DPAD_UP),
        Action.MoveDown to listOf(Keys.DPAD_DOWN),
        Action.MoveLeft to listOf(Keys.DPAD_LEFT),
        Action.MoveRight to listOf(Keys.DPAD_RIGHT),
        Action.Confirm to listOf(Keys.BUTTON_A, Keys.DPAD_CENTER, Keys.ENTER),
        Action.Back to listOf(Keys.BUTTON_B, Keys.BACK, Keys.ESCAPE),
        Action.Options to listOf(Keys.BUTTON_X),
        Action.Secondary to listOf(Keys.BUTTON_Y),
        Action.Library to listOf(Keys.BUTTON_R1),
        Action.Home to listOf(Keys.BUTTON_L1),
        Action.Settings to listOf(Keys.BUTTON_START),
    )

    @Test
    fun keyCodesHaveTheAndroidValues() {
        assertEquals(
            listOf(4, 19, 20, 21, 22, 23, 66, 111, 96, 97, 99, 100, 102, 103, 108),
            listOf(
                Keys.BACK, Keys.DPAD_UP, Keys.DPAD_DOWN, Keys.DPAD_LEFT, Keys.DPAD_RIGHT,
                Keys.DPAD_CENTER, Keys.ENTER, Keys.ESCAPE, Keys.BUTTON_A, Keys.BUTTON_B,
                Keys.BUTTON_X, Keys.BUTTON_Y, Keys.BUTTON_L1, Keys.BUTTON_R1, Keys.BUTTON_START,
            ),
        )
    }

    @Test
    fun eachCodeGivesItsAction() {
        for ((action, list) in codes) for (code in list) {
            assertEquals(action, KeyMap.actionFor(code), "code $code")
        }
    }

    @Test
    fun everyActionHasACode() {
        assertEquals(Action.entries.toSet(), codes.keys)
    }

    @Test
    fun unmappedCodesGiveNoAction() {
        val unmapped = listOf(
            0, 24, 98, 101, 104, 105, 106, 107, 109, 110, 3, 82, Int.MIN_VALUE, Int.MAX_VALUE,
        )
        for (code in unmapped) assertNull(KeyMap.actionFor(code), "code $code")
    }

    @Test
    fun aClickOfAStickIsTakenWithNoAction() {
        for (code in listOf(Keys.BUTTON_THUMBL, Keys.BUTTON_THUMBR)) {
            assertEquals(true, KeyMap.takesWithNoAction(code), "code $code")
            assertNull(KeyMap.actionFor(code), "code $code")
        }
        for (code in listOf(Keys.BUTTON_A, Keys.DPAD_CENTER, Keys.BUTTON_START, 98, 101, 24, 25)) {
            assertEquals(false, KeyMap.takesWithNoAction(code), "code $code")
        }
    }

    @Test
    fun legendLabelsAreTheLettersOfTheKeyCodes() {
        val expected = mapOf(
            Action.Confirm to "A",
            Action.Back to "B",
            Action.Options to "X",
            Action.Secondary to "Y",
            Action.Library to "R1",
            Action.Home to "L1",
            Action.Settings to "Start",
        )
        for ((action, label) in expected) {
            assertEquals(label, KeyMap.labelFor(action), "action $action")
        }
    }

    @Test
    fun eachLegendButtonHasItsKind() {
        val expected = mapOf(
            Action.Confirm to ButtonKind.Face,
            Action.Back to ButtonKind.Face,
            Action.Options to ButtonKind.Face,
            Action.Secondary to ButtonKind.Face,
            Action.Library to ButtonKind.RightShoulder,
            Action.Home to ButtonKind.LeftShoulder,
            Action.Settings to ButtonKind.Start,
        )
        for (action in Action.entries) {
            assertEquals(expected[action], KeyMap.kindFor(action), "action $action")
            assertEquals(
                KeyMap.labelFor(action) == null,
                KeyMap.kindFor(action) == null,
                "an action has a kind when it has a label: $action",
            )
        }
    }

    @Test
    fun movesHaveNoLabel() {
        for (action in listOf(Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight)) {
            assertNull(KeyMap.labelFor(action))
        }
    }
}
