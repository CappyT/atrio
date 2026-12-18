package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * One choice from a short list of [options]. The option [selected] is Paper with Ink text. No option is selected
 * when [selected] is not an index of the list. A tap on an option calls [onSelect]. In focus the control gets the
 * ring of a row.
 * The large control shares its width between its options. The [small] control is as wide as its texts: it is the
 * control of an [OptionRow].
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    focused: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
) {
    val radius = if (small) Sizes.SmallSegmentRadius else Sizes.SegmentRadius
    val option = RoundedCornerShape(if (small) Sizes.SmallSegmentOptionRadius else Sizes.SegmentOptionRadius)
    Row(
        modifier
            .height(if (small) Sizes.SmallSegmentHeight else Sizes.SegmentHeight)
            .focusRing(LocalComponentColors.current.accent, radius, progress = progress(focused))
            .background(Palette.InkRaised, RoundedCornerShape(radius))
            .padding(if (small) Sizes.SmallSegmentPadding else Sizes.SegmentPadding),
        horizontalArrangement = if (small) Arrangement.Start else Arrangement.spacedBy(Sizes.SegmentGap),
    ) {
        options.forEachIndexed { index, text ->
            val highlight = progress(index == selected)
            Box(
                (if (small) Modifier else Modifier.weight(1f))
                    .fillMaxHeight()
                    .background(Palette.Paper.copy(alpha = highlight), option)
                    .taps(onClick = { onSelect(index) })
                    .padding(horizontal = if (small) Sizes.SmallSegmentOptionPadding else 0.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    text,
                    if (small) Type.SmallSegment else Type.Segment,
                    color = blend(Palette.Paper.copy(alpha = Sizes.SegmentAlpha), Palette.Ink, highlight),
                )
            }
        }
    }
}
