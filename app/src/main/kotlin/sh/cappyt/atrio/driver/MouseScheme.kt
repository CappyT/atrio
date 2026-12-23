package sh.cappyt.atrio.driver

import sh.cappyt.atrio.schemes.SchemeElement
import sh.cappyt.atrio.schemes.SchemeHeader
import sh.cappyt.atrio.schemes.SchemeInputs
import sh.cappyt.atrio.schemes.TouchScheme

/** The settings of the mouse mode. The speeds are in percent. */
data class MouseSettings(val pointer: Int = 50, val scroll: Int = 100, val rightStick: Boolean = false) {
    companion object {
        val Speeds: List<Int> = (20..100 step 10).toList()

        fun of(pointer: String?, scroll: String?, stick: String?): MouseSettings {
            fun speed(text: String?, default: Int) = text?.trim()?.toIntOrNull()?.coerceIn(Speeds.first(), Speeds.last()) ?: default
            return MouseSettings(speed(pointer, 50), speed(scroll, 100), stick?.trim() == "1")
        }
    }
}

/** The scheme that makes a mouse of the gamepad. Home is never part of it: it opens the Overlay, the way out. */
object MouseScheme {
    /** An id of its own: Game Assistant replaces a scheme only when the id is not the one of its own scheme. */
    val Header = SchemeHeader("atrio:mouse", builtIn = true, readOnly = true, time = 1, version = 0)

    private const val POINTER = 3001
    private const val SCROLL = 3003
    private const val CLICK = 3015
    private const val KEY = 2001
    private const val ZOOM_IN = 4019
    private const val ZOOM_OUT = 4020
    private const val VOLUME_UP = 24
    private const val VOLUME_DOWN = 25
    private const val BACK = 4
    private const val RECENTS = 187
    private const val HOME = 3

    /** A percent on both axes. */
    private const val PERCENT = 10_001

    fun scheme(settings: MouseSettings): TouchScheme {
        val sticks = listOf(SchemeInputs.LeftStick, SchemeInputs.RightStick).let { if (settings.rightStick) it.reversed() else it }
        return TouchScheme(
            listOf(
                stick(sticks[0], POINTER, 5000, 7500, settings.pointer).copy(mouseMode = 2),
                stick(sticks[1], SCROLL, 2500, 5000, settings.scroll),
                key("A", CLICK, 4200, 3800),
                key("B", KEY, target = BACK),
                key("X", KEY, target = RECENTS),
                key("Y", KEY, target = HOME),
                key("R1", ZOOM_IN, 4200, 1550),
                key("L1", ZOOM_OUT, 5800, 1550),
                key("R2", KEY, target = VOLUME_UP),
                key("L2", KEY, target = VOLUME_DOWN),
            ),
        )
    }

    private fun stick(name: String, type: Int, x: Int, y: Int, percent: Int) =
        SchemeElement(isStick = true, name = name, type = type, x = x, y = y, radius = 1500, sensitivity = percent * PERCENT, hidden = true)

    private fun key(name: String, type: Int, x: Int = 0, y: Int = 0, target: Int = 0) = SchemeElement(
        isStick = false, name = name, type = type, x = x, y = y, radius = 850, hidden = true, targetCode = target, width = 1500,
        duration = 300, followIndicator = true,
    )
}
