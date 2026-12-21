package sh.cappyt.atrio

import android.view.KeyEvent

/**
 * The Overlay window keeps the focus after the key that closes the Overlay, until that key is up or [LIMIT_MILLIS] pass.
 * The app then gets no up without a down. The window calls [keyDown] and [keyUp] for each key event it gets, [closing]
 * when the Overlay closes, and [timerEnded] when the timer of [startTimer] ends. [release] runs once for each [closing].
 */
class FocusHold(
    private val startTimer: (Long) -> Unit,
    private val cancelTimer: () -> Unit,
    private val release: () -> Unit,
) {
    private val down = HashSet<Int>()

    var holding = false
        private set

    fun keyDown(keyCode: Int) {
        down += keyCode
    }

    fun keyUp(keyCode: Int) {
        down -= keyCode
        if (holding && down.isEmpty()) end()
    }

    fun closing() {
        if (holding) return
        if (down.isEmpty()) {
            release()
            return
        }
        holding = true
        startTimer(LIMIT_MILLIS)
    }

    fun timerEnded() {
        if (holding) end()
    }

    /** The Overlay opens again, or its window goes: no key and no timer carries over. */
    fun reset() {
        down.clear()
        if (holding) cancelTimer()
        holding = false
    }

    private fun end() {
        holding = false
        cancelTimer()
        release()
    }

    companion object {
        const val LIMIT_MILLIS = 300L
    }
}

/**
 * What the Overlay window answers for a key event. A key that the key map uses is handled and kept from the app. Any
 * other key, such as a volume key, goes back to the system. [hold] sees each key either way.
 */
internal fun overlayKey(input: InputAdapter, hold: FocusHold, keyCode: Int, action: Int, repeatCount: Int, eventTime: Long): Boolean {
    if (action == KeyEvent.ACTION_DOWN) hold.keyDown(keyCode)
    val handled = input.key(keyCode, action == KeyEvent.ACTION_DOWN, repeatCount, eventTime)
    if (action == KeyEvent.ACTION_UP) hold.keyUp(keyCode)
    return handled
}
