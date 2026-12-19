package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class HomeHandoverTest {
    private class Rig(
        val key: Int?,
        var protection: Boolean? = null,
        val services: String? = null,
        val reply: RootResult = RootResult.Output(emptyList(), 0),
    ) {
        val commands = mutableListOf<String>()
        val handover = HomeHandover(
            readKey = { key },
            runRoot = { command, _ ->
                commands += command
                reply
            },
            homeProtection = { protection },
            setHomeProtection = { protection = it },
            enabledServices = { services },
        )
    }

    private val zero = "settings put system prevent_press_home_accidentally 0"
    private val one = "settings put system prevent_press_home_accidentally 1"
    private val entry = "sh.cappyt.atrio/.OverlayService"

    @Test
    fun takeWithKeyOneStoresTrueAndWritesZero() = runTest {
        val rig = Rig(key = 1)
        assertTrue(rig.handover.take())
        assertEquals(true, rig.protection)
        assertEquals(listOf(zero), rig.commands)
    }

    @Test
    fun takeWithKeyZeroAndNullStoresFalse() = runTest {
        val rig = Rig(key = 0, protection = null)
        rig.handover.take()
        assertEquals(false, rig.protection)
        assertTrue(rig.commands.isEmpty())
    }

    @Test
    fun takeWithKeyZeroAndFalseChangesNothing() = runTest {
        val rig = Rig(key = 0, protection = false)
        rig.handover.take()
        assertEquals(false, rig.protection)
        assertTrue(rig.commands.isEmpty())
    }

    @Test
    fun takeWithKeyZeroAndTrueKeepsTrue() = runTest {
        val rig = Rig(key = 0, protection = true)
        rig.handover.take()
        assertEquals(true, rig.protection)
        assertTrue(rig.commands.isEmpty())
    }

    @Test
    fun takeWithAnAbsentKeyChangesNothing() = runTest {
        val rig = Rig(key = null)
        rig.handover.take()
        assertNull(rig.protection)
        assertTrue(rig.commands.isEmpty())
    }

    @Test
    fun takeReportsARootFailure() = runTest {
        val rig = Rig(key = 1, reply = RootResult.Failure(RootFailure.Busy))
        assertFalse(rig.handover.take())
        assertEquals(true, rig.protection)
    }

    @Test
    fun giveBackWithTrueWritesOne() = runTest {
        val rig = Rig(key = 0, protection = true)
        rig.handover.giveBack()
        assertEquals(listOf(one), rig.commands)
    }

    @Test
    fun giveBackWithFalseOrNullWritesNothing() = runTest {
        for (value in listOf(false, null)) {
            val rig = Rig(key = 0, protection = value)
            assertTrue(rig.handover.giveBack())
            assertTrue(rig.commands.isEmpty())
        }
    }

    @Test
    fun atStartWithTheEntryNotListedAndTrueWritesOne() = runTest {
        for (services in listOf(null, "", "null", "a/.A")) {
            val rig = Rig(key = 0, protection = true, services = services)
            rig.handover.atStart()
            assertEquals(listOf(one), rig.commands, "services $services")
        }
    }

    @Test
    fun atStartWithTheEntryListedWritesNothing() = runTest {
        val rig = Rig(key = 0, protection = true, services = "a/.A:$entry")
        rig.handover.atStart()
        assertTrue(rig.commands.isEmpty())
    }

    @Test
    fun atStartWithTheEntryNotListedAndNotTrueWritesNothing() = runTest {
        for (value in listOf(false, null)) {
            val rig = Rig(key = 0, protection = value, services = "a/.A")
            rig.handover.atStart()
            assertTrue(rig.commands.isEmpty())
        }
    }

    @Test
    fun aNonZeroExitCodeCountsAsAFailure() = runTest {
        val rig = Rig(key = 1, reply = RootResult.Output(emptyList(), 1))
        assertFalse(rig.handover.take())
    }
}
