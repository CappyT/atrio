package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

private val BarWidth = 28.dp
private val BarRadius = 8.dp
private val ColumnGap = 6.dp
private const val TRACK_ALPHA = 0.14f

/** One column of a curve. [share] is the height of its bar, and [zero] the height where the bar starts. */
class CurveColumn(val value: String, val label: String, val share: Float, val zero: Float = 0f)

/**
 * A curve as columns with a value over each one and a label under it. A touch or a drag gives [onTouch] the column, the
 * share of its height, and whether it is the first place of the gesture.
 */
@Composable
fun CurveEditor(columns: List<CurveColumn>, selected: Int, onTouch: (column: Int, share: Float, first: Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        columns.forEachIndexed { index, column -> Bar(column, index == selected, { share, first -> onTouch(index, share, first) }, Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun Bar(column: CurveColumn, focused: Boolean, onShare: (Float, Boolean) -> Unit, modifier: Modifier) {
    val accent = LocalComponentColors.current.accent
    val focus = progress(focused)
    val share by rememberUpdatedState(onShare)
    val shape = RoundedCornerShape(BarRadius)
    Column(modifier, Arrangement.spacedBy(ColumnGap), Alignment.CenterHorizontally) {
        Label(column.value, Type.Small, color = blend(Palette.Paper.copy(alpha = Sizes.SecondaryAlpha), Palette.Paper, focus))
        Box(
            Modifier.weight(1f).width(BarWidth)
                .focusRing(accent, BarRadius, progress = focus)
                .background(Palette.Paper.copy(alpha = TRACK_ALPHA), shape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        share(1f - awaitFirstDown().position.y / size.height, true)
                        do {
                            val change = awaitPointerEvent().changes.first()
                            if (change.pressed) share(1f - change.position.y / size.height, false)
                            change.consume()
                        } while (change.pressed)
                    }
                },
        ) {
            val from = minOf(column.share, column.zero)
            val to = maxOf(column.share, column.zero)
            // The empty parts over and under the bar take the rest of the height.
            Column(Modifier.fillMaxHeight().width(BarWidth)) {
                if (to < 1f) Box(Modifier.weight(1f - to))
                if (to > from) Box(Modifier.weight(to - from).width(BarWidth).background(accent, shape))
                if (from > 0f) Box(Modifier.weight(from))
            }
        }
        Label(column.label, Type.Caption, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
    }
}
