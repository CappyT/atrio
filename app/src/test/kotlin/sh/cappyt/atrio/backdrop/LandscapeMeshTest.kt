package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LandscapeMeshTest {
    private val mesh = landscapeMesh()

    private val groupNames = mapOf(MeshGroup.Static to "static", MeshGroup.Cloud1 to "cloud1", MeshGroup.Cloud2 to "cloud2")

    private fun ys(polygon: MeshPolygon) = polygon.points.filterIndexed { index, _ -> index % 2 == 1 }

    @Test
    fun meshWithTheDuskPaletteIsTheMeshOfTheMock() {
        val lines = javaClass.getResourceAsStream("/backdrop/mesh-seed21.txt")!!.bufferedReader().readLines().filter { it.isNotBlank() }
        assertEquals(lines.size, mesh.size)
        lines.zip(mesh).forEachIndexed { index, (line, polygon) ->
            val fields = line.split(" ")
            assertEquals(fields[0], groupNames[polygon.group], "group of polygon $index")
            assertEquals(fields[1], "#%06x".format(Dusk.fill(polygon.tint).toArgb() and 0xFFFFFF), "fill of polygon $index")
            assertEquals(fields[2].toDouble(), polygon.opacity, "opacity of polygon $index")
            val coordinates = fields.drop(3).map { it.toDouble() }
            assertEquals(coordinates.size, polygon.points.size, "points of polygon $index")
            coordinates.forEachIndexed { at, expected ->
                assertTrue(abs(expected - polygon.points[at]) <= 0.001, "coordinate $at of polygon $index: $expected, ${polygon.points[at]}")
            }
        }
    }

    @Test
    fun staticLayersAreTheSkyThenTheSunThenTheRidges() {
        val tints = mesh.filter { it.group == MeshGroup.Static }.map { it.tint }
        val firstRidge = tints.indexOfFirst { it is Tint.Ridge }
        assertTrue(tints.take(firstRidge).all { it is Tint.Sky || it == Tint.Sun })
        assertTrue(tints.drop(firstRidge).all { it is Tint.Ridge || it == Tint.Pine })
    }

    // Landscape draws the clouds over one bitmap of the static layers. That equals the order of the mock only
    // while no cloud reaches a ridge or a pine.
    @Test
    fun cloudsStayAboveTheRidges() {
        val cloudBottom = mesh.filter { it.group != MeshGroup.Static }.maxOf { ys(it).max() }
        val ridgeTop = mesh.filter { it.tint is Tint.Ridge || it.tint == Tint.Pine }.minOf { ys(it).min() }
        assertTrue(cloudBottom + MESH_STROKE < ridgeTop, "$cloudBottom $ridgeTop")
    }

    @Test
    fun cloudGroupsStartAndLoopAsInTheMock() {
        assertEquals(-520.0, cloudOffset(MeshGroup.Cloud1, 0.0), 1e-9)
        assertEquals(890.0, cloudOffset(MeshGroup.Cloud1, 75.0), 1e-9)
        assertEquals(-520.0, cloudOffset(MeshGroup.Cloud1, 150.0), 1e-9)
        assertEquals(-520.0 + 2820.0 * 90 / 220, cloudOffset(MeshGroup.Cloud2, 0.0), 1e-9)
        assertEquals(-520.0, cloudOffset(MeshGroup.Cloud2, 130.0), 1e-9)
    }
}
