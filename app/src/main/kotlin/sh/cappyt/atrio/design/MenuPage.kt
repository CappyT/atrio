package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter

class MenuEntry(val label: String, val icon: Painter)

/**
 * A full-screen page with a side menu, the head of the selected section, its content and the legend.
 * The content gets the space between the head and the legend.
 */
@Composable
fun MenuPage(
    title: String,
    entries: List<MenuEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    heading: String,
    legend: List<LegendEntry>,
    modifier: Modifier = Modifier,
    info: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop, bottom = Sizes.ScreenBottom).width(Sizes.MenuWidth)) {
            Label(title, Type.SectionTitle)
            Spacer(Modifier.height(Sizes.MenuTitleGap))
            val list = rememberLazyListState()
            KeepInView(list, selected, Sizes.MenuItemHeight)
            LazyColumn(Modifier.weight(1f).listFade(list), state = list) {
                itemsIndexed(entries) { index, entry -> MenuItem(entry, index == selected, onClick = { onSelect(index) }) }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    start = Sizes.ContentLeft,
                    top = Sizes.ContentTop,
                    end = Sizes.ScreenSide,
                    bottom = Sizes.ScreenBottom + Sizes.LegendHeight + Sizes.ContentGap,
                ),
            verticalArrangement = Arrangement.spacedBy(Sizes.ContentGap),
        ) {
            Row(Modifier.fillMaxWidth().height(Sizes.ContentHeadHeight), horizontalArrangement = Arrangement.SpaceBetween) {
                Label(heading, Type.SectionTitle, Modifier.alignByBaseline().weight(1f, fill = false))
                if (info != null) {
                    Label(info, Type.Label, Modifier.alignByBaseline(), Palette.Paper.copy(alpha = Sizes.ContentInfoAlpha))
                }
            }
            content()
        }
        Legend(legend, Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom))
    }
}

@Composable
private fun MenuItem(entry: MenuEntry, selected: Boolean, onClick: () -> Unit) {
    val highlight = progress(selected)
    val color = blend(Palette.Paper.copy(alpha = Sizes.MenuItemAlpha), Palette.Ink, highlight)
    val shape = RoundedCornerShape(Sizes.MenuItemRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.MenuItemHeight)
            .background(Palette.Paper.copy(alpha = highlight), shape)
            .taps(onClick)
            .padding(horizontal = Sizes.MenuItemPadding),
        horizontalArrangement = Arrangement.spacedBy(Sizes.MenuItemGlyphGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(entry.icon, color, Sizes.MenuItemGlyph)
        Label(entry.label, Type.Label, color = color)
    }
}
