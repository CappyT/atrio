package sh.cappyt.atrio.input

/** Android key codes, copied as constants so that JVM tests need no Android class. */
object Keys {
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val ENTER = 66
    const val ESCAPE = 111
    const val BUTTON_A = 96
    const val BUTTON_B = 97
    const val BUTTON_X = 99
    const val BUTTON_Y = 100
    const val BUTTON_L1 = 102
    const val BUTTON_R1 = 103
    const val BUTTON_THUMBL = 106
    const val BUTTON_THUMBR = 107
    const val BUTTON_START = 108
}

/** The kind of a button that the legend names. The legend draws a cap for each kind. */
enum class ButtonKind { Face, LeftShoulder, RightShoulder, Start }

object KeyMap {
    private val common: Map<Int, Action> = mapOf(
        Keys.DPAD_UP to Action.MoveUp,
        Keys.DPAD_DOWN to Action.MoveDown,
        Keys.DPAD_LEFT to Action.MoveLeft,
        Keys.DPAD_RIGHT to Action.MoveRight,
        Keys.BUTTON_A to Action.Confirm,
        Keys.DPAD_CENTER to Action.Confirm,
        Keys.ENTER to Action.Confirm,
        Keys.BUTTON_B to Action.Back,
        Keys.BACK to Action.Back,
        Keys.ESCAPE to Action.Back,
        Keys.BUTTON_X to Action.Options,
        Keys.BUTTON_Y to Action.Secondary,
        Keys.BUTTON_R1 to Action.Library,
        Keys.BUTTON_L1 to Action.Home,
        Keys.BUTTON_START to Action.Settings,
    )

    private val commonLabels: Map<Action, String> = mapOf(
        Action.Confirm to "A",
        Action.Back to "B",
        Action.Options to "X",
        Action.Secondary to "Y",
        Action.Library to "R1",
        Action.Home to "L1",
        Action.Settings to "Start",
    )

    private val commonKinds: Map<Action, ButtonKind> = mapOf(
        Action.Confirm to ButtonKind.Face,
        Action.Back to ButtonKind.Face,
        Action.Options to ButtonKind.Face,
        Action.Secondary to ButtonKind.Face,
        Action.Library to ButtonKind.RightShoulder,
        Action.Home to ButtonKind.LeftShoulder,
        Action.Settings to ButtonKind.Start,
    )

    // The platform turns an unhandled click of a stick into DPAD_CENTER, which confirms.
    // The Hub takes the click so that it does nothing (owner decision).
    private val noAction: Set<Int> = setOf(Keys.BUTTON_THUMBL, Keys.BUTTON_THUMBR)

    /** True when the Hub takes [keyCode] and runs no action for it. */
    fun takesWithNoAction(keyCode: Int): Boolean = keyCode in noAction

    /** The action of [keyCode], or null when the code has none. The map is the same in each controller style. */
    fun actionFor(keyCode: Int): Action? = common[keyCode]

    /** The letter of the key code that [action] uses, or null for a move. */
    fun labelFor(action: Action): String? = commonLabels[action]

    /** The kind of the button of [action], or null for a move. */
    fun kindFor(action: Action): ButtonKind? = commonKinds[action]
}
