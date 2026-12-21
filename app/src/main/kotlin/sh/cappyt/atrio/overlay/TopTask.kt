package sh.cappyt.atrio.overlay

const val TopTaskCommand = "dumpsys activity activities | grep -m1 topResumedActivity"
const val TopTaskLimitMillis = 1000L

private val TaskId = Regex("""\bt(\d+)\}""")

/**
 * The task id of [packageName] from the output of [TopTaskCommand], or null. The exit code does not matter: `grep -m1`
 * can end `dumpsys` with a broken pipe, which adds a line after the one that holds the id.
 */
fun topTaskId(output: String, packageName: String): Int? {
    val line = output.split('\n', '\u001e').firstOrNull { "topResumedActivity" in it } ?: return null
    if (!Regex("""\bu\d+ ${Regex.escape(packageName)}/""").containsMatchIn(line)) return null
    return TaskId.findAll(line).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
}
