package sh.cappyt.atrio.design

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * The Accent ring of an element in focus. It draws outside the bounds and takes no space.
 * The defaults are the ring of a row; a plate uses [Sizes.PlateRingWidth] and [Sizes.PlateRingGap].
 * [progress] is the place of the ring between no ring at 0 and the whole ring at 1: it fades in as it leaves the edge.
 */
fun Modifier.focusRing(
    color: Color,
    radius: Dp,
    width: Dp = Sizes.RowRingWidth,
    gap: Dp = Sizes.RowRingGap,
    progress: Float = 1f,
): Modifier = drawBehind {
    if (progress <= 0f) return@drawBehind
    val stroke = width.toPx()
    val out = gap.toPx() * progress + stroke / 2
    drawRoundRect(
        color = color.copy(alpha = color.alpha * progress),
        topLeft = Offset(-out, -out),
        size = Size(size.width + 2 * out, size.height + 2 * out),
        cornerRadius = CornerRadius(radius.toPx() + out),
        style = Stroke(stroke),
    )
}

/** A painter for an alpha mask of 8-bit values, row by row. A component draws it in its own colour. */
fun alphaMaskPainter(alpha: ByteArray, width: Int, height: Int): Painter {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(alpha))
    return BitmapPainter(bitmap.asImageBitmap())
}

internal fun Modifier.hardShadow(down: Dp, alpha: Float, radius: Dp, right: Dp = 0.dp): Modifier = drawBehind {
    drawRoundRect(
        color = Palette.Shadow.copy(alpha = alpha),
        topLeft = Offset(right.toPx(), down.toPx()),
        size = size,
        cornerRadius = CornerRadius(radius.toPx()),
    )
}

// Not clickable(): that makes the node a focus target, and the pages own the focus.
@Composable
internal fun Modifier.taps(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongClick)
    return pointerInput(onLongClick != null) {
        detectTapGestures(
            onLongPress = if (onLongClick != null) ({ long?.invoke() }) else null,
            onTap = { click() },
        )
    }
}

@Composable
internal fun Glyph(painter: Painter, tint: Color, size: Dp) {
    Image(painter, contentDescription = null, modifier = Modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

/**
 * One line of text in a style of [Type]. Its height is the line height of the style, with the text centred in it.
 * A plain text node cannot do that: Android never makes a line lower than the font, so the line heights
 * of 0.86 and 1 of the clock and the titles would not apply.
 */
@Composable
fun Label(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = style.color) {
    val box = if (style.lineHeight.isUnspecified) {
        Modifier
    } else {
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0))
            val line = style.lineHeight
            val height = (if (line.isEm) style.fontSize.toPx() * line.value else line.toPx()).roundToInt()
            layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
        }
    }
    BasicText(text, modifier.then(box), style.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
