package sh.cappyt.atrio.design

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The line glyphs of `docs/design/mock.html`, on a grid of 24 units. A component draws a glyph in its own colour.
 * [Speaker], [Hidden], [Info], [Move], [Cog], [Power], [Network], [Rocket], [Camera], [Bars] and [Sliders] are not in the mock: they follow its line style.
 */
object Glyphs {
    val Frontend by lazy { glyph(rect(7, 5, 10, 14, 2f), "M4 8v8M20 8v8") }
    val Stream by lazy { glyph(rect(3, 5, 18, 12, 2f), "M10 9v4l4-2zM8 21h8") }
    val Stick by lazy { glyph(circle(12f, 6f, 3f), "M12 9v7M5 20h14M7 20v-2a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v2") }
    val Disc by lazy { glyph(circle(12f, 12f, 9f), circle(12f, 12f, 2.5f), "M12 3a9 9 0 0 1 6 2.3") }
    val Handheld by lazy { glyph(rect(2, 7, 20, 10, 5f), "M7 10.5v3M5.5 12h3", circle(16.5f, 12f, 1.2f)) }
    val Grid by lazy { glyph(rect(3, 3, 7, 7, 2f), rect(14, 3, 7, 7, 2f), rect(3, 14, 7, 7, 2f), rect(14, 14, 7, 7, 2f)) }
    val Dual by lazy { glyph(rect(5, 3, 14, 8, 1.5f), rect(5, 13, 14, 8, 1.5f)) }
    val Fold by lazy { glyph(rect(4, 3, 16, 8, 1.5f), rect(7, 13, 10, 8, 1.5f)) }
    val Memory by lazy { glyph(rect(3, 6, 18, 10, 2f), "M7 10v2M12 10v2M17 10v2M7 16v3M12 16v3M17 16v3") }
    val Bars by lazy { glyph("M6 20V14M12 20V9M18 20V4") }
    val Camera by lazy { glyph(rect(3, 8, 18, 12, 2f), "M9 8V6.5A1.5 1.5 0 0 1 10.5 5h3A1.5 1.5 0 0 1 15 6.5V8", circle(12f, 14f, 3.2f)) }
    val Sliders by lazy {
        glyph(
            "M3 6h10.5M18.5 6H21M3 12h2.5M10.5 12H21M3 18h5.5M13.5 18H21",
            circle(16f, 6f, 2.5f),
            circle(8f, 12f, 2.5f),
            circle(11f, 18f, 2.5f),
        )
    }
    val Chip by lazy { glyph(rect(6, 6, 12, 12, 2f), "M9 3v3M15 3v3M9 18v3M15 18v3M3 9h3M3 15h3M18 9h3M18 15h3") }
    val Swirl by lazy { glyph("M12 12a3 3 0 1 1 3-3 6 6 0 1 1-6 6 9 9 0 1 1 9 3") }
    val Box by lazy { glyph("M12 3v10M8 9l4 4 4-4M4 15v4a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-4") }
    val Gear by lazy { glyph(circle(12f, 12f, 3f), "M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2") }
    val Folder by lazy { glyph("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
    val Shield by lazy { glyph("M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z") }
    val Image by lazy { glyph(rect(3, 4, 18, 16, 2f), "M3 16l5-5 4 4 3-3 6 6", circle(15.5f, 8.5f, 1.3f)) }
    val Sync by lazy { glyph("M20 12a8 8 0 0 1-14 5M4 12a8 8 0 0 1 14-5M18 3v4h-4M6 21v-4h4") }
    val Temp by lazy { glyph("M12 3v10.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7M12 9h3M12 6h3") }
    val Fan by lazy {
        glyph(
            circle(12f, 12f, 2f),
            "M12 10c0-4 1-6 4-6 1 3-1 5-4 6M14 12c4 0 6 1 6 4-3 1-5-1-6-4M12 14c0 4-1 6-4 6-1-3 1-5 4-6M10 12c-4 0-6-1-6-4 3-1 5 1 6 4",
        )
    }
    val Bolt by lazy { glyph("M13 3 5 14h6l-1 7 8-11h-6z") }
    val Battery by lazy { glyph(rect(3, 8, 16, 9, 2f), "M21.5 11v3M6 11v3M9 11v3M12 11v3") }
    val BatteryCharging by lazy { glyph(rect(3, 8, 16, 9, 2f), "M21.5 11v3M12.2 9.6 9.4 12.8h3.2l-2.8 3.2") }
    val Led by lazy { glyph(circle(12f, 12f, 4f), "M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7M17 17l1.4 1.4M18.4 5.6 17 7M7 17l-1.4 1.4") }
    val Hz by lazy { glyph(rect(3, 5, 18, 12, 2f), "M7 13l3-4 3 4 3-4M9 21h6") }
    val Terminal by lazy { glyph(rect(3, 4, 18, 16, 2f), "M7 9l3 3-3 3M12 15h5") }
    val Pad by lazy {
        glyph(
            "M7 8h10a5 5 0 0 1 5 5v1a3 3 0 0 1-5.4 1.8L15 14H9l-1.6 1.8A3 3 0 0 1 2 14v-1a5 5 0 0 1 5-5z",
            "M7 11v2M6 12h2",
            circle(16.5f, 12f, .9f),
        )
    }
    val Screen by lazy { glyph(rect(3, 5, 18, 12, 2f), "M9 21h6") }
    val Tv by lazy { glyph(rect(3, 7, 18, 12, 2f), "M8 3l4 4 4-4") }
    val Profile by lazy { glyph(rect(4, 4, 16, 16, 3f), "M8 9h8M8 13h8M8 17h4") }
    val Pointer by lazy { glyph("M6 3l12 9-5.2 1L16 19l-2.6 1.4L10.2 14 6 17.6z") }
    val Ring by lazy { glyph("M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16zM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z") }
    val Wave by lazy { glyph("M4 10v4M8 6v12M12 9v6M16 4v16M20 10v4") }
    val Play by lazy { glyph("M8 5v14l11-7z") }
    val Touch by lazy {
        glyph("M9 11V5a2 2 0 0 1 4 0v6l4 1a2 2 0 0 1 1.5 2.4L17.5 19a3 3 0 0 1-3 2H11a4 4 0 0 1-3.2-1.6L5 15.5a1.6 1.6 0 0 1 2.4-2z")
    }
    val Close by lazy { glyph("M6 6l12 12M18 6 6 18") }
    val Left by lazy { glyph("M15 5l-7 7 7 7") }
    val Right by lazy { glyph("M9 5l7 7-7 7") }
    val Speaker by lazy { glyph("M11 5 6 9H3v6h3l5 4z", "M15.5 8.5a5 5 0 0 1 0 7", "M18.5 5.5a9.2 9.2 0 0 1 0 13") }
    val Hidden by lazy { glyph("M2 12s3.6-6.5 10-6.5S22 12 22 12s-3.6 6.5-10 6.5S2 12 2 12z", circle(12f, 12f, 2.8f), "M4 4l16 16") }
    val Info by lazy { glyph(circle(12f, 12f, 9f), "M12 11v5.5M12 7.6v.1") }
    val Move by lazy { glyph("M8 3 4 7l4 4M4 7h16M16 13l4 4-4 4M20 17H4") }
    val Cog by lazy { glyph(cog(), circle(12f, 12f, 3f)) }
    val Power by lazy { glyph("M7.4 6.45a8 8 0 1 0 9.2 0", "M12 3v8") }
    val Network by lazy { glyph(circle(12f, 12f, 9f), "M3 12h18", "M12 3a4 9 0 0 0 0 18a4 9 0 0 0 0-18z") }
    val Rocket by lazy {
        glyph(
            "M7.5 11.5C9 6.5 15 3.5 21 3C20.5 9 17.5 15 12.5 16.5z",
            circle(15.2f, 8.8f, 1.8f),
            "M8.9 8.7 4.8 9.6 3 13.5 7.5 11.5",
            "M15.3 15.1 14.4 19.2 10.5 21 12.5 16.5",
        )
    }
}

/**
 * The record mark: a filled disc of [Sizes.RecordMark] in [Palette.Record], centred in its box. A line glyph takes
 * the tint of its row, and this painter ignores the tint, so the mark keeps its colour in a row in focus.
 */
object RecordMark : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawCircle(Palette.Record, radius = Sizes.RecordMark.toPx() / 2)
    }
}

/** The glyph of a Command Tile glyph name. A name that is not in the set gives the terminal glyph. */
fun commandGlyph(name: String): ImageVector = when (name) {
    "shield" -> Glyphs.Shield
    "sync" -> Glyphs.Sync
    "power" -> Glyphs.Power
    "network" -> Glyphs.Network
    "speaker" -> Glyphs.Speaker
    "screen" -> Glyphs.Screen
    "rocket" -> Glyphs.Rocket
    else -> Glyphs.Terminal
}

private fun glyph(vararg paths: String): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        for (path in paths) {
            addPath(
                addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private fun rect(x: Int, y: Int, w: Int, h: Int, r: Float) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 -$r ${r}h${2 * r - w}a$r $r 0 0 1 -$r -${r}v${2 * r - h}a$r $r 0 0 1 $r -${r}z"

// A gear outline: each tooth is a trapezoid between the root circle and the outer circle.
private fun cog(teeth: Int = 8, outer: Float = 9.6f, root: Float = 7.2f): String {
    val step = 2 * PI / teeth
    val points = (0 until teeth).flatMap { tooth ->
        val centre = tooth * step - PI / 2
        listOf(root to -0.27, outer to -0.15, outer to 0.15, root to 0.27).map { (radius, side) ->
            val angle = centre + side * step
            "${unit(12 + radius * cos(angle))} ${unit(12 + radius * sin(angle))}"
        }
    }
    return "M" + points.joinToString("L") + "z"
}

private fun unit(value: Double): Float = (value * 100).roundToInt() / 100f

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"
