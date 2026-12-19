package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionCommandsTest {
    @Test
    fun aValidPackageGivesTheCloseCommand() {
        assertEquals("am force-stop com.game.app_1; sleep 0.3; pidof com.game.app_1", closeCommand("com.game.app_1"))
    }

    @Test
    fun aPackageOfTwoPartsIsValid() {
        assertEquals("am force-stop a.b; sleep 0.3; pidof a.b", closeCommand("a.b"))
    }

    @Test
    fun aRefusedPackageGivesNoCommand() {
        for (name in listOf("a", "a;b.c", "a b.c", "'a.b'", "", ".a.b", "a.b.", "a..b", "a.b\n", "a.b;id", "a.b\$(id)", "é.b")) {
            assertNull(closeCommand(name), name)
        }
    }

    @Test
    fun anEmptyOutputMeansTheAppClosed() {
        assertEquals(CloseResult.Closed, closeResult(""))
        assertEquals(CloseResult.Closed, closeResult("\n"))
    }

    @Test
    fun aPidInTheOutputMeansTheAppStillRuns() {
        assertEquals(CloseResult.StillRunning, closeResult("1234\n"))
        assertEquals(CloseResult.StillRunning, closeResult("1234 5678"))
    }

    @Test
    fun theLimitIsFiveSeconds() {
        assertEquals(5000L, CloseLimitMillis)
    }
}
