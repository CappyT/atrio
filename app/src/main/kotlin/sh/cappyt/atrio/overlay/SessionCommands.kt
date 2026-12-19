package sh.cappyt.atrio.overlay

const val CloseLimitMillis = 5000L

enum class CloseResult { Closed, StillRunning }

private val PackageName = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")

/** The close command of [packageName], or null for a name that is not a package: nothing is sent for it. */
fun closeCommand(packageName: String): String? =
    packageName.takeIf { PackageName.matches(it) }?.let { "am force-stop $it; sleep 0.3; pidof $it" }

/** An output that is not empty is a pid: the app still runs. */
fun closeResult(output: String): CloseResult =
    if (output.isBlank()) CloseResult.Closed else CloseResult.StillRunning
