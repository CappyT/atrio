package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.commands.RunEvent
import sh.cappyt.atrio.commands.RunResult

class CommandMessagesTest {
    @Test
    fun eachResultHasItsMessage() {
        assertEquals(MessageText(R.string.hub_command_done, listOf("Reset")), runMessage(RunEvent("Reset", RunResult.Done)))
        assertEquals(
            MessageText(R.string.hub_command_failed, listOf("Reset", 3)),
            runMessage(RunEvent("Reset", RunResult.Failed(3))),
        )
        assertEquals(MessageText(R.string.hub_command_long, listOf("Reset")), runMessage(RunEvent("Reset", RunResult.Long)))
        assertEquals(
            MessageText(R.string.hub_command_unstarted, listOf("Reset")),
            runMessage(RunEvent("Reset", RunResult.Unstarted)),
        )
    }
}
