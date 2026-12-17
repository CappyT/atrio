package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter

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
    val large = focused && grows
    val size = if (large) Sizes.PlateFocused else Sizes.Plate
    val radius = if (large) Sizes.PlateFocusedRadius else Sizes.PlateRadius
    val ring = if (focused) {
        Modifier.focusRing(colors.accent, radius, Sizes.PlateRingWidth, Sizes.PlateRingGap)
    } else {
        Modifier
    }
    Box(
        modifier
            .size(size)
            .hardShadow(Sizes.PlateShadowDown, Sizes.PlateShadowAlpha, radius)
            .then(ring)
            .background(if (focused) Palette.Paper else colors.plate, RoundedCornerShape(radius))
            .taps(onClick, onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, if (focused) Palette.Ink else Palette.Paper, if (large) Sizes.PlateFocusedGlyph else Sizes.PlateGlyph)
    }
}

/** A plate with its label under it: one cell of the Library grid. */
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
        Label(label, Type.CellLabel, color = Palette.Paper.copy(alpha = if (focused) 1f else Sizes.CellLabelAlpha))
    }
}
