package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** One entry of the legend: the letter printed on the button, the name of its action, and the action. */
class LegendEntry(val key: String, val label: String, val onClick: () -> Unit)

@Composable
fun Legend(entries: List<LegendEntry>, modifier: Modifier = Modifier) {
    Row(modifier.height(Sizes.LegendHeight), horizontalArrangement = Arrangement.spacedBy(Sizes.LegendGap)) {
        for (entry in entries) {
            Row(Modifier.taps(entry.onClick), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .height(Sizes.LegendHeight)
                        .widthIn(min = Sizes.LegendHeight)
                        .background(Palette.Paper, RoundedCornerShape(Sizes.LegendHeight / 2))
                        .padding(horizontal = Sizes.LegendKeyPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Label(entry.key, Type.LegendKey, color = Palette.Ink)
                }
                Spacer(Modifier.width(Sizes.LegendKeyGap))
                Label(entry.label, Type.Small)
            }
        }
    }
}
