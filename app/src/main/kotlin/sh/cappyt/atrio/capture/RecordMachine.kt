package sh.cappyt.atrio.capture

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The state changes of a recording, with no Android type. Each call that does not fit the current state
 * changes nothing. [events] has no replay.
 */
class RecordMachine {
    private val current = MutableStateFlow<RecordState>(RecordState.Idle)
    private val emitted = MutableSharedFlow<RecordEvent>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private var cancelled = false
    private var wantPaused = false

    /** Called with each change of the pause, outside the lock of the machine. */
    @Volatile
    var onPause: ((Boolean) -> Unit)? = null

    val state: StateFlow<RecordState> = current
    val events: SharedFlow<RecordEvent> = emitted

    /** True while the Overlay is open and a recording starts or runs. */
    val pauseWanted: Boolean
        @Synchronized get() = wantPaused

    /** True when the call moved the state from `Idle` to `Starting`. */
    @Synchronized
    fun start(): Boolean {
        if (current.value != RecordState.Idle) return false
        cancelled = false
        current.value = RecordState.Starting
        return true
    }

    /** The capture intent came back with no result. */
    @Synchronized
    fun captureRefused() {
        if (current.value == RecordState.Starting) {
            idle()
            emitted.tryEmit(RecordEvent.Failed)
        } else {
            cancelled = false
        }
    }

    /**
     * The capture intent came back with a projection. False means the service must release it: the start was
     * cancelled or is no longer wanted.
     */
    @Synchronized
    fun projectionReady(): Boolean {
        if (current.value == RecordState.Starting) return true
        cancelled = false
        return false
    }

    /** The projection or an encoder failed. A start fails. A recording stops, and keeps what it holds. */
    @Synchronized
    fun projectionFailed() {
        when (current.value) {
            RecordState.Starting -> {
                idle()
                emitted.tryEmit(RecordEvent.Failed)
            }
            is RecordState.Recording -> current.value = RecordState.Stopping
            else -> Unit
        }
    }

    /** False when the start was cancelled in the meantime: the service must discard the recording. */
    @Synchronized
    fun recordingStarted(withSound: Boolean): Boolean {
        if (current.value != RecordState.Starting) return false
        current.value = RecordState.Recording(0, wantPaused)
        if (!withSound) emitted.tryEmit(RecordEvent.NoSound)
        return true
    }

    /** True when the call moved the state. A stop during `Starting` cancels the start. */
    @Synchronized
    fun stop(reason: StopReason): Boolean {
        when (current.value) {
            RecordState.Starting -> {
                cancelled = true
                idle()
            }
            is RecordState.Recording -> {
                current.value = RecordState.Stopping
                if (reason == StopReason.LowSpace) emitted.tryEmit(RecordEvent.LowSpace)
            }
            else -> return false
        }
        return true
    }

    /** The service wrote the file. [saved] is false for a file that the service deleted. */
    @Synchronized
    fun finished(saved: Boolean) {
        if (current.value != RecordState.Stopping) return
        idle()
        emitted.tryEmit(if (saved) RecordEvent.Saved else RecordEvent.Failed)
    }

    @Synchronized
    fun updateRecorded(recordedMillis: Long) {
        val now = current.value as? RecordState.Recording ?: return
        if (now.recordedMillis != recordedMillis) current.value = now.copy(recordedMillis = recordedMillis)
    }

    fun setPaused(on: Boolean) {
        val changed = synchronized(this) {
            when (val now = current.value) {
                RecordState.Starting -> {
                    wantPaused = on
                    false
                }
                is RecordState.Recording -> {
                    wantPaused = on
                    (now.paused != on).also { if (it) current.value = now.copy(paused = on) }
                }
                else -> false
            }
        }
        if (changed) onPause?.invoke(on)
    }

    private fun idle() {
        wantPaused = false
        current.value = RecordState.Idle
    }
}
