package sh.cappyt.atrio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.overlay.SessionRow

/**
 * The effects of the rows of the session panel. Each row but resume works on the app in front when the owner confirmed it.
 * A stop of the recording comes before the close: the Overlay then still holds the pause, and the file ends at its open.
 */
internal class SessionRunner(
    private val scope: CoroutineScope,
    private val front: () -> Front,
    private val closeOverlay: () -> Unit,
    private val isRecording: () -> Boolean,
    private val startRecording: () -> Unit,
    private val stopRecording: () -> Unit,
    private val screenshot: suspend (Front.App) -> Unit,
    private val closeApp: suspend (Front.App) -> Unit,
) {
    fun run(row: SessionRow) {
        val app = front() as? Front.App
        when (row) {
            SessionRow.Resume -> closeOverlay()
            SessionRow.Screenshot -> {
                closeOverlay()
                if (app != null) scope.launch { screenshot(app) }
            }
            SessionRow.Record -> {
                if (isRecording()) stopRecording() else startRecording()
                closeOverlay()
            }
            SessionRow.CloseApp -> {
                closeOverlay()
                if (app != null) scope.launch { closeApp(app) }
            }
        }
    }
}
