package sh.cappyt.atrio.design

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt

/**
 * A row with a label, the text of its value and a slider. The slider has the places 0 to [last], and [place] is the
 * place that it shows: null shows no thumb. A tap or a drag on the row calls [onPlace] with the place under the finger,
 * once for each new place. [track] is a list of colours: the track then shows them from its start to its end, with no fill.
 */
@Composable
fun SliderRow(
    label: String,
    value: String,
    place: Int?,
    last: Int,
    focused: Boolean,
    onPlace: (Int) -> Unit,
    modifier: Modifier = Modifier,
    track: List<Color>? = null,
) {
    val accent = LocalComponentColors.current.accent
    val shown by rememberUpdatedState(place)
    val move by rememberUpdatedState(onPlace)
    Column(
        modifier
            .height(Sizes.SliderRowHeight)
            .focusRing(accent, Sizes.PanelRowRadius, progress = progress(focused))
            .background(Palette.InkRaised, RoundedCornerShape(Sizes.PanelRowRadius))
            .pointerInput(last) {
                var sent = -1
                fun send(x: Float) {
                    val under = placeAt(x, last)
                    if (under != sent) {
                        sent = under
                        move(under)
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = { sent = shown ?: -1; send(it.x) },
                    onHorizontalDrag = { change, _ -> send(change.position.x) },
                )
            }
            .pointerInput(last) {
                detectTapGestures { tap -> placeAt(tap.x, last).let { if (it != shown) move(it) } }
            }
            .padding(start = Sizes.SliderRowPaddingSide, top = Sizes.SliderRowPaddingTop, end = Sizes.SliderRowPaddingSide),
    ) {
        Row {
            Label(label, Type.Label, Modifier.weight(1f))
            Label(value, Type.Label)
        }
        Spacer(Modifier.height(Sizes.SliderTrackTop))
        val fraction = place?.let { if (last > 0) it.coerceIn(0, last) / last.toFloat() else 0f }
        Box(
            Modifier.fillMaxWidth().height(Sizes.SliderTrack).drawBehind {
                val round = CornerRadius(size.height / 2)
                if (track != null) drawRoundRect(Brush.horizontalGradient(track), cornerRadius = round)
                else drawRoundRect(Palette.Ink, cornerRadius = round)
                if (fraction == null) return@drawBehind
                val centre = Offset(size.width * fraction, size.height / 2)
                val radius = Sizes.SliderThumb.toPx() / 2
                if (track == null) drawRoundRect(accent, size = Size(centre.x, size.height), cornerRadius = round)
                drawCircle(
                    Palette.Shadow.copy(alpha = Sizes.SliderThumbShadowAlpha),
                    radius,
                    centre + Offset(0f, Sizes.SliderThumbShadowDown.toPx()),
                )
                drawCircle(Palette.Paper, radius, centre)
            },
        )
    }
}

private fun PointerInputScope.placeAt(x: Float, last: Int): Int {
    val side = Sizes.SliderRowPaddingSide.toPx()
    return (((x - side) / (size.width - 2 * side)).coerceIn(0f, 1f) * last).roundToInt()
}
