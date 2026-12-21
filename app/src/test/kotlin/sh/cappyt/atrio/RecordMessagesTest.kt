package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.capture.RecordEvent

class RecordMessagesTest {
    @Test
    fun eachEventButSavedHasItsMessage() {
        assertEquals(R.string.overlay_record_failed, recordMessage(RecordEvent.Failed))
        assertEquals(R.string.overlay_record_no_sound, recordMessage(RecordEvent.NoSound))
        assertEquals(R.string.overlay_record_low_space, recordMessage(RecordEvent.LowSpace))
        assertNull(recordMessage(RecordEvent.Saved))
    }
}
