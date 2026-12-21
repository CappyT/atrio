package sh.cappyt.atrio.devicepage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Glyph
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.LocalComponentColors
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.focusRing
import sh.cappyt.atrio.design.progress
import sh.cappyt.atrio.design.taps

private val RowHeight = 64.dp

/** The list of the section "App profiles", or its empty text. [touch] is a tap on the row of an entry. */
@Composable
internal fun ColumnScope.ProfileList(hub: Hub, entries: List<ProfileEntry>, focused: Int?, touch: (Int) -> Unit) {
    if (entries.isEmpty()) {
        Label(stringResource(R.string.profiles_empty), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
        return
    }
    RowList(entries.size, focused, key = { entries[it].packageName }) { index, isFocused ->
        val entry = entries[index]
        val icon = entry.component?.let { hub.appIcon(it) } ?: rememberVectorPainter(Glyphs.Sliders)
        val focus = progress(isFocused)
        Row(
            Modifier
                .fillMaxWidth()
                .height(RowHeight)
                .focusRing(LocalComponentColors.current.accent, Sizes.OptionRowRadius, progress = focus)
                .background(Palette.Ink.copy(alpha = Sizes.OptionRowAlpha), RoundedCornerShape(Sizes.OptionRowRadius))
                .taps(onClick = { touch(index) })
                .padding(start = Sizes.OptionRowPaddingStart, end = Sizes.OptionRowPaddingEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(icon, Palette.Paper, Sizes.OptionRowIcon)
            Spacer(Modifier.width(Sizes.OptionRowIconGap))
            Column(Modifier.weight(1f)) {
                Label(entry.label, Type.Label)
                Label(hub.profileSummary(entry.profile), Type.Caption, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
            }
        }
    }
}

/**
 * Lets the editor draw over the heading row of the page, which is empty while the editor shows its own header:
 * the editor starts at the top of the content, as the heading does.
 */
internal fun Modifier.overHeading(): Modifier = layout { measurable, constraints ->
    val up = (Sizes.ContentHeadHeight + Sizes.ContentGap).roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minHeight = constraints.minHeight + up, maxHeight = constraints.maxHeight + up),
    )
    layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
}
