package sh.cappyt.atrio.capture

sealed interface RecordState {
    data object Idle : RecordState

    data object Starting : RecordState

    /** [recordedMillis] counts only the recorded frames. */
    data class Recording(val recordedMillis: Long, val paused: Boolean) : RecordState

    data object Stopping : RecordState
}

enum class StopReason { User, ScreenOff, LowSpace, ProjectionEnded }

enum class RecordEvent { Failed, NoSound, LowSpace, Saved }
