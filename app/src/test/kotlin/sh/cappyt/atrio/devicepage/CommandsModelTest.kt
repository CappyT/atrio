package sh.cappyt.atrio.devicepage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.R
import sh.cappyt.atrio.commands.CommandGlyphs
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.NAME_LIMIT
import sh.cappyt.atrio.commands.SaveResult
import sh.cappyt.atrio.commands.TileProblem
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome

class CommandsModelTest {
    private val commands = Section.Commands.ordinal
    private val first = CommandTile(1, "Sync", "sync", "sync")
    private val second = CommandTile(4, "Reboot", "power", "reboot")
    private val tiles = listOf(first, second)

    private val saves = mutableListOf<Editor>()
    private val removed = mutableListOf<Int>()

    private fun inList(row: Int) = MenuFocus(commands, true, row)

    private fun act(action: Action, state: CommandsState, tiles: List<CommandTile> = this.tiles): CommandsHandled =
        handleCommands(action, state, tiles, { saves += it; SaveResult.Saved(it.id ?: 5) }, { removed += it })

    private fun editing(editor: Editor, row: Int = 0) = CommandsState(inList(row), editor)

    @Test
    fun confirmInTheMenuEntersTheListAlsoWithNoTile() {
        val handled = act(Action.Confirm, CommandsState(MenuFocus(commands)), emptyList())
        assertEquals(CommandsState(inList(0)), handled.state)
        assertEquals(Outcome.Confirmed, handled.outcome)
    }

    @Test
    fun theListHasOneRowForEachTileAndTheAddRow() {
        assertEquals(inList(2), act(Action.MoveDown, CommandsState(inList(1))).state.focus)
        assertEquals(Outcome.Silent, act(Action.MoveDown, CommandsState(inList(2))).outcome)
        assertEquals(MenuFocus(commands, false, 1), act(Action.MoveLeft, CommandsState(inList(1))).state.focus)
        assertEquals(MenuFocus(commands, false, 1), act(Action.Back, CommandsState(inList(1))).state.focus)
        assertEquals(Outcome.NotHandled, act(Action.Back, CommandsState(MenuFocus(commands))).outcome)
    }

    @Test
    fun confirmOnATileOpensItsEditorAndOnTheAddRowAnEmptyOne() {
        assertEquals(Editor(4, "Reboot", "power", "reboot"), act(Action.Confirm, CommandsState(inList(1))).state.editor)
        assertEquals(Editor(), act(Action.Confirm, CommandsState(inList(2))).state.editor)
        assertEquals(listOf(EditorRow.Name, EditorRow.Glyph, EditorRow.Command, EditorRow.Save), Editor().rows)
        assertEquals(EditorRow.entries, editorOf(first).rows)
    }

    @Test
    fun aSaveWithAMissingPartKeepsTheEditorAndNamesThePart() {
        val cases = mapOf(
            Editor(name = " ", command = "") to Missing.Both,
            Editor(name = "", command = "ls") to Missing.Name,
            Editor(name = "List", command = " \n") to Missing.Command,
        )
        for ((editor, message) in cases) {
            val state = editing(editor.copy(row = EditorRow.Save), row = 2)
            val handled = act(Action.Confirm, state)
            assertEquals(message, handled.message)
            assertEquals(state, handled.state)
        }
        assertEquals(emptyList(), saves)
        assertEquals(R.string.devicepage_enter_name, Missing.Name.text)
        assertEquals(R.string.devicepage_enter_command, Missing.Command.text)
        assertEquals(R.string.devicepage_enter_both, Missing.Both.text)
    }

    @Test
    fun aRefusalOfTheStoreKeepsTheEditor() {
        val state = editing(Editor(9, "Gone", "sync", "ls", EditorRow.Save))
        val handled = handleCommands(Action.Confirm, state, tiles, { SaveResult.Refused(TileProblem.UnknownTile) }, {})
        assertEquals(state, handled.state)
        assertNull(handled.message)
    }

    @Test
    fun afterASaveTheListShowsWithTheSavedTileInFocus() {
        val new = Editor(name = "List", command = "ls", row = EditorRow.Save)
        val added = act(Action.Confirm, editing(new, row = 2))
        assertEquals(CommandsState(inList(2)), added.state)
        assertEquals(Outcome.Confirmed, added.outcome)
        assertNull(added.message)

        val changed = act(Action.Confirm, editing(editorOf(second).copy(name = "Restart", row = EditorRow.Save), row = 1))
        assertEquals(CommandsState(inList(1)), changed.state)
        assertEquals(listOf(new, editorOf(second).copy(name = "Restart", row = EditorRow.Save)), saves)
    }

    @Test
    fun backWithChangesReturnsToTheListAndSavesNothing() {
        val handled = act(Action.Back, editing(editorOf(first).copy(name = "Other", command = "id", row = EditorRow.Command)))
        assertEquals(CommandsState(inList(0)), handled.state)
        assertEquals(Outcome.Closed, handled.outcome)
        assertEquals(emptyList(), saves)
        assertEquals(emptyList(), removed)
    }

    @Test
    fun confirmOnATextRowGivesItTheTextFocusAndBackEndsIt() {
        for (row in listOf(EditorRow.Name, EditorRow.Command)) {
            val typing = act(Action.Confirm, editing(Editor(row = row))).state
            assertEquals(Editor(row = row, typing = true), typing.editor)
            assertEquals(Outcome.Silent, act(Action.MoveDown, typing).outcome)
            assertEquals(typing, act(Action.Confirm, typing).state)
            val ended = act(Action.Back, typing)
            assertEquals(Editor(row = row), ended.state.editor)
            assertEquals(Outcome.Closed, ended.outcome)
        }
    }

    @Test
    fun upAndDownMoveBetweenTheRowsOfTheEditor() {
        assertEquals(EditorRow.Glyph, act(Action.MoveDown, editing(Editor())).state.editor?.row)
        assertEquals(Outcome.Silent, act(Action.MoveUp, editing(Editor())).outcome)
        assertEquals(Outcome.Silent, act(Action.MoveDown, editing(Editor(row = EditorRow.Save))).outcome)
        assertEquals(EditorRow.Remove, act(Action.MoveDown, editing(editorOf(first).copy(row = EditorRow.Save))).state.editor?.row)
    }

    @Test
    fun leftAndRightSelectTheGlyphBeforeOrAfter() {
        val onGlyph = Editor(row = EditorRow.Glyph)
        assertEquals(Outcome.Silent, act(Action.MoveLeft, editing(onGlyph)).outcome)
        val next = act(Action.MoveRight, editing(onGlyph))
        assertEquals(CommandGlyphs[1], next.state.editor?.glyph)
        assertEquals(Outcome.Confirmed, next.outcome)
        assertEquals(CommandGlyphs[0], act(Action.MoveLeft, next.state).state.editor?.glyph)
        assertEquals(Outcome.Silent, act(Action.MoveRight, editing(onGlyph.copy(glyph = CommandGlyphs.last()))).outcome)
        val onName = editing(Editor())
        assertEquals(onName, act(Action.MoveLeft, onName).state)
        assertEquals(onName, act(Action.MoveRight, onName).state)
    }

    @Test
    fun removeOpensTheQuestionOnRemoveAndBackAnswersKeep() {
        val onRemove = editing(editorOf(second).copy(row = EditorRow.Remove), row = 1)
        val asked = act(Action.Confirm, onRemove)
        assertEquals(RemoveAnswer.Keep, asked.state.editor?.question)
        assertEquals(Outcome.Opened, asked.outcome)

        assertEquals(onRemove, act(Action.Back, asked.state).state)
        assertEquals(onRemove, act(Action.Confirm, asked.state).state)
        assertEquals(emptyList(), removed)
        val onRemoveAnswer = act(Action.MoveUp, asked.state)
        assertEquals(RemoveAnswer.Remove, onRemoveAnswer.state.editor?.question)
        assertEquals(Outcome.Moved, onRemoveAnswer.outcome)
        assertEquals(asked.state, act(Action.Secondary, asked.state).state)
        assertEquals(Outcome.Silent, act(Action.Secondary, asked.state).outcome)
        assertEquals(emptyList(), removed)
    }

    @Test
    fun removeThenRemoveRemovesTheTileAndShowsTheList() {
        val asked = act(Action.MoveUp, act(Action.Confirm, editing(editorOf(second).copy(row = EditorRow.Remove), row = 1)).state).state
        val handled = act(Action.Confirm, asked)
        assertEquals(listOf(4), removed)
        assertEquals(CommandsState(inList(1)), handled.state)

        val last = act(Action.Confirm, editing(editorOf(first).copy(question = RemoveAnswer.Remove), row = 0), listOf(first))
        assertEquals(CommandsState(inList(0)), last.state)
    }

    @Test
    fun aNameTakesNoNewLineAndAtMostTheLimit() {
        assertEquals("a".repeat(NAME_LIMIT), Editor().withName("a".repeat(NAME_LIMIT + 3)).name)
        assertEquals("ab", Editor().withName("a\nb").name)
    }

    @Test
    fun theLegendFollowsTheFocus() {
        fun legend(state: CommandsState) = commandLegend(state, tiles)
        assertEquals(listOf(CommandLegend.Select, CommandLegend.Back), legend(CommandsState(MenuFocus(commands))))
        assertEquals(listOf(CommandLegend.Edit, CommandLegend.Back), legend(CommandsState(inList(0))))
        assertEquals(listOf(CommandLegend.Add, CommandLegend.Back), legend(CommandsState(inList(2))))
        assertEquals(listOf(CommandLegend.Edit, CommandLegend.Back), legend(editing(Editor(row = EditorRow.Command))))
        assertEquals(listOf(CommandLegend.Done), legend(editing(Editor(typing = true))))
        assertEquals(listOf(CommandLegend.Back), legend(editing(Editor(row = EditorRow.Glyph))))
        assertEquals(listOf(CommandLegend.Select, CommandLegend.Back), legend(editing(Editor(row = EditorRow.Save))))
        assertEquals(listOf(CommandLegend.Select, CommandLegend.Back), legend(editing(editorOf(first).copy(row = EditorRow.Remove))))
        assertEquals(Action.Back, CommandLegend.Done.action)
    }
}
