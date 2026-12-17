package sh.cappyt.atrio.input

object FocusGrid {
    /** Keeps [index] inside a grid of [count] items. An empty grid gives 0. */
    fun clamp(index: Int, count: Int): Int = index.coerceIn(0, maxOf(count - 1, 0))

    /**
     * Moves in a grid that fills its rows from the left. The focus stops at every edge. A move down
     * into a missing cell of the last row goes to the last item. Any other action leaves the focus
     * where it is.
     */
    fun move(index: Int, columns: Int, count: Int, action: Action): FocusResult<Int> {
        val from = clamp(index, count)
        if (count == 0 || columns < 1) return FocusResult(from, from != index)
        val column = from % columns
        val to = when (action) {
            Action.MoveLeft -> if (column > 0) from - 1 else from
            Action.MoveRight -> if (column < columns - 1 && from + 1 < count) from + 1 else from
            Action.MoveUp -> if (from >= columns) from - columns else from
            Action.MoveDown -> when {
                from + columns < count -> from + columns
                from / columns < (count - 1) / columns -> count - 1
                else -> from
            }
            else -> from
        }
        return FocusResult(to, to != index)
    }
}
