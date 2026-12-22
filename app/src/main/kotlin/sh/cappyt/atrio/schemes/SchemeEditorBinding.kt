package sh.cappyt.atrio.schemes

import kotlin.math.abs
import kotlin.math.roundToInt
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.profiles.EditorRowKind
import sh.cappyt.atrio.profiles.EditorRowView
import sh.cappyt.atrio.profiles.ProfileEditorView

/** The texts of the scheme editor. The host gives them: this package holds no string resource. */
class SchemeTexts(
    val appLabel: String,
    val tag: String,
    val notice: String,
    val confirm: String,
    val back: String,
    val on: String,
    val off: String,
    /** The names of [SchemeTypes.Swipes], in the same order. */
    val directions: List<String>,
    val input: (String) -> String,
    val element: (input: String, kind: ElementKind) -> String,
    val builtIn: (String) -> String,
    /** The label of a row that has a fixed one. */
    val row: (SchemeRow) -> String,
)

/** The view of the pages List and Element. [active] is false while Game Assistant owns the schemes: the notice shows. */
fun SchemeEditorState.view(texts: SchemeTexts, active: Boolean): ProfileEditorView = ProfileEditorView(
    appLabel = texts.appLabel,
    tag = texts.tag,
    serviceOn = active,
    serviceNotice = texts.notice,
    rows = rows.map { row -> EditorRowView(label(row, texts), kind(row, texts)) },
    focused = rows.indexOf(focus).coerceAtLeast(0),
    confirmText = texts.confirm,
    backText = texts.back,
)

private fun SchemeEditorState.label(row: SchemeRow, texts: SchemeTexts): String = when (row) {
    is SchemeRow.Item -> scheme.elements[row.index].let { texts.element(texts.input(it.name), it.kind) }
    is SchemeRow.BuiltIn -> texts.builtIn(builtIns[row.index].title)
    else -> texts.row(row)
}

private fun SchemeEditorState.kind(row: SchemeRow, texts: SchemeTexts): EditorRowKind {
    val index = current
    val element = index?.let(scheme.elements::get)
    return when {
        row == SchemeRow.Switch -> EditorRowKind.Segment(listOf(texts.on, texts.off), if (scheme.on) 0 else 1)
        element == null -> EditorRowKind.Button(enabled(row))
        row == SchemeRow.Input -> {
            val choices = SchemeEditorModel.inputs(this, index)
            EditorRowKind.Segment(choices.map(texts.input), choices.indexOf(element.name))
        }
        row == SchemeRow.Direction -> EditorRowKind.Segment(texts.directions, SchemeTypes.Swipes.indexOf(element.type))
        row == SchemeRow.Length ->
            slider(element.width, SchemeEditorModel.Lengths, SchemeEditorModel.LengthStep, element.width.toString())
        row == SchemeRow.Size -> slider(
            element.radius,
            SchemeEditorModel.StickRadii,
            SchemeEditorModel.StickRadiusStep,
            "${(element.radius / 100f).roundToInt()}%",
        )
        else -> EditorRowKind.Button(enabled(row))
    }
}

private fun slider(value: Int, range: IntRange, step: Int, text: String) = EditorRowKind.Slider(
    place = (value.coerceIn(range) - range.first) / step,
    last = (range.last - range.first) / step,
    text = text,
)

/**
 * The model steps for a tap on a value: the focus moves to the row [index], then the value steps [step] times. The slider
 * shows a value between two steps at the lower one, and the first step down only goes there: it does not count.
 */
fun SchemeEditorState.tapChange(index: Int, step: Int): List<SchemeHandled> {
    val row = rows.getOrNull(index) ?: return emptyList()
    val action = if (step > 0) Action.MoveRight else Action.MoveLeft
    return generateSequence(SchemeEditorModel.handle(copy(focus = row), action)) { SchemeEditorModel.handle(it.state, action) }
        .take(abs(step) + if (step < 0 && betweenSteps(row)) 1 else 0).toList()
}

private fun SchemeEditorState.betweenSteps(row: SchemeRow): Boolean {
    val element = current?.let(scheme.elements::get) ?: return false
    return when (row) {
        SchemeRow.Length -> element.width in SchemeEditorModel.Lengths && element.width % SchemeEditorModel.LengthStep != 0
        SchemeRow.Size -> element.radius in SchemeEditorModel.StickRadii && element.radius % SchemeEditorModel.StickRadiusStep != 0
        else -> false
    }
}

fun SchemeEditorState.tapConfirm(index: Int): SchemeHandled? =
    rows.getOrNull(index)?.let { SchemeEditorModel.handle(copy(focus = it), Action.Confirm) }
