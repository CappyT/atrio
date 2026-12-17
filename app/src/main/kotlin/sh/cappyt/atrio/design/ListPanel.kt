package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.painter.Painter

class ListPanelRow(val label: String, val icon: Painter)

/** A panel with a list of actions, one of them in focus. */
@Composable
fun ListPanel(
    rows: List<ListPanelRow>,
    focused: Int,
    onRowClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
) {
    val shape = RoundedCornerShape(Sizes.ListPanelRadius)
    Column(
        modifier
            .width(Sizes.ListPanelWidth)
            .hardShadow(Sizes.ListPanelShadowDown, Sizes.ListPanelShadowAlpha, Sizes.ListPanelRadius, Sizes.ListPanelShadowRight)
            .background(Palette.Ink.copy(alpha = Sizes.ListPanelAlpha), shape)
            .padding(Sizes.ListPanelPadding),
    ) {
        if (title != null) {
            Label(title, Type.ListPanelTitle)
            if (subtitle != null) {
                Spacer(Modifier.height(Sizes.ListPanelSubtitleTop))
                Label(subtitle, Type.Caption, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
            }
            Spacer(Modifier.height(Sizes.ListPanelRowsTop))
        }
        rows.forEachIndexed { index, row ->
            val color = if (index == focused) Palette.Ink else Palette.Paper
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(Sizes.MenuItemHeight)
                    .then(
                        if (index == focused) {
                            Modifier.background(Palette.Paper, RoundedCornerShape(Sizes.MenuItemRadius))
                        } else {
                            Modifier
                        },
                    )
                    .taps(onClick = { onRowClick(index) })
                    .padding(horizontal = Sizes.MenuItemPadding),
                horizontalArrangement = Arrangement.spacedBy(Sizes.MenuItemGlyphGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(row.icon, color, Sizes.MenuItemGlyph)
                Label(row.label, Type.Label, color = color)
            }
        }
    }
}
