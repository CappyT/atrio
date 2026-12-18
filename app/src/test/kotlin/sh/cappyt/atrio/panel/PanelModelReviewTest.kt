package sh.cappyt.atrio.panel

import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

/** Each direction on each tile, for 0 to 7 Command Tiles, against the table of the design. */
class PanelModelReviewTest {
    private val columns = 5

    private fun input(commands: Int) = PanelInput(commands = List(commands) { 10 + it })

    @Test
    fun eachTileMoveFollowsTheDesignForZeroToSevenCommandTiles() {
        for (commands in 0..7) {
            val count = tileCount(commands)
            val rows = tileRows(count, columns)
            assertEquals(count, rows.sumOf { it.count() }, "$commands tiles")
            for ((line, range) in rows.withIndex()) {
                for (index in range) {
                    val at = PanelFocus.OnTile(index)
                    fun go(action: Action) = handle(action, at, input(commands), columns)
                    val where = "$commands command tiles, tile $index"

                    val up = go(Action.MoveUp)
                    val upTo = if (line == 0) PanelFocus.OnRow(PanelRow.Volume) else PanelFocus.OnTile(index - columns)
                    assertEquals(upTo, up.focus, "up, $where")
                    assertEquals(Outcome.Moved, up.outcome, "up, $where")

                    val down = go(Action.MoveDown)
                    if (line == rows.lastIndex) {
                        assertEquals(at, down.focus, "down, $where")
                        assertEquals(Outcome.Silent, down.outcome, "down, $where")
                    } else {
                        assertEquals(PanelFocus.OnTile(minOf(index + columns, count - 1)), down.focus, "down, $where")
                    }

                    val left = go(Action.MoveLeft)
                    assertEquals(if (index == range.first) at else PanelFocus.OnTile(index - 1), left.focus, "left, $where")
                    val right = go(Action.MoveRight)
                    assertEquals(if (index == range.last) at else PanelFocus.OnTile(index + 1), right.focus, "right, $where")
                    for (end in listOf(left, right)) {
                        if (end.focus == at) assertEquals(Outcome.Silent, end.outcome, "end of the row, $where")
                    }
                    assertEquals(null, left.effect)
                    assertEquals(null, right.effect)
                }
            }
        }
    }

    @Test
    fun confirmOnEachCommandTileRunsThatTile() {
        for (commands in 1..7) {
            for (n in 0 until commands) {
                val handled = handle(Action.Confirm, PanelFocus.OnTile(FunctionTile.entries.size + n), input(commands), columns)
                assertEquals(PanelEffect.Run(10 + n), handled.effect, "$commands tiles, command $n")
            }
        }
    }

    @Test
    fun downFromTheVolumeRowAlwaysReachesTheFirstTile() {
        for (commands in 0..7) {
            assertEquals(PanelFocus.OnTile(0), handle(Action.MoveDown, PanelFocus.OnRow(PanelRow.Volume), input(commands), columns).focus)
        }
    }
}
