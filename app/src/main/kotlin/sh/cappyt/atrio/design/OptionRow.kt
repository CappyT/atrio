package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter

/**
 * A row of a settings section: an [icon] for a row that names an app, a label, then a [value] text, a [trailing] control such as a [Switch], or both.
 * In focus the row gets the ring and its value turns to a Paper pill.
 */
@Composable
fun OptionRow(
    label: String,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    icon: Painter? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val focus = progress(focused)
    Row(
        modifier
            .height(Sizes.OptionRowHeight)
            .focusRing(LocalComponentColors.current.accent, Sizes.OptionRowRadius, progress = focus)
            .background(Palette.Ink.copy(alpha = Sizes.OptionRowAlpha), RoundedCornerShape(Sizes.OptionRowRadius))
            .taps(onClick)
            .padding(start = Sizes.OptionRowPaddingStart, end = Sizes.OptionRowPaddingEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Glyph(icon, Palette.Paper, Sizes.OptionRowIcon)
            Spacer(Modifier.width(Sizes.OptionRowIconGap))
        }
        Label(label, Type.Label, Modifier.weight(1f))
        if (value != null) {
            Box(
                Modifier
                    .height(Sizes.ValueHeight)
                    .background(Palette.Paper.copy(alpha = focus), RoundedCornerShape(Sizes.ValueRadius))
                    .padding(horizontal = Sizes.ValuePadding),
                contentAlignment = Alignment.Center,
            ) {
                Label(value, Type.Value, color = blend(Palette.Paper, Palette.Ink, focus))
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun Switch(on: Boolean, modifier: Modifier = Modifier) {
    val place = progress(on)
    Box(
        modifier
            .size(Sizes.SwitchWidth, Sizes.SwitchHeight)
            .background(blend(Palette.InkRaised, LocalComponentColors.current.accent, place), CircleShape)
            .padding(Sizes.SwitchInset),
        contentAlignment = BiasAlignment(2 * place - 1, 0f),
    ) {
        Box(Modifier.size(Sizes.SwitchKnob).background(blend(Palette.Paper, Palette.Ink, place), CircleShape))
    }
}
