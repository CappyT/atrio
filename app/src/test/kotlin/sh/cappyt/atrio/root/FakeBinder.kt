package sh.cappyt.atrio.root

import kotlin.math.max

internal fun reply(text: String): ByteArray = text.encodeToByteArray()

internal fun output(vararg lines: String, exitCode: Int = 0): ByteArray =
    reply("$exitCode|${lines.joinToString("\u001e")}\n")

internal val probeCommand = wrap("id -u")

/** Records each call. [probe] answers the probe command, [handler] every other command. */
internal class FakeBinder(
    var probe: suspend () -> ByteArray? = { output("0") },
    var handler: suspend (String) -> ByteArray? = { output() },
) {
    val commands = mutableListOf<String>()
    val flags = mutableListOf<String>()
    var maxActive = 0
    private var active = 0

    suspend fun call(command: String, flag: String): ByteArray? {
        commands += command
        flags += flag
        active++
        maxActive = max(maxActive, active)
        try {
            return if (command == probeCommand) probe() else handler(command)
        } finally {
            active--
        }
    }
}

internal fun isScriptCommand(command: String) = command.startsWith("cd ")

/** The script file named by `cd <folder> && sh limit.sh <n>.sh <seconds>`. */
internal fun scriptFileOf(command: String): java.io.File {
    val (folder, rest) = command.removePrefix("cd ").split(" && ")
    return java.io.File(folder, rest.split(" ")[2])
}
