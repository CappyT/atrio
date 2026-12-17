package sh.cappyt.atrio.input

/** The focus after an action, and whether it moved, so that the caller plays the focus sound only for a real move. */
data class FocusResult<T>(val focus: T, val changed: Boolean)

internal fun <T> focusResult(before: T, after: T) = FocusResult(after, before != after)
