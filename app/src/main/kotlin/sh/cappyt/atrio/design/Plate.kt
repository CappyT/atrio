package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp

/**
 * An app plate. [icon] is one-colour: the plate draws it in its own colour.
 * With [grows], the plate in focus is the large plate of the dock; without, it keeps its size as in the grid.
 */
@Composable
fun Plate(
    icon: Painter,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    grows: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LocalComponentColors.current
    val focus = progress(focused)
    val grow = if (grows) focus else 0f
    val radius = lerp(Sizes.PlateRadius, Sizes.PlateFocusedRadius, grow)
    Box(
        modifier
            .size(lerp(Sizes.Plate, Sizes.PlateFocused, grow))
            .hardShadow(Sizes.PlateShadowDown, Sizes.PlateShadowAlpha, radius)
            .focusRing(colors.accent, radius, Sizes.PlateRingWidth, Sizes.PlateRingGap, focus)
            .background(blend(colors.plate, Palette.Paper, focus), RoundedCornerShape(radius))
            .taps(onClick, onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, blend(Palette.Paper, Palette.Ink, focus), lerp(Sizes.PlateGlyph, Sizes.PlateFocusedGlyph, grow))
    }
}

/**
 * A plate with its label under it: one cell of the Library grid. The label is narrower than the cell by
 * [Sizes.CellLabelSide] at each side and ends with an ellipsis, so two long labels in one row stay apart.
 */
@Composable
fun LabelledPlate(
    icon: Painter,
    label: String,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier.taps(onClick, onLongClick),
        verticalArrangement = Arrangement.spacedBy(Sizes.CellLabelGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Plate(icon, focused, onClick, onLongClick = onLongClick)
        Label(
            label,
            Type.CellLabel,
            Modifier.padding(horizontal = Sizes.CellLabelSide),
            Palette.Paper.copy(alpha = lerp(Sizes.CellLabelAlpha, 1f, progress(focused))),
        )
    }
}
