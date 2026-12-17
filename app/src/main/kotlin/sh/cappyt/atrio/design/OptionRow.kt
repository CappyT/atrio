package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * A row of a settings section: a label, then a [value] text, a [trailing] control such as a [Switch], or both.
 * In focus the row gets the ring and its value turns to a Paper pill.
 */
@Composable
fun OptionRow(
    label: String,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val ring = if (focused) Modifier.focusRing(LocalComponentColors.current.accent, Sizes.OptionRowRadius) else Modifier
    Row(
        modifier
            .height(Sizes.OptionRowHeight)
            .then(ring)
            .background(Palette.Ink.copy(alpha = Sizes.OptionRowAlpha), RoundedCornerShape(Sizes.OptionRowRadius))
            .taps(onClick)
            .padding(start = Sizes.OptionRowPaddingStart, end = Sizes.OptionRowPaddingEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(label, Type.Label, Modifier.weight(1f))
        if (value != null) {
            Box(
                Modifier
                    .height(Sizes.ValueHeight)
                    .then(if (focused) Modifier.background(Palette.Paper, RoundedCornerShape(Sizes.ValueRadius)) else Modifier)
                    .padding(horizontal = Sizes.ValuePadding),
                contentAlignment = Alignment.Center,
            ) {
                Label(value, Type.Value, color = if (focused) Palette.Ink else Palette.Paper)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun Switch(on: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(Sizes.SwitchWidth, Sizes.SwitchHeight)
            .background(if (on) LocalComponentColors.current.accent else Palette.InkRaised, CircleShape)
            .padding(Sizes.SwitchInset),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(Sizes.SwitchKnob).background(if (on) Palette.Ink else Palette.Paper, CircleShape))
    }
}
