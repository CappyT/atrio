package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter

/** The readings of the bar, in the order that the bar shows them. */
enum class BarSlot { FrameRate, CpuLoad, MemoryUsed, Temperature, Power, Clock }

/** The text of each reading. A null text is a reading that cannot be read: the bar hides it. */
data class BarTexts(
    val frameRate: String? = null,
    val cpuLoad: String? = null,
    val memoryUsed: String? = null,
    val temperature: String? = null,
    val power: String? = null,
    val clock: String? = null,
)

data class BarReading(val slot: BarSlot, val text: String)

/** The readings that the bar shows, in order. A null text has no entry, so the other readings close the gap. */
fun shownReadings(texts: BarTexts): List<BarReading> = listOfNotNull(
    texts.frameRate?.let { BarReading(BarSlot.FrameRate, it) },
    texts.cpuLoad?.let { BarReading(BarSlot.CpuLoad, it) },
    texts.memoryUsed?.let { BarReading(BarSlot.MemoryUsed, it) },
    texts.temperature?.let { BarReading(BarSlot.Temperature, it) },
    texts.power?.let { BarReading(BarSlot.Power, it) },
    texts.clock?.let { BarReading(BarSlot.Clock, it) },
)

private fun BarSlot.glyph(): ImageVector? = when (this) {
    BarSlot.FrameRate, BarSlot.Clock -> null
    BarSlot.CpuLoad -> Glyphs.Chip
    BarSlot.MemoryUsed -> Glyphs.Memory
    BarSlot.Temperature -> Glyphs.Temp
    BarSlot.Power -> Glyphs.Bolt
}

/**
 * The compact readings bar. The caller places it, at [Sizes.BarEdge] from the left and the top. [recordTime] is the text
 * of the time of a recording: the bar then starts with the record mark and that text. A bar with nothing to show draws nothing.
 */
@Composable
fun ReadingsBar(texts: BarTexts, modifier: Modifier = Modifier, recordTime: String? = null) {
    val readings = remember(texts) { shownReadings(texts) }
    if (readings.isEmpty() && recordTime == null) return
    Row(
        modifier
            .height(Sizes.BarHeight)
            .background(Palette.Ink.copy(alpha = Sizes.BarAlpha), RoundedCornerShape(Sizes.BarRadius))
            .padding(horizontal = Sizes.BarPadding),
        horizontalArrangement = Arrangement.spacedBy(Sizes.BarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (recordTime != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Sizes.RecordMarkGap), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Sizes.RecordMark).background(Palette.Record, CircleShape))
                Label(recordTime, Type.Bar)
            }
        }
        for (reading in readings) {
            key(reading.slot) {
                Row(horizontalArrangement = Arrangement.spacedBy(Sizes.BarGlyphGap), verticalAlignment = Alignment.CenterVertically) {
                    reading.slot.glyph()?.let { Glyph(rememberVectorPainter(it), Palette.Paper, Sizes.BarGlyph) }
                    Label(reading.text, Type.Bar)
                }
            }
        }
    }
}
