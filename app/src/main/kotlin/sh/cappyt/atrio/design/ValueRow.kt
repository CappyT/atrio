package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter

/**
 * A row with a label and one value of a list, between an arrow to the value before and an arrow to the value after.
 * In focus the row gets the ring and its value turns to a Paper pill. A tap on an arrow calls [onPrevious] or [onNext].
 * With an [icon], the value shows that glyph before its text.
 */
@Composable
fun ValueRow(
    label: String,
    value: String,
    focused: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    muted: Boolean = false,
) {
    val focus = progress(focused)
    val color = blend(Palette.Paper, Palette.Ink, focus).let { if (muted) it.copy(alpha = Sizes.MutedValueAlpha) else it }
    val arrow = color.copy(alpha = Sizes.ValueArrowAlpha)
    Row(
        modifier
            .height(Sizes.ValueRowHeight)
            .focusRing(LocalComponentColors.current.accent, Sizes.PanelRowRadius, progress = focus)
            .background(Palette.InkRaised, RoundedCornerShape(Sizes.PanelRowRadius))
            .padding(start = Sizes.ValueRowPaddingStart, end = Sizes.ValueRowPaddingEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(label, Type.Label, Modifier.weight(1f))
        // The pill is lower than the row, and each arrow takes a tap over the whole height of the row.
        Row(
            Modifier.fillMaxHeight().drawBehind {
                val height = Sizes.ValueHeight.toPx()
                drawRoundRect(
                    color = Palette.Paper.copy(alpha = focus),
                    topLeft = Offset(0f, (size.height - height) / 2),
                    size = Size(size.width, height),
                    cornerRadius = CornerRadius(Sizes.ValueRadius.toPx()),
                )
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.fillMaxHeight().taps(onPrevious).padding(start = Sizes.ValuePadding, end = Sizes.ValueArrowGap),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(rememberVectorPainter(Glyphs.Left), arrow, Sizes.ValueArrow)
            }
            if (icon != null) {
                Glyph(rememberVectorPainter(icon), color, Sizes.ValueGlyph)
                Spacer(Modifier.width(Sizes.ValueGlyphGap))
            }
            Label(value, Type.Value, color = color)
            Box(
                Modifier.fillMaxHeight().taps(onNext).padding(start = Sizes.ValueArrowGap, end = Sizes.ValuePadding),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(rememberVectorPainter(Glyphs.Right), arrow, Sizes.ValueArrow)
            }
        }
    }
}
