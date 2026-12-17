package sh.cappyt.atrio.backdrop

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.ceil
import kotlin.math.max
import kotlinx.coroutines.delay

private const val CLOUD_FRAME_MILLIS = 1000L / 12
private const val DRIFT_FROM = -520.0
private const val DRIFT_TO = 2300.0

/** The loop of a cloud group: its length in seconds, and how far into it the group starts. */
private fun loop(group: MeshGroup): Pair<Double, Double> = if (group == MeshGroup.Cloud2) 220.0 to 90.0 else 150.0 to 0.0

/** How far a cloud group is from its place in the mesh, in mesh units, after [seconds] of motion. */
fun cloudOffset(group: MeshGroup, seconds: Double): Double {
    val (length, start) = loop(group)
    return DRIFT_FROM + (DRIFT_TO - DRIFT_FROM) * ((seconds + start) / length % 1)
}

private fun Canvas.drawPolygon(polygon: MeshPolygon, palette: LandscapePalette, fill: Paint, stroke: Paint) {
    val points = polygon.points
    val path = Path().apply {
        moveTo(points[0].toFloat(), points[1].toFloat())
        for (i in 2 until points.size step 2) lineTo(points[i].toFloat(), points[i + 1].toFloat())
        close()
    }
    fill.color = palette.fill(polygon.tint)
    stroke.color = fill.color
    // The opacity is for the fill and the stroke as one shape: a layer keeps their overlap from counting twice.
    val layered = polygon.opacity < 1
    if (layered) saveLayer(path.getBounds().inflate(MESH_STROKE.toFloat()), Paint().apply { alpha = polygon.opacity.toFloat() })
    drawPath(path, fill)
    drawPath(path, stroke)
    if (layered) restore()
}

private class Layer(val image: ImageBitmap, val group: MeshGroup, val left: Float, val top: Float)

/** Draws [polygons] into a bitmap that covers [bounds], which is in mesh units. One mesh unit is [scale] pixels. */
private fun layer(group: MeshGroup, polygons: List<MeshPolygon>, palette: LandscapePalette, bounds: Rect, scale: Float): Layer {
    val image = ImageBitmap(ceil(bounds.width * scale).toInt().coerceAtLeast(1), ceil(bounds.height * scale).toInt().coerceAtLeast(1))
    val fill = Paint()
    val stroke = Paint().apply {
        style = PaintingStyle.Stroke
        strokeWidth = MESH_STROKE.toFloat()
        strokeJoin = StrokeJoin.Round
    }
    Canvas(image).apply {
        scale(scale, scale)
        translate(-bounds.left, -bounds.top)
        for (polygon in polygons) drawPolygon(polygon, palette, fill, stroke)
    }
    return Layer(image, group, bounds.left, bounds.top)
}

private fun bounds(polygons: List<MeshPolygon>): Rect {
    val xs = polygons.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 0 } }
    val ys = polygons.flatMap { it.points.filterIndexed { i, _ -> i % 2 == 1 } }
    return Rect(xs.min().toFloat(), ys.min().toFloat(), xs.max().toFloat(), ys.max().toFloat()).inflate(MESH_STROKE.toFloat())
}

/**
 * The built-in landscape in the colours of [palette]. It fills its area as the mock does: the scene keeps its
 * proportions, covers the area and stays centred. The clouds move only while the activity is resumed.
 */
@Composable
fun Landscape(palette: LandscapePalette, modifier: Modifier = Modifier) {
    val mesh = remember { landscapeMesh().groupBy { it.group } }
    val elapsedNanos = remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = System.nanoTime()
            while (true) {
                delay(CLOUD_FRAME_MILLIS)
                val now = System.nanoTime()
                elapsedNanos.longValue += now - last
                last = now
            }
        }
    }
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val scale = max(size.width / MESH_WIDTH.toFloat(), size.height / MESH_HEIGHT.toFloat())
            val origin = Offset((size.width - MESH_WIDTH.toFloat() * scale) / 2, (size.height - MESH_HEIGHT.toFloat() * scale) / 2)
            val visible = Rect(-origin.x / scale, -origin.y / scale, (size.width - origin.x) / scale, (size.height - origin.y) / scale)
            // The clouds are over the sky and never reach the ridges, so the static layers are one bitmap under them.
            val static = layer(MeshGroup.Static, mesh.getValue(MeshGroup.Static), palette, visible, scale)
            val clouds = listOf(MeshGroup.Cloud1, MeshGroup.Cloud2).map {
                val polygons = mesh.getValue(it)
                layer(it, polygons, palette, bounds(polygons), scale)
            }
            onDrawBehind {
                drawImage(static.image)
                // Only the draw phase reads the time: a cloud frame does not compose or measure again.
                val seconds = elapsedNanos.longValue / 1e9
                for (cloud in clouds) {
                    val x = cloud.left + cloudOffset(cloud.group, seconds).toFloat()
                    drawImage(cloud.image, Offset(origin.x + x * scale, origin.y + cloud.top * scale))
                }
            }
        },
    )
}
