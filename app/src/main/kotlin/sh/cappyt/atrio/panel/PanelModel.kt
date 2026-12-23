package sh.cappyt.atrio.panel

import sh.cappyt.atrio.commands.RunRequest
import sh.cappyt.atrio.device.FunctionControl
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusGrid
import sh.cappyt.atrio.input.Outcome

/** The rows over the tiles, from the top. */
enum class PanelRow { Performance, Fan, Brightness, Volume }

/** The function tiles, in the order of the panel. The Command Tiles follow them. */
enum class FunctionTile { Leds, RefreshRate, ChargeLimit, PerformanceBar, Mouse }

sealed interface PanelFocus {
    data class OnRow(val row: PanelRow) : PanelFocus

    /** [index] counts the function tiles first, then the Command Tiles. */
    data class OnTile(val index: Int) : PanelFocus
}

/**
 * The place of a control among its values: [index] from 0 to [last]. [index] is null for a value that is not
 * one of the values of the control. [readable] is false when the Hub cannot read the value: a step then does nothing.
 */
data class Place(val index: Int?, val last: Int, val readable: Boolean = true)

/** What the panel knows when an action comes. [commands] holds the ids of the Command Tiles in their order. */
class PanelInput(
    val rows: Map<PanelRow, Place> = emptyMap(),
    val tiles: Map<FunctionTile, Place> = emptyMap(),
    val commands: List<Int> = emptyList(),
)

sealed interface PanelEffect {
    data class SetRow(val row: PanelRow, val place: Int) : PanelEffect
    data class SetTile(val tile: FunctionTile, val place: Int) : PanelEffect

    /** The outcome of a run comes from [runOutcome]. */
    data class Run(val id: Int) : PanelEffect
}

data class PanelHandled(val focus: PanelFocus, val outcome: Outcome, val effect: PanelEffect? = null)

val StartFocus: PanelFocus = PanelFocus.OnRow(PanelRow.Performance)

fun tileCount(commands: Int): Int = FunctionTile.entries.size + commands

/** The place of the tile of the performance bar: 1 while the bar is on. */
fun barPlace(on: Boolean): Place = Place(if (on) 1 else 0, 1)

/**
 * The place of the tile of the mouse mode. While the mode cannot work, the tile has only the place that turns it off: a
 * mode that is on must always have a way out.
 */
fun mousePlace(on: Boolean, usable: Boolean): Place = if (usable || on) Place(if (on) 1 else 0, 1) else Place(0, 0)

/** The tile indexes of each row of [columns] tiles. The last row holds the tiles that are left, and no empty row exists. */
fun tileRows(count: Int, columns: Int): List<IntRange> =
    (0 until count step columns).map { it until minOf(it + columns, count) }

/**
 * The place after one step in [direction], -1 or 1, or null when the step changes nothing. A control stops at
 * both ends. From a value that is not one of its values, a step selects the first value. A value that the Hub cannot read takes no step.
 */
fun stepTarget(place: Place, direction: Int): Int? {
    if (place.last < 0 || !place.readable) return null
    val index = place.index ?: return 0
    return (index + direction).coerceIn(0, place.last).takeIf { it != index }
}

/** The place after a confirm on a function tile: the first value when the tile shows its last value, else the last. */
fun toggleTarget(place: Place): Int? {
    if (place.last < 0) return null
    return (if (place.index == place.last) 0 else place.last).takeIf { it != place.index }
}

/** The outcome of a confirm on a Command Tile. Only a run that starts gives feedback. */
/** A new mode gives the confirm feedback. A slider place gives the move feedback, because a held direction repeats it. */
fun changeOutcome(row: PanelRow): Outcome = if (row.isSlider()) Outcome.Moved else Outcome.Confirmed

private fun PanelRow.isSlider() = this == PanelRow.Brightness || this == PanelRow.Volume

fun runOutcome(request: RunRequest): Outcome = if (request == RunRequest.Started) Outcome.Confirmed else Outcome.Silent

/** The item of the scroll list that holds [focus]: the rows first, then each row of tiles. */
fun listIndex(focus: PanelFocus, columns: Int): Int = when (focus) {
    is PanelFocus.OnRow -> focus.row.ordinal
    is PanelFocus.OnTile -> PanelRow.entries.size + focus.index / columns
}

/**
 * The answer of the panel to [action]. Back, the secondary action and the options action are not handled: the
 * host closes the panel or opens the Device Page. Each other action that the panel does not use is silent.
 */
fun handle(action: Action, focus: PanelFocus, input: PanelInput, columns: Int): PanelHandled {
    val count = tileCount(input.commands.size)
    val from = if (focus is PanelFocus.OnTile) PanelFocus.OnTile(FocusGrid.clamp(focus.index, count)) else focus
    fun moved(to: PanelFocus) = PanelHandled(to, Outcome.Moved)
    val refused = PanelHandled(from, Outcome.Silent)
    return when (action) {
        Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight -> when (from) {
            is PanelFocus.OnRow -> when (action) {
                Action.MoveUp -> PanelRow.entries.getOrNull(from.row.ordinal - 1)?.let { moved(PanelFocus.OnRow(it)) } ?: refused
                Action.MoveDown ->
                    moved(PanelRow.entries.getOrNull(from.row.ordinal + 1)?.let { PanelFocus.OnRow(it) } ?: PanelFocus.OnTile(0))
                else -> input.rows[from.row]?.takeUnless { it.index == null && from.row.isSlider() }
                    ?.let { stepTarget(it, if (action == Action.MoveLeft) -1 else 1) }
                    ?.let { PanelHandled(from, changeOutcome(from.row), PanelEffect.SetRow(from.row, it)) }
                    ?: refused
            }
            is PanelFocus.OnTile -> {
                val to = FocusGrid.move(from.index, columns, count, action).focus
                when {
                    to != from.index -> moved(PanelFocus.OnTile(to))
                    action == Action.MoveUp -> moved(PanelFocus.OnRow(PanelRow.entries.last()))
                    else -> refused
                }
            }
        }
        Action.Confirm -> when (from) {
            is PanelFocus.OnRow -> refused
            is PanelFocus.OnTile -> {
                val tile = FunctionTile.entries.getOrNull(from.index)
                if (tile == null) {
                    PanelHandled(from, Outcome.Silent, PanelEffect.Run(input.commands[from.index - FunctionTile.entries.size]))
                } else {
                    input.tiles[tile]?.let(::toggleTarget)
                        ?.let { PanelHandled(from, Outcome.Confirmed, PanelEffect.SetTile(tile, it)) }
                        ?: refused
                }
            }
        }
        Action.Back, Action.Secondary, Action.Options -> PanelHandled(from, Outcome.NotHandled)
        else -> refused
    }
}

/** The place of the value that waits in the function, when one waits, and of the value of the device when none waits. */
fun <T : Any> FunctionControl<T>.place(): Place =
    Place((pending ?: state.value)?.let(function::indexOf), function.values.lastIndex, (pending ?: state.value) != null)

fun <T : Any> FunctionControl<T>.setPlace(place: Int) = set(function.values[place])
