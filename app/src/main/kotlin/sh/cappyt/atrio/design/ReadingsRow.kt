package sh.cappyt.atrio.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter

class Reading(val icon: Painter, val text: String)

@Composable
fun ReadingsRow(readings: List<Reading>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Sizes.ReadingGap)) {
        for (reading in readings) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Sizes.ReadingGlyphGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(reading.icon, Palette.Paper, Sizes.ReadingGlyph)
                Label(reading.text, Type.Label)
            }
        }
    }
}
