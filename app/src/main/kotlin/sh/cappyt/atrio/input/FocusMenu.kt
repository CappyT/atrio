package sh.cappyt.atrio.input

/** The focus of a page with a side menu: a menu entry, or a row of the content of that entry. */
data class MenuFocus(val entry: Int = 0, val inContent: Boolean = false, val row: Int = 0)

object FocusMenu {
    /** Keeps the state inside [entries] menu entries and [rows] content rows of the current entry. */
    fun clamp(focus: MenuFocus, entries: Int, rows: Int): MenuFocus {
        val entry = FocusRow.clamp(focus.entry, entries)
        val row = FocusRow.clamp(focus.row, rows)
        return MenuFocus(entry, focus.inContent && rows > 0, row)
    }

    /**
     * In the menu, up and down change the entry, and right or confirm enters the content. In the
     * content, up and down change the row and left returns to the menu. A new entry starts at row 0.
     * Confirm in the content is for the caller: the focus does not change.
     */
    fun move(focus: MenuFocus, entries: Int, rows: Int, action: Action): FocusResult<MenuFocus> {
        val from = clamp(focus, entries, rows)
        val to = if (from.inContent) {
            when (action) {
                Action.MoveUp, Action.MoveDown ->
                    from.copy(row = FocusRow.move(from.row, rows, if (action == Action.MoveUp) Action.MoveLeft else Action.MoveRight).focus)
                Action.MoveLeft -> from.copy(inContent = false)
                else -> from
            }
        } else {
            when (action) {
                Action.MoveUp, Action.MoveDown -> {
                    val entry = FocusRow.move(from.entry, entries, if (action == Action.MoveUp) Action.MoveLeft else Action.MoveRight).focus
                    if (entry == from.entry) from else MenuFocus(entry)
                }
                Action.MoveRight, Action.Confirm -> if (rows > 0) from.copy(inContent = true) else from
                else -> from
            }
        }
        return focusResult(focus, to)
    }
}
