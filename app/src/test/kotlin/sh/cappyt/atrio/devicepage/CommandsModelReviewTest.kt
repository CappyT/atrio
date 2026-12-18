package sh.cappyt.atrio.devicepage

import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.SaveResult
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome

class CommandsModelReviewTest {
    private val commands = Section.Commands.ordinal
    private val tile = CommandTile(1, "Sync", "sync", "sync")
    private val tiles = listOf(tile)

    private val saves = mutableListOf<Editor>()
    private val removed = mutableListOf<Int>()

    private fun act(action: Action, state: CommandsState): CommandsHandled =
        handleCommands(action, state, tiles, { saves += it; SaveResult.Saved(it.id ?: 2) }, { removed += it })

    private fun editing(editor: Editor) = CommandsState(MenuFocus(commands, true, 0), editor)

    /** The touch path of `CommandEditor`: a tap on [row] sets the row of the editor, then runs [action]. */
    private fun tap(row: EditorRow, action: Action, state: CommandsState): CommandsHandled =
        act(action, state.copy(editor = state.editor?.copy(row = row)))

    @Ignore("review: B1")
    @Test
    fun aTapOnSaveWhileTheCommandRowHasTheTextFocusSavesTheTile() {
        val typing = editing(editorOf(tile).copy(command = "sync && echo ok", row = EditorRow.Command, typing = true))
        val handled = tap(EditorRow.Save, Action.Confirm, typing)
        assertEquals(listOf("sync && echo ok"), saves.map { it.command })
        assertEquals(null, handled.state.editor)
    }

    @Ignore("review: B1")
    @Test
    fun aTapOnAnotherRowNeverLeavesTheTextFocusOnARowThatHasNoField() {
        val typing = editing(Editor(name = "a", command = "b", row = EditorRow.Name, typing = true))
        for (row in listOf(EditorRow.Glyph, EditorRow.Save)) {
            val action = if (row == EditorRow.Glyph) Action.MoveRight else Action.Confirm
            val editor = tap(row, action, typing).state.editor ?: continue
            assertFalse(editor.typing && editor.row != EditorRow.Name && editor.row != EditorRow.Command, "$row: $editor")
        }
    }

    @Ignore("review: B4")
    @Test
    fun homeOnTheRemoveQuestionKeepsTheDefaultOfTheHub() {
        val asked = editing(editorOf(tile).copy(row = EditorRow.Remove, question = RemoveAnswer.Remove))
        assertEquals(Outcome.NotHandled, act(Action.Home, asked).outcome)
    }

    @Test
    fun aFirstConfirmOnRemoveNeverRemovesTheTile() {
        val onRemove = editing(editorOf(tile).copy(row = EditorRow.Remove))
        val asked = act(Action.Confirm, onRemove)
        assertEquals(RemoveAnswer.Remove, asked.state.editor?.question)
        assertEquals(emptyList(), removed)
        // The touch path of the first confirm opens the question too.
        assertEquals(RemoveAnswer.Remove, tap(EditorRow.Remove, Action.Confirm, editing(editorOf(tile))).state.editor?.question)
        assertEquals(emptyList(), removed)
    }

    @Test
    fun backWhileTypingKeepsTheTypedTextAndBackAgainDropsIt() {
        val typing = editing(editorOf(tile).copy(command = "changed", row = EditorRow.Command, typing = true))
        val ended = act(Action.Back, typing)
        assertEquals("changed", ended.state.editor?.command)
        val dropped = act(Action.Back, ended.state)
        assertEquals(null, dropped.state.editor)
        assertEquals(emptyList(), saves)
    }
}
