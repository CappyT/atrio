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
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp

/** The cap behind the letter of a legend entry. A bumper has its outer top corner at the side of its button. */
enum class LegendCap { Round, BumperLeft, BumperRight }

/** One entry of the legend: the letter printed on the button, the name of its action, the cap, and the action. */
class LegendEntry(val key: String, val label: String, val cap: LegendCap = LegendCap.Round, val onClick: () -> Unit)

private fun bumper(left: Boolean): Shape {
    val outer = Sizes.LegendBumperOuterRadius
    val corner = Sizes.LegendBumperRadius
    return AbsoluteRoundedCornerShape(
        topLeft = if (left) outer else corner,
        topRight = if (left) corner else outer,
        bottomRight = corner,
        bottomLeft = corner,
    )
}

private val LegendCap.shape: Shape
    get() = when (this) {
        LegendCap.Round -> RoundedCornerShape(Sizes.LegendHeight / 2)
        LegendCap.BumperLeft -> bumper(left = true)
        LegendCap.BumperRight -> bumper(left = false)
    }

private val LegendCap.minWidth: Dp
    get() = if (this == LegendCap.Round) Sizes.LegendHeight else Sizes.LegendBumperWidth

@Composable
fun Legend(entries: List<LegendEntry>, modifier: Modifier = Modifier) {
    Row(modifier.height(Sizes.LegendHeight), horizontalArrangement = Arrangement.spacedBy(Sizes.LegendGap)) {
        for (entry in entries) {
            Row(Modifier.taps(entry.onClick), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .height(Sizes.LegendHeight)
                        .widthIn(min = entry.cap.minWidth)
                        .background(Palette.Paper, entry.cap.shape)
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
