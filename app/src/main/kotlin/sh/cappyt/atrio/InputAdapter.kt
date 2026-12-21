package sh.cappyt.atrio

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.CoroutineScope
import sh.cappyt.atrio.design.LegendCap
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.ButtonKind
import sh.cappyt.atrio.input.KeyMap
import sh.cappyt.atrio.input.RepeatLimit

/**
 * Turns the key events and the gamepad motion events of a window into actions for [run]. The activity of the Hub and
 * the Overlay window share it. A call that returns false is an event that the window handles as it always does.
 * While [textFocus] is true, each key but back goes to the text field and the motion events go to the platform.
 */
class InputAdapter(
    scope: CoroutineScope,
    now: () -> Long,
    private val run: (Action) -> Unit,
    private val textFocus: () -> Boolean = { false },
) {
    private val limit = RepeatLimit()
    private val presses = KeyPresses(limit)
    private val sticks = StickInput(scope, now, run, limit)

    fun key(event: KeyEvent): Boolean {
        DebugOptions.logKey(event)
        return key(event.keyCode, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.eventTime)
    }

    internal fun key(keyCode: Int, down: Boolean, repeatCount: Int, eventTime: Long): Boolean {
        if (KeyMap.takesWithNoAction(keyCode)) return true
        val action = KeyMap.actionFor(keyCode)
        if (action == null || keyGoesToText(textFocus(), action)) return false
        if (down && presses.shouldRun(action, repeatCount, eventTime)) run(action)
        return true
    }

    fun motion(event: MotionEvent): Boolean {
        val joystick = event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!joystick || event.action != MotionEvent.ACTION_MOVE) return false
        if (textFocus()) {
            // The platform turns the motion into D-pad keys, which move the cursor of the text field.
            sticks.stop()
            return false
        }
        // The D-pad can come as hat axes. The platform would turn an event that nothing consumed into D-pad keys,
        // and it repeats them for ever when it misses the release. So the hat moves through its own driver.
        sticks.update(
            event.getAxisValue(MotionEvent.AXIS_X),
            event.getAxisValue(MotionEvent.AXIS_Y),
            event.getAxisValue(MotionEvent.AXIS_HAT_X),
            event.getAxisValue(MotionEvent.AXIS_HAT_Y),
        )
        return true
    }

    /** Releases a held stick or hat. */
    fun stop() = sticks.stop()

    fun onWindowFocusChanged(hasFocus: Boolean) = sticks.onWindowFocusChanged(hasFocus)
}

/** The legend entry of [action]: the letter of its button in the cap of that button's kind. A tap runs [onClick]. */
internal fun legendEntryFor(action: Action, text: String, onClick: () -> Unit): LegendEntry {
    val cap = when (KeyMap.kindFor(action)) {
        ButtonKind.LeftShoulder -> LegendCap.BumperLeft
        ButtonKind.RightShoulder -> LegendCap.BumperRight
        ButtonKind.Face, ButtonKind.Start, null -> LegendCap.Round
    }
    return LegendEntry(KeyMap.labelFor(action).orEmpty(), text, cap, onClick)
}
