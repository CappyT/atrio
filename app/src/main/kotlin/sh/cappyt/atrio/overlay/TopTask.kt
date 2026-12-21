package sh.cappyt.atrio.overlay

const val TopTaskCommand = "dumpsys activity activities | grep -m1 topResumedActivity"
const val TopTaskLimitMillis = 1000L

private val TaskId = Regex("""\bt(\d+)\}""")
private val Component = Regex("""\bu\d+ ([^/ ]+)/([^ }]+)""")

/** The package and the class of the top resumed activity. */
data class TopActivity(val packageName: String, val className: String)

/** The top resumed activity from the output of [TopTaskCommand], or null. A class that starts with a dot is short for the package. */
fun topActivity(output: String): TopActivity? {
    val line = output.split('\n', '\u001e').firstOrNull { "topResumedActivity" in it } ?: return null
    val (packageName, name) = Component.find(line)?.destructured ?: return null
    return TopActivity(packageName, if (name.startsWith(".")) packageName + name else name)
}

/**
 * The task id of [packageName] from the output of [TopTaskCommand], or null. The exit code does not matter: `grep -m1`
 * can end `dumpsys` with a broken pipe, which adds a line after the one that holds the id.
 */
fun topTaskId(output: String, packageName: String): Int? {
    val line = output.split('\n', '\u001e').firstOrNull { "topResumedActivity" in it } ?: return null
    if (!Regex("""\bu\d+ ${Regex.escape(packageName)}/""").containsMatchIn(line)) return null
    return TaskId.findAll(line).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
}
