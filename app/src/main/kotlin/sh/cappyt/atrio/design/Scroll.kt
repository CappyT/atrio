package sh.cappyt.atrio.design

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.max
import kotlin.math.min

/**
 * The scroll thumb of a vertical list that holds more than it shows. It draws right of the list, beside the rows
 * inside the content padding, and takes no space. Its length is the share of the content in view.
 * Put it before [listFade]: the fade clips to the bounds of the list.
 */
fun Modifier.scrollThumb(state: LazyListState): Modifier = scrollThumb { state.layoutInfo.scroll() }

/** The scroll thumb of a vertical grid. */
fun Modifier.scrollThumb(state: LazyGridState): Modifier = scrollThumb { state.layoutInfo.scroll() }

/**
 * Fades a vertical list to nothing at an edge where more rows exist, over [Sizes.ListFade]. The fade grows with
 * the first pixels of the scroll, so it does not jump in. `KeepInView` with [Sizes.ListFade] as its margin keeps
 * the row in focus out of the fade.
 */
fun Modifier.listFade(state: LazyListState): Modifier = listFade { state.layoutInfo.scroll() }

/** The fade of a vertical grid. */
fun Modifier.listFade(state: LazyGridState): Modifier = listFade { state.layoutInfo.scroll() }

// In pixels on the main axis: the content before the view, the view, the content after it, and the content padding.
private class Scroll(val before: Float, val view: Float, val after: Float, val padBefore: Int, val padAfter: Int)

private fun Modifier.scrollThumb(scroll: () -> Scroll?): Modifier = drawWithContent {
    drawContent()
    val at = scroll() ?: return@drawWithContent
    val hidden = at.before + at.after
    if (hidden < 0.5f) return@drawWithContent
    val track = size.height - at.padBefore - at.padAfter
    val length = track * at.view / (at.view + hidden)
    val width = Sizes.ScrollThumbWidth.toPx()
    drawRoundRect(
        color = Palette.Paper.copy(alpha = Sizes.ScrollThumbAlpha),
        topLeft = Offset(size.width + Sizes.ScrollThumbGap.toPx(), at.padBefore + (track - length) * at.before / hidden),
        size = Size(width, length),
        cornerRadius = CornerRadius(width / 2),
    )
}

// The layer is offscreen so that the gradient erases only the list, not what is behind it.
private fun Modifier.listFade(scroll: () -> Scroll?): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val at = scroll() ?: return@drawWithContent
        val top = min(Sizes.ListFade.toPx(), at.before)
        val bottom = min(Sizes.ListFade.toPx(), at.after)
        if (top >= 1f) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, top),
                size = Size(size.width, top),
                blendMode = BlendMode.DstIn,
            )
        }
        if (bottom >= 1f) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - bottom, size.height),
                topLeft = Offset(0f, size.height - bottom),
                size = Size(size.width, bottom),
                blendMode = BlendMode.DstIn,
            )
        }
    }

// Rows that are not laid out count with the mean pitch of the rows in view.
private fun LazyListLayoutInfo.scroll(): Scroll? {
    val first = visibleItemsInfo.firstOrNull() ?: return null
    val last = visibleItemsInfo.last()
    val end = last.offset + last.size
    val pitch = (end - first.offset + mainAxisItemSpacing).toFloat() / visibleItemsInfo.size
    return Scroll(
        before = max(first.index * pitch - first.offset, 0f),
        view = (viewportEndOffset - viewportStartOffset).toFloat(),
        after = max((totalItemsCount - 1 - last.index) * pitch + end + afterContentPadding - viewportEndOffset, 0f),
        padBefore = beforeContentPadding,
        padAfter = afterContentPadding,
    )
}

private fun LazyGridLayoutInfo.scroll(): Scroll? {
    val vertical = orientation == Orientation.Vertical
    val first = visibleItemsInfo.firstOrNull() ?: return null
    val last = visibleItemsInfo.last()
    val start = if (vertical) first.offset.y else first.offset.x
    val end = if (vertical) last.offset.y + last.size.height else last.offset.x + last.size.width
    val perLine = visibleItemsInfo.count { (if (vertical) it.offset.y else it.offset.x) == start }
    val firstLine = first.index / perLine
    val lastLine = last.index / perLine
    val pitch = (end - start + mainAxisItemSpacing).toFloat() / (lastLine - firstLine + 1)
    val lines = (totalItemsCount + perLine - 1) / perLine
    return Scroll(
        before = max(firstLine * pitch - start, 0f),
        view = (viewportEndOffset - viewportStartOffset).toFloat(),
        after = max((lines - 1 - lastLine) * pitch + end + afterContentPadding - viewportEndOffset, 0f),
        padBefore = beforeContentPadding,
        padAfter = afterContentPadding,
    )
}
