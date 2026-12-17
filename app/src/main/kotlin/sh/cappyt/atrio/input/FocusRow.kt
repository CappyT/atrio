package sh.cappyt.atrio.input

object FocusRow {
    /** Keeps [index] inside a list of [size] items. An empty list gives 0. */
    fun clamp(index: Int, size: Int): Int = index.coerceIn(0, maxOf(size - 1, 0))

    /** Moves left or right and stops at both ends. Any other action leaves the focus where it is. */
    fun move(index: Int, size: Int, action: Action): FocusResult<Int> {
        val from = clamp(index, size)
        val to = when (action) {
            Action.MoveLeft -> clamp(from - 1, size)
            Action.MoveRight -> clamp(from + 1, size)
            else -> from
        }
        return FocusResult(to, to != index)
    }
}
