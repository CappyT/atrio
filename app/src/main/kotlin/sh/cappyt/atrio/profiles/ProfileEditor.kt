package sh.cappyt.atrio.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.Legend
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.LocalComponentColors
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.SliderRow
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.ValueRow
import sh.cappyt.atrio.design.focusRing
import sh.cappyt.atrio.design.hardShadow
import sh.cappyt.atrio.design.listFade
import sh.cappyt.atrio.design.scrollThumb
import sh.cappyt.atrio.design.taps
import sh.cappyt.atrio.input.Action
import kotlin.math.roundToInt

/** What a row of the editor shows. The texts come from the host: this package holds no string resource. */
sealed interface EditorRowKind {
    /** A value that takes one of [choices], the one at [index] shown. [muted] is for a value that changes nothing. */
    class Segment(val choices: List<String>, val index: Int, val muted: Boolean = false) : EditorRowKind

    /** A slider with the places 0 to [last], at [place], and the text of its value. */
    class Slider(val place: Int, val last: Int, val text: String) : EditorRowKind

    /** The save row and the remove row. A row that is not [enabled] shows dimmed and takes no tap. */
    class Button(val enabled: Boolean) : EditorRowKind
}

class EditorRowView(val label: String, val kind: EditorRowKind)

/** The state of the editor. [focused] is an index of [rows]. [serviceNotice] shows above the rows while [serviceOn] is false. */
class ProfileEditorView(
    val appLabel: String,
    val tag: String,
    val serviceOn: Boolean,
    val serviceNotice: String,
    val rows: List<EditorRowView>,
    val focused: Int,
    val confirmText: String,
    val backText: String,
)

// The ring of a row draws outside the row: the list is larger than its place by this much, so it does not clip the ring.
private val RingBleed = Sizes.RowRingGap + Sizes.RowRingWidth

/**
 * The editor of the profile of one app: the label of the app, the rows and the legend, with no frame.
 * [onChange] moves the value of a row: by [step] choices of a segment, or by [step] places of a slider.
 * [onConfirm] is a tap on a button row. A key or a tap on the legend reaches the model through the host.
 */
@Composable
fun ProfileEditor(
    state: ProfileEditorView,
    legendEntry: @Composable (Action, String) -> LegendEntry,
    onChange: (row: Int, step: Int) -> Unit,
    onConfirm: (row: Int) -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = Type.ListPanelTitle,
    tagStyle: TextStyle = Type.Small,
) {
    val list = rememberLazyListState()
    val notice = if (state.serviceOn) 0 else 1
    KeepInView(list, notice + state.focused, Sizes.ListFade)

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(Sizes.PanelHeaderHeight)) {
            Label(state.appLabel, titleStyle, Modifier.weight(1f).alignByBaseline())
            Label(state.tag, tagStyle, Modifier.alignByBaseline(), Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().bleed(RingBleed).scrollThumb(list).listFade(list),
            state = list,
            contentPadding = PaddingValues(RingBleed),
        ) {
            if (!state.serviceOn) {
                item(key = "notice") {
                    Label(
                        state.serviceNotice,
                        Type.Caption,
                        Modifier.fillMaxWidth().padding(top = Sizes.PanelGap),
                        Palette.Paper.copy(alpha = Sizes.SecondaryAlpha),
                    )
                }
            }
            itemsIndexed(state.rows, key = { index, _ -> index }) { index, row ->
                val modifier = Modifier.fillMaxWidth().padding(top = Sizes.PanelGap)
                val focused = index == state.focused
                when (val kind = row.kind) {
                    is EditorRowKind.Segment -> ValueRow(
                        label = row.label,
                        value = kind.choices[kind.index],
                        focused = focused,
                        onPrevious = { onChange(index, -1) },
                        onNext = { onChange(index, 1) },
                        modifier = modifier,
                        muted = kind.muted,
                    )
                    is EditorRowKind.Slider -> SliderRow(
                        label = row.label,
                        value = kind.text,
                        place = kind.place,
                        last = kind.last,
                        focused = focused,
                        onPlace = { onChange(index, it - kind.place) },
                        modifier = modifier,
                    )
                    is EditorRowKind.Button -> ButtonRow(row.label, kind.enabled, focused, { onConfirm(index) }, modifier)
                }
            }
        }
        Spacer(Modifier.height(Sizes.PanelGap))
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = Sizes.PanelFooterAlpha },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Legend(listOf(legendEntry(Action.Confirm, state.confirmText)))
            Legend(listOf(legendEntry(Action.Back, state.backText)))
        }
    }
}

/** The editor in the frame of the Overlay: 348 dp wide, on the height that the caller gives. */
@Composable
fun ProfileEditorPanel(
    state: ProfileEditorView,
    legendEntry: @Composable (Action, String) -> LegendEntry,
    onChange: (row: Int, step: Int) -> Unit,
    onConfirm: (row: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .width(Sizes.PanelWidth)
            .hardShadow(Sizes.ListPanelShadowDown, Sizes.ListPanelShadowAlpha, Sizes.ListPanelRadius, Sizes.ListPanelShadowRight)
            .background(Palette.Ink.copy(alpha = Sizes.ListPanelAlpha), RoundedCornerShape(Sizes.ListPanelRadius))
            .padding(Sizes.ListPanelPadding),
    ) {
        ProfileEditor(state, legendEntry, onChange, onConfirm)
    }
}

@Composable
private fun ButtonRow(label: String, enabled: Boolean, focused: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val accent = LocalComponentColors.current.accent
    Box(
        modifier
            .height(Sizes.MenuItemHeight)
            .graphicsLayer { alpha = if (enabled) 1f else Sizes.NoChangeAlpha }
            .then(if (focused) Modifier.focusRing(accent, Sizes.PanelRowRadius) else Modifier)
            .background(Palette.InkRaised, RoundedCornerShape(Sizes.PanelRowRadius))
            .then(if (enabled) Modifier.taps(onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Label(label, Type.Segment)
    }
}

private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val edge = by.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + 2 * edge,
            maxWidth = constraints.maxWidth + 2 * edge,
            minHeight = constraints.minHeight + 2 * edge,
            maxHeight = constraints.maxHeight + 2 * edge,
        ),
    )
    layout(placeable.width - 2 * edge, placeable.height - 2 * edge) { placeable.place(-edge, -edge) }
}
