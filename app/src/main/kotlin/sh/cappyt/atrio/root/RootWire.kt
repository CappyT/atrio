package sh.cappyt.atrio.root

/** The helper runs only the first 255 bytes of a command (docs/device/root-helper.md). */
internal const val MAX_COMMAND_BYTES = 255

private const val SEPARATOR = '\u001e'

/** Joins the lines with 0x1E and puts the exit code in front: the helper returns one line of stdout. */
internal fun wrap(command: String): String =
    "o=\$({ $command; } 2>&1); c=\$?; s=\$(printf '\\036'); echo \"\$c|\${o//\$'\\n'/\$s}\""

internal fun fitsTheHelper(wrapped: String): Boolean = wrapped.encodeToByteArray().size <= MAX_COMMAND_BYTES

/** Returns null when the reply is not `<exit code>|<output>` (an empty reply, no `|`, a code that is not a number). */
internal fun parseReply(bytes: ByteArray?): RootResult.Output? {
    val text = bytes?.decodeToString()?.removeSuffix("\n") ?: return null
    val bar = text.indexOf('|')
    if (bar < 0) return null
    val exitCode = text.substring(0, bar).toIntOrNull() ?: return null
    val body = text.substring(bar + 1)
    return RootResult.Output(if (body.isEmpty()) emptyList() else body.split(SEPARATOR), exitCode)
}
