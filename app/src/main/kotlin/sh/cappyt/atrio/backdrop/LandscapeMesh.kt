package sh.cappyt.atrio.backdrop

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** The mesh is in the units of the mock: a scene of [MESH_WIDTH] by [MESH_HEIGHT]. */
const val MESH_WIDTH = 1920.0
const val MESH_HEIGHT = 1080.0

/** Each polygon has a stroke of this width, in its own colour, with round joins. It closes the seams of the mesh. */
const val MESH_STROKE = 1.6

const val MESH_SEED = 21

/** The static layers do not move. Each cloud group moves on its own. */
enum class MeshGroup { Static, Cloud1, Cloud2 }

/** How a polygon takes its colour from a palette. */
sealed interface Tint {
    /** A place on the sky ramp. The ramp clamps [at] to the range from 0 to 1. */
    data class Sky(val at: Double) : Tint

    /** The ridge [ridge], counted from the far one, at [mix] between its light and its dark colour. */
    data class Ridge(val ridge: Int, val mix: Double) : Tint

    data object Sun : Tint
    data object Cloud : Tint
    data object Pine : Tint
}

/** One polygon of the mesh. [points] holds x and y of each point in turn. */
class MeshPolygon(val group: MeshGroup, val points: DoubleArray, val tint: Tint, val opacity: Double)

private class RidgeShape(
    val y: Double,
    val amp: Double,
    val step: Double,
    val waves: Double,
    val phase: Double,
    val pineHeight: Double? = null,
)

private val Ridges = listOf(
    RidgeShape(y = 700.0, amp = 170.0, step = 170.0, waves = 3.1, phase = 1.2),
    RidgeShape(y = 820.0, amp = 150.0, step = 150.0, waves = 4.3, phase = 4.0),
    RidgeShape(y = 960.0, amp = 110.0, step = 125.0, waves = 5.2, phase = 2.2, pineHeight = 74.0),
)

private const val SUN_X = 1390.0
private const val SUN_Y = 640.0
private const val SUN_RADIUS = 140.0
private const val CLOUD_Y = 330.0

private class Point(val x: Double, val y: Double)

/** The random function of the mock (mulberry32): values from 0 to 1, the same sequence for the same seed. */
private fun rng(seed: Int): () -> Double {
    var s = seed
    return {
        s += 0x6D2B79F5
        var t = (s xor (s ushr 15)) * (1 or s)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        (t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0
    }
}

private class MeshBuilder {
    val polygons = mutableListOf<MeshPolygon>()

    fun poly(group: MeshGroup, tint: Tint, opacity: Double, vararg points: Point) {
        polygons += MeshPolygon(group, DoubleArray(points.size * 2) { points[it / 2].run { if (it % 2 == 0) x else y } }, tint, opacity)
    }

    fun ngon(cx: Double, cy: Double, radius: Double, n: Int, opacity: Double, rotation: Double) {
        val points = Array(n) {
            val a = rotation + it.toDouble() / n * PI * 2
            Point(cx + cos(a) * radius, cy + sin(a) * radius)
        }
        poly(MeshGroup.Static, Tint.Sun, opacity, *points)
    }

    fun cloud(group: MeshGroup, x: Double, y: Double, s: Double) {
        fun at(dx: Int, dy: Int) = Point(x + dx * s, y + dy * s)
        poly(group, Tint.Cloud, 0.5, at(0, 44), at(70, 6), at(170, 18), at(250, -22), at(360, 16), at(450, 52), at(230, 70))
        poly(group, Tint.Cloud, 0.35, at(40, 50), at(230, 38), at(450, 52), at(230, 70))
    }

    fun pine(x: Double, y: Double, h: Double) {
        val w = h * .42
        for (k in 0 until 3) {
            val ty = y - h + k * h * .26
            val by = ty + h * .46
            val ww = w * (.55 + k * .25)
            poly(MeshGroup.Static, Tint.Pine, 1.0, Point(x, ty), Point(x + ww, by), Point(x - ww, by))
        }
    }

    // Every call of r() is in the place and in the order of the mock: one call more or less changes all that follows.
    fun ridge(r: () -> Double, index: Int, shape: RidgeShape) {
        val bottom = MESH_HEIGHT + 4
        val top = mutableListOf<Point>()
        var x = -shape.step
        while (x < MESH_WIDTH + shape.step * 2) {
            val big = sin(x / MESH_WIDTH * PI * shape.waves + shape.phase) * .5 + .5
            top += Point(x, shape.y - shape.amp * (.2 + .8 * r()) * (.45 + .55 * big))
            x += shape.step * (.65 + r() * .7)
        }
        fun face(mix: Double, a: Point, b: Point, c: Point) = poly(MeshGroup.Static, Tint.Ridge(index, mix), 1.0, a, b, c)
        for (i in 0 until top.size - 1) {
            val p = top[i]
            val q = top[i + 1]
            val bp = Point(p.x, bottom)
            val bq = Point(q.x, bottom)
            val hi = max(p.y, q.y)
            val mx = (p.x + q.x) / 2 + (r() - .5) * shape.step * .35
            val m = Point(mx, hi + (MESH_HEIGHT - hi) * (.22 + r() * .2))
            val rising = q.y < p.y
            val towardSun = if ((p.x + q.x) / 2 < SUN_X) !rising else rising
            face((if (towardSun) 0.0 else .62) + (r() - .5) * .25, p, q, m)
            face(.72 + (r() - .5) * .2, q, bq, m)
            face(.5 + (r() - .5) * .2, p, m, bp)
            face(.95, bp, m, bq)
            if (shape.pineHeight != null && r() < .55) {
                val px = p.x + (q.x - p.x) * r()
                pine(px, hi + 28, shape.pineHeight * (.7 + r() * .6))
            }
        }
    }

    fun lowpoly(seed: Int) {
        val r = rng(seed)
        val skyHeight = MESH_HEIGHT * 0.86
        val cols = 10
        val rows = 5
        val grid = List(rows + 1) { j ->
            List(cols + 1) { i ->
                val jx = if (i == 0 || i == cols) 0.0 else (r() - .5) * 130
                val jy = if (j == 0 || j == rows) 0.0 else (r() - .5) * 90
                Point(i * MESH_WIDTH / cols + jx, j * skyHeight / rows + jy)
            }
        }
        for (j in 0 until rows) for (i in 0 until cols) {
            val a = grid[j][i]
            val b = grid[j][i + 1]
            val c = grid[j + 1][i + 1]
            val d = grid[j + 1][i]
            val triangles = if (r() < .5) listOf(listOf(a, b, c), listOf(a, c, d)) else listOf(listOf(a, b, d), listOf(b, c, d))
            for (t in triangles) {
                val cy = (t[0].y + t[1].y + t[2].y) / 3 / skyHeight
                poly(MeshGroup.Static, Tint.Sky(cy + (r() - .5) * .07), 1.0, *t.toTypedArray())
            }
        }
        ngon(SUN_X, SUN_Y, SUN_RADIUS * 1.55, 12, .2, .2)
        ngon(SUN_X, SUN_Y, SUN_RADIUS, 12, 1.0, .2)
        cloud(MeshGroup.Cloud1, 0.0, CLOUD_Y, 1.0)
        cloud(MeshGroup.Cloud2, 0.0, CLOUD_Y + 150, .7)
        Ridges.forEachIndexed { index, shape -> ridge(r, index, shape) }
    }
}

/**
 * The landscape of the approved mock, in drawing order: sky, sun, the two cloud groups, then the ridges with their pines.
 * The shapes depend only on [seed]. A palette gives the colours.
 */
fun landscapeMesh(seed: Int = MESH_SEED): List<MeshPolygon> = MeshBuilder().apply { lowpoly(seed) }.polygons
