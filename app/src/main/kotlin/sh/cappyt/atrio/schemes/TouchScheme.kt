package sh.cappyt.atrio.schemes

/** The inputs that the editor offers, by their names in the Controller Driver. */
object SchemeInputs {
    const val LeftStick = "LEFT_JOYSTICK"
    const val RightStick = "RIGHT_JOYSTICK"

    val Keys = listOf(
        "A", "B", "X", "Y", "L1", "R1", "L2", "R2", "L3", "R3", "UP", "DOWN", "LEFT", "RIGHT", "SELECT", "START", "M1", "M2",
    )
    val Sticks = listOf(LeftStick, RightStick)
}

/** The type numbers of the Controller Driver. A key and a stick have their own numbers. */
object SchemeTypes {
    const val Tap = 4001
    const val SwipeUp = 4011
    const val SwipeDown = 4012
    const val SwipeLeft = 4013
    const val SwipeRight = 4014
    const val Stick = 5001
    const val FixedStick = 5005

    val Taps = 4001..4004
    val Swipes = listOf(SwipeUp, SwipeDown, SwipeLeft, SwipeRight)
}

enum class ElementKind { Tap, Swipe, Stick, Other }

/**
 * One element with every value of the vendor format, so a built-in scheme goes to the Controller Driver unchanged.
 * [x] and [y] are shares of the width and the height, and [radius] is a share of the height, from 0 to [Max].
 */
data class SchemeElement(
    val isStick: Boolean,
    val name: String,
    val type: Int,
    val x: Int = Centre,
    val y: Int = Centre,
    val radius: Int = 0,
    val sensitivity: Int = FullSensitivity,
    val hidden: Boolean = false,
    val targetCode: Int = 0,
    val speed: Int = 0,
    val width: Int = 0,
    val duration: Int = 0,
    val combType: Int = 0,
    val exclusiveJoystick: Boolean = false,
    val reverseX: Boolean = false,
    val reverseY: Boolean = false,
    val followIndicator: Boolean = false,
    val minRadius: Float = 0f,
    val macroName: String? = null,
    val macroCancellationKey: String? = null,
    val mouseMode: Int = 0,
    val swipeUpOut: Int = 0,
    val swipeUpScale: Int = 0,
    val swipeUpPercentage: Int = 0,
) {
    val kind: ElementKind
        get() = when {
            isStick -> if (type == SchemeTypes.Stick || type == SchemeTypes.FixedStick) ElementKind.Stick else ElementKind.Other
            type in SchemeTypes.Taps -> ElementKind.Tap
            type in SchemeTypes.Swipes -> ElementKind.Swipe
            else -> ElementKind.Other
        }

    val touchCenter: Int get() = x * (Max + 1) + y

    fun at(x: Int, y: Int): SchemeElement = copy(x = x.coerceIn(0, Max), y = y.coerceIn(0, Max))

    companion object {
        const val Max = 9999
        const val Centre = 5000
        const val FullSensitivity = 1_000_100
        const val DefaultLength = 50
        const val DefaultStickRadius = 1500

        fun tap(name: String) = SchemeElement(isStick = false, name = name, type = SchemeTypes.Tap)

        fun swipe(name: String) =
            SchemeElement(isStick = false, name = name, type = SchemeTypes.SwipeUp, width = DefaultLength)

        fun stick(name: String) =
            SchemeElement(isStick = true, name = name, type = SchemeTypes.Stick, radius = DefaultStickRadius)
    }
}

data class TouchScheme(val elements: List<SchemeElement> = emptyList(), val on: Boolean = true) {
    companion object {
        val Empty = TouchScheme()
    }
}

/** A scheme that Game Assistant ships, with its title. */
data class BuiltInScheme(val title: String, val scheme: TouchScheme)
