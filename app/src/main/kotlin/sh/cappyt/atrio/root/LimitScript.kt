package sh.cappyt.atrio.root

import java.io.File

object RootFolders {
    val Functions = File("/data/user/0/sh.cappyt.atrio/files/root/functions")
    val Commands = File("/data/user/0/sh.cappyt.atrio/files/root/commands")
    val Readings = File("/data/user/0/sh.cappyt.atrio/files/root/readings")
    val Driver = File("/data/user/0/sh.cappyt.atrio/files/root/driver")
    val Swap = File("/data/user/0/sh.cappyt.atrio/files/root/swap")
    val Clocks = File("/data/user/0/sh.cappyt.atrio/files/root/clocks")
}

internal const val LIMIT_SCRIPT_NAME = "limit.sh"

/** The part of the output that the limit script returns. */
internal const val OUTPUT_TAIL_BYTES = 4000

/** Runs `$1` as a process group of its own and ends the group with `kill -9` after `$2` seconds. */
internal val LIMIT_SCRIPT: String = listOf(
    "setsid sh \"\$1\" > \"\$1.out\" 2>&1 &",
    "q=\$!",
    "setsid sh -c 'sleep \"\$1\"; : > \"\$3\"; kill -9 -- -\"\$2\"' x \"\$2\" \"\$q\" \"\$1.end\" > /dev/null 2>&1 &",
    "w=\$!",
    "wait \$q",
    "c=\$?",
    "kill -9 -- -\$w 2>/dev/null",
    "[ -e \"\$1.end\" ] && c=T",
    "o=\$(tail -c $OUTPUT_TAIL_BYTES \"\$1.out\")",
    "s=\$(printf '\\036')",
    "printf '%s\\n' \"\$c|\${o//\$'\\n'/\$s}\"",
).joinToString("\n", postfix = "\n")

/**
 * Parses the reply of the limit script: `<code>|<output>`, where the code is the letter `T` when the limit ended
 * the command. The cut of the output can break its first character: the bytes of that character are dropped.
 */
internal fun parseScriptReply(bytes: ByteArray?): RootResult? {
    if (bytes == null) return null
    val bar = bytes.indexOf('|'.code.toByte())
    if (bar < 0) return null
    if (bar == 1 && bytes[0] == 'T'.code.toByte()) return RootResult.Failure(RootFailure.Timeout)
    var start = bar + 1
    while (start < bytes.size && (bytes[start].toInt() and 0xC0) == 0x80) start++
    return parseReply(bytes.copyOfRange(0, bar + 1) + bytes.copyOfRange(start, bytes.size))
}
