package sh.cappyt.atrio.capture

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The one entry point of the recording. The process has one object: [get]. [RecordService] does the work and
 * reads the state changes of [machine].
 */
class Recorder private constructor(private val context: Context) {
    internal val machine = RecordMachine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var starts = 0

    val state: StateFlow<RecordState> = machine.state
    val events: SharedFlow<RecordEvent> = machine.events

    @Synchronized
    fun start() {
        if (!machine.start()) return
        val mine = ++starts
        val intent = Intent(context, CaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: RuntimeException) {
            machine.captureRefused()
            return
        }
        // The system can block the start of the activity with no error.
        scope.launch {
            delay(RecordSettings.CAPTURE_TIMEOUT_MILLIS)
            if (starts == mine && machine.state.value == RecordState.Starting) machine.captureRefused()
        }
    }

    fun stop() {
        stop(StopReason.User)
    }

    internal fun stop(reason: StopReason) {
        machine.stop(reason)
    }

    /** The Overlay calls it with true when it opens and with false when it closes. */
    fun setPaused(on: Boolean) = machine.setPaused(on)

    /** Deletes each pending item of Atrio in the folder of the recordings, which a dead process left. */
    suspend fun deletePending() = whenVolumeReady {
        if (machine.state.value != RecordState.Idle) return@whenVolumeReady
        val extras = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?",
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf("${RecordFile.RELATIVE_PATH}/%"),
            )
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_ONLY)
        }
        context.contentResolver.delete(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), extras)
    }

    companion object {
        @Volatile
        private var shared: Recorder? = null

        fun get(context: Context): Recorder =
            shared ?: synchronized(this) {
                shared ?: Recorder(context.applicationContext).also { shared = it }
            }
    }
}

/**
 * Runs [action] on the shared storage. The service starts before that storage is there when the device starts, and
 * MediaStore then throws: [action] runs again after [wait], [tries] times at most.
 */
internal suspend fun whenVolumeReady(tries: Int = 30, wait: Duration = 2.seconds, action: () -> Unit) {
    repeat(tries) {
        try {
            return action()
        } catch (_: IllegalArgumentException) {
            delay(wait)
        }
    }
}
