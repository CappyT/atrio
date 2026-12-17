package sh.cappyt.atrio.design

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.min

/** Fades from the content of one [key] to the content of the next. A page stack puts it around its pages. */
@Composable
fun <T> PageFade(key: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    Crossfade(key, modifier, tween(Motion.PageMillis, easing = LinearEasing), label = "page", content = content)
}

/** The space that a plate in focus takes around itself in the dock. It follows the size of the plate. */
@Composable
fun Modifier.dockFocusMargin(focused: Boolean): Modifier {
    val margin = Sizes.DockFocusMargin * progress(focused)
    return padding(start = margin, end = margin, bottom = margin)
}

/** Scrolls a lazy row or column with an animation until the item [index] is in view, inside the content padding. */
@Composable
fun KeepInView(state: LazyListState, index: Int) {
    LaunchedEffect(state, index) {
        state.keepInView({ state.layoutInfo.run { viewportEndOffset - afterContentPadding } }) { state.layoutInfo.extent(index) }
    }
}

/** Scrolls a lazy grid with an animation until the item [index] is in view, inside the content padding. */
@Composable
fun KeepInView(state: LazyGridState, index: Int) {
    LaunchedEffect(state, index) {
        state.keepInView({ state.layoutInfo.run { viewportEndOffset - afterContentPadding } }) { state.layoutInfo.extent(index) }
    }
}

/** 0 when [on] is false and 1 when it is true, animated as a focus change. */
@Composable
internal fun progress(on: Boolean): Float = animateFloatAsState(if (on) 1f else 0f, Motion.focus(), label = "progress").value

// The ends are exact: a conversion through the colour space of lerp can change a channel by one step.
internal fun blend(from: Color, to: Color, fraction: Float): Color = when (fraction) {
    0f -> from
    1f -> to
    else -> lerp(from, to, fraction)
}

// On the main axis, from the start of the content. An item that is not laid out has an estimate.
private class Extent(val start: Int, val end: Int, val exact: Boolean)

private suspend fun ScrollableState.keepInView(viewportEnd: () -> Int, extent: () -> Extent?) {
    // The second pass corrects an estimate.
    repeat(2) {
        val item = extent() ?: return
        val delta = when {
            item.start < 0 -> item.start
            item.end > viewportEnd() -> min(item.end - viewportEnd(), item.start)
            else -> return
        }
        animateScrollBy(delta.toFloat(), Motion.focus())
        if (item.exact) return
    }
}

private fun LazyListLayoutInfo.extent(index: Int): Extent? {
    val items = visibleItemsInfo
    items.firstOrNull { it.index == index }?.let { return Extent(it.offset, it.offset + it.size, true) }
    val first = items.firstOrNull() ?: return null
    val last = items.last()
    val pitch = (last.offset + last.size - first.offset + mainAxisItemSpacing) / items.size
    val from = if (index < first.index) first else last
    val start = from.offset + (index - from.index) * pitch
    return Extent(start, start + pitch - mainAxisItemSpacing, false)
}

private fun LazyGridLayoutInfo.extent(index: Int): Extent? {
    val vertical = orientation == Orientation.Vertical
    val items = visibleItemsInfo.map { item ->
        val start = if (vertical) item.offset.y else item.offset.x
        Triple(item.index, start, start + if (vertical) item.size.height else item.size.width)
    }
    items.firstOrNull { it.first == index }?.let { return Extent(it.second, it.third, true) }
    val first = items.firstOrNull() ?: return null
    val last = items.last()
    val perLine = items.count { it.second == first.second }
    val lines = (last.first - first.first) / perLine + 1
    val pitch = (last.third - first.second + mainAxisItemSpacing) / lines
    val from = if (index < first.first) first else last
    val start = from.second + (index / perLine - from.first / perLine) * pitch
    return Extent(start, start + pitch - mainAxisItemSpacing, false)
}
