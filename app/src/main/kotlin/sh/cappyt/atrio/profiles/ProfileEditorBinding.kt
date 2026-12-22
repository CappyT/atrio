package sh.cappyt.atrio.profiles

import sh.cappyt.atrio.input.Action

/** The texts of the editor. The host gives them: this package holds no string resource. */
class ProfileEditorTexts(
    val appLabel: String,
    val tag: String,
    val serviceNotice: String,
    val keep: String,
    val save: String,
    val remove: String,
    val confirm: String,
    val back: String,
    val rowLabel: (EditorRowId) -> String,
    val valueText: (ProfileValue, Int) -> String,
)

/** The view of the rows that show, in order. */
fun ProfileEditorState.view(texts: ProfileEditorTexts, serviceOn: Boolean): ProfileEditorView {
    val rows = visible.map { row ->
        val kind = when (val body = row.body) {
            is EditorBody.Segment -> EditorRowKind.Segment(
                body.choices.map { texts.valueText(body.value, it) } + texts.keep,
                body.index,
                muted = body.index == body.choices.size,
            )
            is EditorBody.Slider -> EditorRowKind.Slider(
                body.value / ProfileEditorModel.SpeedStep,
                MaxSpeed / ProfileEditorModel.SpeedStep,
                texts.valueText(ProfileValue.FanSpeed, body.value),
            )
            EditorBody.Button -> EditorRowKind.Button(row.enabled)
        }
        val label = when (row.id) {
            EditorRowId.Save -> texts.save
            EditorRowId.Remove -> texts.remove
            else -> texts.rowLabel(row.id)
        }
        EditorRowView(label, kind)
    }
    return ProfileEditorView(
        appLabel = texts.appLabel,
        tag = texts.tag,
        serviceOn = serviceOn,
        serviceNotice = texts.serviceNotice,
        rows = rows,
        focused = visible.indexOfFirst { it.id == focus },
        confirmText = texts.confirm,
        backText = texts.back,
    )
}

/**
 * The model step for a tap: [index] is a row of the view. A change moves the focus to that row, then steps it
 * [step] times left or right. A confirm moves the focus to that row, then confirms.
 */
fun ProfileEditorState.tapChange(index: Int, step: Int): List<EditorHandled> {
    val id = visible.getOrNull(index)?.id ?: return emptyList()
    val action = if (step > 0) Action.MoveRight else Action.MoveLeft
    val results = mutableListOf<EditorHandled>()
    var state = copy(focus = id)
    repeat(kotlin.math.abs(step)) {
        val handled = ProfileEditorModel.handle(state, action)
        results += handled
        state = handled.state
    }
    return results
}

fun ProfileEditorState.tapConfirm(index: Int): EditorHandled? {
    val id = visible.getOrNull(index)?.id ?: return null
    return ProfileEditorModel.handle(copy(focus = id), Action.Confirm)
}

private const val MaxSpeed = 100
