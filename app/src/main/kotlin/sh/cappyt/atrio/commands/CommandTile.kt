package sh.cappyt.atrio.commands

/** The glyph names of a tile. The `design` package turns a name into a drawing. */
val CommandGlyphs: List<String> = listOf("terminal", "shield", "sync", "power", "network", "speaker", "screen", "rocket")

const val NAME_LIMIT = 24
const val OUTPUT_LIMIT = 4000

sealed interface RunResult {
    data object Done : RunResult
    data class Failed(val exitCode: Int) : RunResult
    data object Long : RunResult
    data object Unstarted : RunResult
}

data class CommandTile(
    val id: Int,
    val name: String,
    val glyph: String,
    val command: String,
    val result: RunResult? = null,
    val output: String = "",
)

enum class TileProblem { BlankName, NameTooLong, BlankCommand, UnknownGlyph, UnknownTile }

sealed interface SaveResult {
    data class Saved(val id: Int) : SaveResult
    data class Refused(val problem: TileProblem) : SaveResult
}

/** What a request to run a tile did. [OtherRuns] is the case that shows "Another command runs". */
enum class RunRequest { Started, Ignored, OtherRuns }

data class RunEvent(val name: String, val result: RunResult)

internal fun problemOf(name: String, glyph: String, command: String): TileProblem? = when {
    name.isBlank() -> TileProblem.BlankName
    name.trim().length > NAME_LIMIT -> TileProblem.NameTooLong
    command.isBlank() -> TileProblem.BlankCommand
    glyph !in CommandGlyphs -> TileProblem.UnknownGlyph
    else -> null
}
