package sh.cappyt.atrio

/**
 * The view of one window, with the layout parameters [P] of its window. [add] and [remove] talk to the window manager. A view that [add] took is removed even when
 * it is not attached to its window yet: the attach comes with the first frame. [onGone] runs when [clear] removes the
 * current view, not when [replace] swaps it for the next one.
 */
internal class WindowSlot<V : Any, P>(
    private val add: (V, P) -> Unit,
    private val remove: (V) -> Unit,
    private val onGone: () -> Unit = {},
) {
    var current: V? = null
        private set

    fun replace(view: V, params: P) {
        current?.let(remove)
        current = null
        add(view, params)
        current = view
    }

    fun clear() {
        val view = current ?: return
        current = null
        remove(view)
        onGone()
    }
}
