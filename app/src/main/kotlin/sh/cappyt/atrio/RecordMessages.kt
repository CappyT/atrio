package sh.cappyt.atrio

import androidx.annotation.StringRes
import sh.cappyt.atrio.capture.RecordEvent

/** The message of a recording event, or null for a saved file: the file is the answer. */
@StringRes
fun recordMessage(event: RecordEvent): Int? = when (event) {
    RecordEvent.Failed -> R.string.overlay_record_failed
    RecordEvent.NoSound -> R.string.overlay_record_no_sound
    RecordEvent.LowSpace -> R.string.overlay_record_low_space
    RecordEvent.Saved -> null
}
