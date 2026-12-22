package sh.cappyt.atrio.driver

import sh.cappyt.atrio.schemes.SchemeElement
import sh.cappyt.atrio.schemes.SchemeHeader
import sh.cappyt.atrio.schemes.TouchScheme

/** The stored keys of the input settings, null when they are absent or do not parse. */
data class InputKeys(
    val flip: Int? = null,
    val noGamepad: Int? = null,
    val triggerMode: Int? = null,
    val m1: Int? = null,
    val m2: Int? = null,
    val back: Int? = null,
    val leftDeadZone: Float? = null,
    val rightDeadZone: Float? = null,
    val l2DeadZone: Float? = null,
    val r2DeadZone: Float? = null,
)

/** What the Controller Driver gets from the input settings. */
object InputRules {
    private const val KEY = 2001
    private const val LEFT_STICK = 2001
    private const val RIGHT_STICK = 2002
    private const val STICK_DEAD_ZONE = 0.05f
    private const val TRIGGER_DEAD_ZONE = 0.15f

    fun header(keys: InputKeys): SchemeHeader =
        SchemeHeader(if (keys.flip == 1) "flipped_gamepad" else "gamepad", builtIn = true, readOnly = true, time = 1, version = 0)

    /** The button map that applies to each input that a Touch Scheme does not hold. */
    fun fallback(keys: InputKeys): TouchScheme = TouchScheme(
        listOf(
            stick("LEFT_JOYSTICK", LEFT_STICK, 1500, 8000),
            stick("RIGHT_JOYSTICK", RIGHT_STICK, 8500, 8000),
            key("UP", 19, 1500, 3500),
            key("DOWN", 20, 1500, 5500),
            key("LEFT", 21, 900, 4500),
            key("RIGHT", 22, 2100, 4500),
            key("L1", 102, 900, 1350),
            key("L2", 104, 1500, 1350),
            key("L3", 106, 2100, 1350),
            key("R1", 103, 7900, 1350),
            key("R2", 105, 8500, 1350),
            key("R3", 107, 9100, 1350),
            key("SELECT", 109, 4400, 8750),
            key("START", 108, 5600, 8750),
            key("HOME", 3, 4400, 7200),
            key("M1", keys.m1 ?: 98, 9250, 4000),
            key("M2", keys.m2 ?: 101, 9250, 4000),
            key("BACK", keys.back ?: 4, 5600, 7200),
        ),
    )

    fun gamepadName(keys: InputKeys): String = when {
        keys.noGamepad == 1 -> "None Controller"
        keys.flip == 1 -> "X-Box Controller"
        else -> "Retroid Pocket Controller"
    }

    /** The trigger mode: 0 analog, 1 digital, 2 both. */
    fun analogTriggers(keys: InputKeys): Boolean = (keys.triggerMode ?: 2) != 1

    fun digitalTriggers(keys: InputKeys): Boolean = (keys.triggerMode ?: 2) != 0

    /** Left and right. */
    fun stickDeadZones(keys: InputKeys): List<Float> = listOf(keys.leftDeadZone, keys.rightDeadZone).map { share(it, STICK_DEAD_ZONE) }

    /** L2 and R2. */
    fun triggerDeadZones(keys: InputKeys): List<Float> = listOf(keys.l2DeadZone, keys.r2DeadZone).map { share(it, TRIGGER_DEAD_ZONE) }

    private fun share(value: Float?, default: Float) = value?.takeIf { it in 0f..1f } ?: default

    private fun key(name: String, code: Int, x: Int, y: Int) =
        SchemeElement(isStick = false, name = name, type = KEY, x = x, y = y, radius = 850, hidden = true, targetCode = code)

    private fun stick(name: String, type: Int, x: Int, y: Int) =
        SchemeElement(isStick = true, name = name, type = type, x = x, y = y, radius = 1500, hidden = true)
}
