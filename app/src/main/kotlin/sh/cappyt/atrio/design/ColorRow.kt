package sh.cappyt.atrio.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * An option row with one dot for each of its [colors]. The dot [selected] has a Paper ring. No dot has the ring
 * when [selected] is not an index of the list. A tap on a dot calls [onSelect].
 */
@Composable
fun ColorRow(
    label: String,
    colors: List<Color>,
    selected: Int,
    focused: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    OptionRow(label, focused, onClick = {}, modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(Sizes.ColorDotGap)) {
            colors.forEachIndexed { index, color ->
                val ring = progress(index == selected)
                Box(Modifier.fillMaxHeight().taps(onClick = { onSelect(index) }), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(Sizes.ColorDot).drawBehind {
                            drawCircle(color)
                            val stroke = Sizes.ColorRingWidth.toPx()
                            drawCircle(
                                Palette.Paper.copy(alpha = ring),
                                radius = size.minDimension / 2 + Sizes.ColorRingGap.toPx() + stroke / 2,
                                style = Stroke(stroke),
                            )
                        },
                    )
                }
            }
        }
    }
}
