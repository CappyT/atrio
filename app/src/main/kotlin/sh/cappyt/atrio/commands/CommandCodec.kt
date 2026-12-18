package sh.cappyt.atrio.commands

/** Turns the stored map of the file `commands` into tiles and back. */
internal object CommandCodec {
    private const val IDS = "ids"
    private const val NEXT = "next"
    private const val NAME = "name."
    private const val GLYPH = "glyph."
    private const val COMMAND = "command."
    private const val RESULT = "result."
    private const val OUTPUT = "output."
    private const val FAILED = "failed:"

    // A key of another type than its own, a missing name or a missing command makes the tile absent:
    // a broken file must not stop the Hub.
    fun decode(stored: Map<String, *>): List<CommandTile> {
        fun text(key: String) = stored[key] as? String
        val ids = text(IDS).orEmpty().split(',').mapNotNull { it.toIntOrNull()?.takeIf { id -> id > 0 } }.distinct()
        return ids.mapNotNull { id ->
            val name = text("$NAME$id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val command = text("$COMMAND$id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            CommandTile(
                id = id,
                name = name,
                glyph = text("$GLYPH$id") ?: CommandGlyphs.first(),
                command = command,
                result = text("$RESULT$id")?.let(::decodeResult),
                output = text("$OUTPUT$id").orEmpty(),
            )
        }
    }

    /**
     * The id of the next new tile. The key `next` only grows, so the store never gives an id again. A file with no
     * key `next` (written before the key existed) starts at the highest id plus 1.
     */
    fun decodeNext(stored: Map<String, *>, tiles: List<CommandTile>): Int =
        maxOf((stored[NEXT] as? Int) ?: 1, nextId(tiles))

    fun encode(tiles: List<CommandTile>, next: Int): Map<String, Any> = buildMap {
        put(IDS, tiles.joinToString(",") { it.id.toString() })
        put(NEXT, next)
        for (tile in tiles) {
            put("$NAME${tile.id}", tile.name)
            put("$GLYPH${tile.id}", tile.glyph)
            put("$COMMAND${tile.id}", tile.command)
            val result = tile.result ?: continue
            put("$RESULT${tile.id}", encodeResult(result))
            put("$OUTPUT${tile.id}", tile.output)
        }
    }

    /** The highest id plus 1. */
    fun nextId(tiles: List<CommandTile>): Int = (tiles.maxOfOrNull { it.id } ?: 0) + 1

    private fun encodeResult(result: RunResult): String = when (result) {
        RunResult.Done -> "done"
        is RunResult.Failed -> "$FAILED${result.exitCode}"
        RunResult.Long -> "long"
        RunResult.Unstarted -> "unstarted"
    }

    private fun decodeResult(text: String): RunResult? = when {
        text == "done" -> RunResult.Done
        text == "long" -> RunResult.Long
        text == "unstarted" -> RunResult.Unstarted
        text.startsWith(FAILED) -> text.removePrefix(FAILED).toIntOrNull()?.let { RunResult.Failed(it) }
        else -> null
    }
}
