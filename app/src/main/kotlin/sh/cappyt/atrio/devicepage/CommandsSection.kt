package sh.cappyt.atrio.devicepage

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import sh.cappyt.atrio.R
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.CommandTiles
import sh.cappyt.atrio.commands.RunResult
import sh.cappyt.atrio.commands.SaveResult
import sh.cappyt.atrio.design.Card
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.ListPanel
import sh.cappyt.atrio.design.ListPanelRow
import sh.cappyt.atrio.design.LocalComponentColors
import sh.cappyt.atrio.design.OptionRow
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.ValueRow
import sh.cappyt.atrio.design.commandGlyph
import sh.cappyt.atrio.design.focusRing
import sh.cappyt.atrio.design.progress
import sh.cappyt.atrio.design.taps
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusMenu

private val OutputHeight = 120.dp
private const val CommandLines = 4

internal val EditorSaver = listSaver<Editor?, Any>(
    save = { editor ->
        editor?.run { listOf(id ?: 0, name, glyph, command, row.ordinal, typing, question?.ordinal ?: -1) } ?: emptyList()
    },
    restore = {
        if (it.isEmpty()) {
            null
        } else {
            Editor(
                id = (it[0] as Int).takeIf { id -> id > 0 },
                name = it[1] as String,
                glyph = it[2] as String,
                command = it[3] as String,
                row = EditorRow.entries[it[4] as Int],
                typing = it[5] as Boolean,
                question = RemoveAnswer.entries.getOrNull(it[6] as Int),
            )
        }
    },
)

internal fun CommandTiles.save(editor: Editor): SaveResult =
    if (editor.id == null) add(editor.name, editor.glyph, editor.command) else change(editor.id, editor.name, editor.glyph, editor.command)

@Composable
private fun resultText(result: RunResult): String = when (result) {
    RunResult.Done -> stringResource(R.string.devicepage_result_done)
    is RunResult.Failed -> stringResource(R.string.devicepage_result_failed, result.exitCode)
    RunResult.Long -> stringResource(R.string.devicepage_result_long)
    RunResult.Unstarted -> stringResource(R.string.devicepage_result_unstarted)
}

private fun glyphText(name: String): Int = when (name) {
    "shield" -> R.string.devicepage_glyph_shield
    "sync" -> R.string.devicepage_glyph_sync
    "power" -> R.string.devicepage_glyph_power
    "network" -> R.string.devicepage_glyph_network
    "speaker" -> R.string.devicepage_glyph_speaker
    "screen" -> R.string.devicepage_glyph_screen
    "rocket" -> R.string.devicepage_glyph_rocket
    else -> R.string.devicepage_glyph_terminal
}

/**
 * The list of the commands section. [touch] runs an action as a key press does, from the state that its first
 * argument gives.
 */
@Composable
internal fun ColumnScope.CommandList(
    state: CommandsState,
    tiles: List<CommandTile>,
    touch: ((CommandsState) -> CommandsState, Action) -> Unit,
) {
    val focus = FocusMenu.clamp(state.focus, Section.entries.size, commandRows(tiles))
    if (tiles.isEmpty()) {
        Label(stringResource(R.string.devicepage_commands_none), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
    }
    RowList(commandRows(tiles), focus.row.takeIf { focus.inContent }, key = { tiles.getOrNull(it)?.id ?: "add" }) { index, focused ->
        val tile = tiles.getOrNull(index)
        val onClick = { touch({ it.copy(focus = it.focus.copy(inContent = true, row = index)) }, Action.Confirm) }
        if (tile == null) {
            OptionRow(stringResource(R.string.devicepage_command_add), focused, onClick, Modifier.fillMaxWidth())
        } else {
            OptionRow(
                tile.name,
                focused,
                onClick,
                Modifier.fillMaxWidth(),
                value = tile.result?.let { resultText(it) },
                icon = rememberVectorPainter(commandGlyph(tile.glyph)),
            )
        }
    }
}

/**
 * The editor of one Command Tile. [output] is the output of the last run of the tile. [change] changes the editor
 * with no action, for a text and for the text focus. [touch] runs an action after a change of the editor.
 */
@Composable
internal fun ColumnScope.CommandEditor(
    editor: Editor,
    output: String,
    change: ((Editor) -> Editor) -> Unit,
    touch: ((Editor) -> Editor, Action) -> Unit,
) {
    // The output box is an item with no focus, under the command row.
    val items: List<EditorRow?> = editor.rows.flatMap { if (it == EditorRow.Command && output.isNotEmpty()) listOf(it, null) else listOf(it) }

    RowList(items.size, items.indexOf(editor.row), key = { items[it]?.name ?: "output" }) { index, focused ->
        val row = items[index]
        fun confirm() = touch({ if (row == null) it else it.touchRow(row) }, Action.Confirm)
        when (row) {
            EditorRow.Name -> TextRow(
                label = stringResource(R.string.devicepage_command_name),
                text = editor.name,
                focused = focused,
                typing = focused && editor.typing,
                lines = 1,
                onText = { text -> change { it.withName(text) } },
                onTyping = { on -> change { it.copy(typing = on) } },
                onClick = ::confirm,
            )
            EditorRow.Glyph -> ValueRow(
                label = stringResource(R.string.devicepage_command_glyph),
                value = stringResource(glyphText(editor.glyph)),
                focused = focused,
                onPrevious = { touch({ it.touchRow(EditorRow.Glyph) }, Action.MoveLeft) },
                onNext = { touch({ it.touchRow(EditorRow.Glyph) }, Action.MoveRight) },
                modifier = Modifier.fillMaxWidth(),
                icon = commandGlyph(editor.glyph),
            )
            EditorRow.Command -> TextRow(
                label = stringResource(R.string.devicepage_command_command),
                text = editor.command,
                focused = focused,
                typing = focused && editor.typing,
                lines = CommandLines,
                onText = { text -> change { it.copy(command = text) } },
                onTyping = { on -> change { it.copy(typing = on) } },
                onClick = ::confirm,
            )
            EditorRow.Save -> OptionRow(stringResource(R.string.devicepage_command_save), focused, ::confirm, Modifier.fillMaxWidth())
            EditorRow.Remove -> OptionRow(stringResource(R.string.devicepage_command_remove), focused, ::confirm, Modifier.fillMaxWidth())
            null -> Card(Modifier.fillMaxWidth(), stringResource(R.string.devicepage_command_output)) {
                Box(Modifier.heightIn(max = OutputHeight).verticalScroll(rememberScrollState())) {
                    BasicText(output, style = Type.Caption.copy(color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha)))
                }
            }
        }
    }
}

/**
 * A row with a text that the owner types. [typing] gives the field the text focus and shows the keyboard of the
 * system. [onTyping] reports the end of the text focus: the done key of the keyboard on a row of one line, or a
 * focus that left the field.
 */
@Composable
private fun TextRow(
    label: String,
    text: String,
    focused: Boolean,
    typing: Boolean,
    lines: Int,
    onText: (String) -> Unit,
    onTyping: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var hasFocus by remember { mutableStateOf(false) }
    val wanted by rememberUpdatedState(typing)

    LaunchedEffect(typing) {
        if (typing) {
            requester.requestFocus()
            keyboard?.show()
        } else if (hasFocus) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    Card(
        Modifier
            .fillMaxWidth()
            .focusRing(LocalComponentColors.current.accent, Sizes.CardRadius, progress = progress(focused))
            .taps(onClick),
        label,
    ) {
        Box {
            BasicTextField(
                value = text,
                onValueChange = onText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .focusRequester(requester)
                    // Compose gives the focus to the first field that can take it when another one loses it.
                    .focusProperties { canFocus = typing }
                    .onFocusChanged {
                        if (hasFocus && !it.isFocused && wanted) onTyping(false)
                        hasFocus = it.isFocused
                    },
                textStyle = Type.Label,
                singleLine = lines == 1,
                maxLines = lines,
                cursorBrush = SolidColor(Palette.Paper),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = if (lines == 1) ImeAction.Done else ImeAction.Default,
                ),
                keyboardActions = KeyboardActions(onDone = { onTyping(false) }),
            )
            if (!typing) Box(Modifier.matchParentSize().taps(onClick))
        }
    }
}

/** The remove question over the page. A touch outside the panel answers "Keep". */
@Composable
internal fun BoxScope.RemoveQuestion(name: String, focused: RemoveAnswer, onAnswer: (RemoveAnswer) -> Unit, onOutside: () -> Unit) {
    val outside by rememberUpdatedState(onOutside)
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { outside() } })
    ListPanel(
        rows = listOf(
            ListPanelRow(stringResource(R.string.devicepage_command_remove), rememberVectorPainter(Glyphs.Close)),
            ListPanelRow(stringResource(R.string.devicepage_command_keep), rememberVectorPainter(Glyphs.Left)),
        ),
        focused = focused.ordinal,
        onRowClick = { onAnswer(RemoveAnswer.entries[it]) },
        modifier = Modifier.align(Alignment.BottomStart).padding(start = Sizes.ListPanelEdge, bottom = Sizes.ListPanelEdge),
        title = name,
        subtitle = stringResource(R.string.devicepage_command_remove_question),
    )
}
