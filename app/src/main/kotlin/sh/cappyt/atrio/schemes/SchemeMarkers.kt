package sh.cappyt.atrio.schemes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.LocalComponentColors
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Type

private val MarkerSize = 36.dp
private val MarkerPadding = 10.dp
private val MarkerLine = 2.dp
private val ArrowLength = 40.dp
private val ArrowHead = 9.dp
private const val MARKER_ALPHA = 0.8f
private const val SHARES = SchemeElement.Max + 1f

/** The elements at their places on the whole screen. The one at [current] has the accent colour. */
@Composable
fun SchemeMarkers(elements: List<SchemeElement>, current: Int?, inputText: (String) -> String, modifier: Modifier = Modifier) {
    val accent = LocalComponentColors.current.accent
    fun colour(index: Int) = if (index == current) accent else Palette.Paper
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            elements.forEachIndexed { index, element ->
                if (element.kind != ElementKind.Stick) return@forEachIndexed
                drawCircle(
                    color = colour(index),
                    radius = element.radius * size.height / SHARES,
                    center = Offset(element.x * size.width / SHARES, element.y * size.height / SHARES),
                    style = Stroke(MarkerLine.toPx()),
                )
            }
        }
        elements.forEachIndexed { index, element -> Marker(element, inputText(element.name), colour(index)) }
    }
}

@Composable
private fun Marker(element: SchemeElement, text: String, color: Color) {
    val shape = RoundedCornerShape(MarkerSize / 2)
    Box(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val x = element.x * constraints.maxWidth / SHARES - placeable.width / 2f
                    val y = element.y * constraints.maxHeight / SHARES - placeable.height / 2f
                    placeable.place(x.toInt(), y.toInt())
                }
            }
            .drawBehind { if (element.kind == ElementKind.Swipe) arrow(element.type, color) }
            .height(MarkerSize)
            .widthIn(min = MarkerSize)
            .background(Palette.Ink.copy(alpha = MARKER_ALPHA), shape)
            .border(MarkerLine, color, shape)
            .padding(horizontal = MarkerPadding),
        contentAlignment = Alignment.Center,
    ) {
        Label(text, Type.Small)
    }
}

/** An arrow from the edge of the marker in the direction of the swipe. It does not show the length of the swipe. */
private fun DrawScope.arrow(type: Int, color: Color) {
    val way = when (type) {
        SchemeTypes.SwipeUp -> Offset(0f, -1f)
        SchemeTypes.SwipeDown -> Offset(0f, 1f)
        SchemeTypes.SwipeLeft -> Offset(-1f, 0f)
        else -> Offset(1f, 0f)
    }
    val start = center + Offset(way.x * size.width / 2, way.y * size.height / 2)
    val end = start + way * ArrowLength.toPx()
    val head = ArrowHead.toPx()
    val side = Offset(way.y, way.x)
    val width = MarkerLine.toPx()
    drawLine(color, start, end, width, StrokeCap.Round)
    drawLine(color, end, end - way * head + side * head, width, StrokeCap.Round)
    drawLine(color, end, end - way * head - side * head, width, StrokeCap.Round)
}
