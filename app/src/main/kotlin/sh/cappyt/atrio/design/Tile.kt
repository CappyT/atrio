package sh.cappyt.atrio.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter

/**
 * A tile of the Device Panel: a glyph over a label. An [active] tile is Accent with Ink content.
 * A tile that is not [enabled] is dimmed.
 * A tile that is [running] shows a ring that turns in place of its glyph. In focus the tile gets the ring of a row.
 */
@Composable
fun Tile(
    label: String,
    icon: Painter,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    running: Boolean = false,
    enabled: Boolean = true,
) {
    val accent = LocalComponentColors.current.accent
    val on = progress(active)
    val color = blend(Palette.Paper, Palette.Ink, on).let { if (enabled) it else it.copy(alpha = Sizes.NoChangeAlpha) }
    Column(
        modifier
            .height(Sizes.TileHeight)
            .focusRing(accent, Sizes.TileRadius, progress = progress(focused))
            .background(blend(Palette.InkRaised, accent, on), RoundedCornerShape(Sizes.TileRadius))
            .taps(onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (running) RunningRing(color) else Glyph(icon, color, Sizes.TileGlyph)
        Spacer(Modifier.height(Sizes.TileGlyphGap))
        Label(label, Type.Tile, Modifier.padding(horizontal = Sizes.TileLabelSide), color)
    }
}

@Composable
private fun RunningRing(color: Color) {
    val turn by rememberInfiniteTransition(label = "tile").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(Motion.TileRingMillis, easing = LinearEasing)),
        label = "turn",
    )
    Canvas(Modifier.size(Sizes.TileRing)) {
        val stroke = Sizes.TileRingStroke.toPx()
        drawArc(
            color = color,
            startAngle = turn,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke),
        )
    }
}
