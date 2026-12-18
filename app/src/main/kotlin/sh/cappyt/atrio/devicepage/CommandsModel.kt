package sh.cappyt.atrio.devicepage

import sh.cappyt.atrio.R
import sh.cappyt.atrio.commands.CommandGlyphs
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.NAME_LIMIT
import sh.cappyt.atrio.commands.SaveResult
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusMenu
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome

enum class EditorRow { Name, Glyph, Command, Save, Remove }

/** The rows of the remove question, in their order. */
enum class RemoveAnswer { Remove, Keep }

/**
 * The editor of one Command Tile. [id] is null for a new tile. [typing] is true while [row] has the text focus.
 * [question] is the row in focus of the remove question, and null while the question is closed.
 */
data class Editor(
    val id: Int? = null,
    val name: String = "",
    val glyph: String = CommandGlyphs.first(),
    val command: String = "",
    val row: EditorRow = EditorRow.Name,
    val typing: Boolean = false,
    val question: RemoveAnswer? = null,
) {
    /** "Remove" is a row of a tile that exists. */
    val rows: List<EditorRow> get() = EditorRow.entries.filter { it != EditorRow.Remove || id != null }

    fun withName(text: String): Editor = copy(name = text.replace("\n", "").take(NAME_LIMIT))
}

/**
 * A touch on [row] gives it the focus. The text focus of another row ends first, so the action of the touch runs on a
 * row with no field in the way.
 */
fun Editor.touchRow(row: EditorRow): Editor = copy(row = row, typing = typing && row == this.row)

fun editorOf(tile: CommandTile): Editor = Editor(tile.id, tile.name, tile.glyph, tile.command)

enum class Missing(val text: Int) {
    Name(R.string.devicepage_enter_name),
    Command(R.string.devicepage_enter_command),
    Both(R.string.devicepage_enter_both),
}

fun missing(name: String, command: String): Missing? = when {
    name.isBlank() && command.isBlank() -> Missing.Both
    name.isBlank() -> Missing.Name
    command.isBlank() -> Missing.Command
    else -> null
}

/** The commands section: the focus in the menu or in the list, and the editor while it is open. */
data class CommandsState(val focus: MenuFocus, val editor: Editor? = null)

/** The list has one row for each tile, then the row "Add a command". */
fun commandRows(tiles: List<CommandTile>): Int = tiles.size + 1

data class CommandsHandled(val state: CommandsState, val outcome: Outcome, val message: Missing? = null)

/** The answer of the commands section to an action. [save] and [remove] are the calls of the store. */
fun handleCommands(
    action: Action,
    state: CommandsState,
    tiles: List<CommandTile>,
    save: (Editor) -> SaveResult,
    remove: (Int) -> Unit,
): CommandsHandled {
    val editor = state.editor ?: return handleList(action, state, tiles)
    fun to(next: Editor?, outcome: Outcome) = CommandsHandled(state.copy(editor = next), outcome)

    if (editor.typing) {
        return if (action == Action.Back) to(editor.copy(typing = false), Outcome.Closed) else to(editor, Outcome.Silent)
    }
    editor.question?.let { answer ->
        return when (action) {
            Action.MoveUp, Action.MoveDown -> {
                val next = if (action == Action.MoveUp) RemoveAnswer.Remove else RemoveAnswer.Keep
                to(editor.copy(question = next), if (next != answer) Outcome.Moved else Outcome.Silent)
            }
            Action.Confirm -> if (answer == RemoveAnswer.Remove && editor.id != null) {
                remove(editor.id)
                val row = FocusMenu.clamp(state.focus, Section.entries.size, commandRows(tiles) - 1).row
                CommandsHandled(CommandsState(state.focus.copy(row = row)), Outcome.Confirmed)
            } else {
                to(editor.copy(question = null), Outcome.Confirmed)
            }
            Action.Back -> to(editor.copy(question = null), Outcome.Closed)
            Action.Home -> to(editor, Outcome.NotHandled)
            else -> to(editor, Outcome.Silent)
        }
    }

    val rows = editor.rows
    return when (action) {
        Action.MoveUp, Action.MoveDown -> {
            val at = rows.indexOf(editor.row) + if (action == Action.MoveUp) -1 else 1
            if (at in rows.indices) to(editor.copy(row = rows[at]), Outcome.Moved) else to(editor, Outcome.Silent)
        }
        Action.MoveLeft, Action.MoveRight -> {
            val at = CommandGlyphs.indexOf(editor.glyph) + if (action == Action.MoveLeft) -1 else 1
            if (editor.row == EditorRow.Glyph && at in CommandGlyphs.indices) {
                to(editor.copy(glyph = CommandGlyphs[at]), Outcome.Confirmed)
            } else {
                to(editor, Outcome.Silent)
            }
        }
        Action.Confirm -> when (editor.row) {
            EditorRow.Name, EditorRow.Command -> to(editor.copy(typing = true), Outcome.Confirmed)
            EditorRow.Glyph -> to(editor, Outcome.NotHandled)
            EditorRow.Save -> saved(state, editor, tiles, save)
            // The focus starts on "Keep": a second confirm alone never removes a tile.
            EditorRow.Remove -> to(editor.copy(question = RemoveAnswer.Keep), Outcome.Opened)
        }
        // Back drops the changes of the editor.
        Action.Back -> to(null, Outcome.Closed)
        else -> to(editor, Outcome.NotHandled)
    }
}

private fun saved(state: CommandsState, editor: Editor, tiles: List<CommandTile>, save: (Editor) -> SaveResult): CommandsHandled {
    missing(editor.name, editor.command)?.let { return CommandsHandled(state, Outcome.Silent, it) }
    val result = save(editor) as? SaveResult.Saved ?: return CommandsHandled(state, Outcome.Silent)
    // A new tile is the last tile of the list.
    val row = tiles.indexOfFirst { it.id == result.id }.takeIf { it >= 0 } ?: tiles.size
    return CommandsHandled(CommandsState(state.focus.copy(inContent = true, row = row)), Outcome.Confirmed)
}

private fun handleList(action: Action, state: CommandsState, tiles: List<CommandTile>): CommandsHandled {
    val sections = Section.entries.size
    val rows = commandRows(tiles)
    val from = FocusMenu.clamp(state.focus, sections, rows)
    fun to(focus: MenuFocus, outcome: Outcome) = CommandsHandled(CommandsState(focus), outcome)

    return when (action) {
        Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight -> {
            val focus = FocusMenu.move(from, sections, rows, action).focus
            to(focus, if (focus != from) Outcome.Moved else Outcome.Silent)
        }
        Action.Confirm -> if (from.inContent) {
            CommandsHandled(CommandsState(from, tiles.getOrNull(from.row)?.let(::editorOf) ?: Editor()), Outcome.Confirmed)
        } else {
            to(from.copy(inContent = true), Outcome.Confirmed)
        }
        // In the menu, back keeps the default of the Hub: it closes the page.
        Action.Back -> if (from.inContent) to(from.copy(inContent = false), Outcome.Closed) else to(from, Outcome.NotHandled)
        else -> to(from, Outcome.NotHandled)
    }
}

enum class CommandLegend(val action: Action, val text: Int) {
    Select(Action.Confirm, R.string.devicepage_legend_select),
    Edit(Action.Confirm, R.string.devicepage_legend_edit),
    Add(Action.Confirm, R.string.devicepage_legend_add),
    Done(Action.Back, R.string.devicepage_legend_done),
    Back(Action.Back, R.string.devicepage_legend_back),
}

/** The actions that work in [state]. */
fun commandLegend(state: CommandsState, tiles: List<CommandTile>): List<CommandLegend> {
    val editor = state.editor
    val focus = FocusMenu.clamp(state.focus, Section.entries.size, commandRows(tiles))
    val first = when {
        editor == null -> when {
            !focus.inContent -> CommandLegend.Select
            focus.row < tiles.size -> CommandLegend.Edit
            else -> CommandLegend.Add
        }
        editor.typing -> return listOf(CommandLegend.Done)
        editor.question != null -> CommandLegend.Select
        else -> when (editor.row) {
            EditorRow.Name, EditorRow.Command -> CommandLegend.Edit
            EditorRow.Glyph -> null
            EditorRow.Save, EditorRow.Remove -> CommandLegend.Select
        }
    }
    return listOfNotNull(first, CommandLegend.Back)
}
