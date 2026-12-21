package sh.cappyt.atrio

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import sh.cappyt.atrio.overlay.CloseLimitMillis
import sh.cappyt.atrio.overlay.CloseResult
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.overlay.closeCommand
import sh.cappyt.atrio.overlay.closeResult
import sh.cappyt.atrio.root.RootResult

/**
 * Stops [app] with the close command on the Root Helper, then goes home. [notClosed] gets the label of an app that
 * still runs, or whose stop could not be tried: a refused package or a failed root call.
 */
internal suspend fun closeApp(
    app: Front.App,
    runRoot: suspend (String, Duration) -> RootResult,
    goHome: () -> Unit,
    notClosed: (String) -> Unit,
) {
    val command = closeCommand(app.packageName)
    val result = command?.let { runRoot(it, CloseLimitMillis.milliseconds) }
    val closed = result is RootResult.Output && closeResult(result.lines.joinToString("\n")) == CloseResult.Closed
    goHome()
    if (!closed) notClosed(app.label)
}
