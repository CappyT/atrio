package sh.cappyt.atrio.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class OverlaySetupTest {
    private class Rig(
        val list: String?,
        val connected: Boolean = false,
        val failAt: Int? = null,
        var done: Boolean = false,
    ) {
        val commands = mutableListOf<String>()
        val setup = OverlaySetup(
            scope = CoroutineScope(Dispatchers.Unconfined),
            runRoot = { command, _ ->
                commands += command
                when {
                    commands.size == failAt -> RootResult.Failure(RootFailure.Timeout)
                    command.startsWith("settings get") -> RootResult.Output(listOfNotNull(list), 0)
                    else -> RootResult.Output(emptyList(), 0)
                }
            },
            connected = { connected },
            setupDone = { done },
            markSetupDone = { done = true },
        )
    }

    private val entry = "sh.cappyt.atrio/.OverlayService"
    private val put = "settings put secure enabled_accessibility_services"
    private val tail = listOf(
        "settings put secure accessibility_enabled 1",
        "pm grant sh.cappyt.atrio android.permission.RECORD_AUDIO",
        "pm grant sh.cappyt.atrio android.permission.POST_NOTIFICATIONS",
        "appops set sh.cappyt.atrio PROJECT_MEDIA allow",
    )

    private suspend fun putOf(list: String?): String? {
        val rig = Rig(list)
        assertTrue(rig.setup.runAtStart())
        return rig.commands.firstOrNull { it.startsWith(put) }
    }

    @Test
    fun aNullListGivesTheNameAlone() = runTest { assertEquals("$put '$entry'", putOf("null")) }

    @Test
    fun noListAtAllGivesTheNameAlone() = runTest { assertEquals("$put '$entry'", putOf(null)) }

    @Test
    fun anEmptyTextGivesTheNameAlone() = runTest { assertEquals("$put '$entry'", putOf("")) }

    @Test
    fun oneServiceIsKept() = runTest { assertEquals("$put 'a/.A:$entry'", putOf("a/.A")) }

    @Test
    fun twoServicesAreKept() = runTest { assertEquals("$put 'a/.A:b/.B:$entry'", putOf("a/.A:b/.B")) }

    @Test
    fun aListThatHoldsTheEntryGetsNoListWrite() = runTest {
        val rig = Rig("a/.A:$entry")
        assertTrue(rig.setup.runAtStart())
        assertTrue(rig.commands.none { it.startsWith(put) })
        assertEquals(listOf("settings get secure enabled_accessibility_services") + tail, rig.commands)
        assertTrue(rig.done)
    }

    @Test
    fun theCommandsRunInTheOrderOfTheDesign() = runTest {
        val rig = Rig("a/.A")
        rig.setup.runAtStart()
        assertEquals(
            listOf("settings get secure enabled_accessibility_services", "$put 'a/.A:$entry'") + tail,
            rig.commands,
        )
    }

    @Test
    fun aFailureAtEachStepLeavesTheStepNotDone() = runTest {
        for (step in 1..6) {
            val rig = Rig("a/.A", failAt = step)
            assertFalse(rig.setup.runAtStart(), "step $step")
            assertFalse(rig.done, "step $step")
            assertEquals(step, rig.commands.size, "step $step")
        }
    }

    @Test
    fun aNonZeroExitCodeCountsAsAFailure() = runTest {
        var done = false
        val setup = OverlaySetup(
            scope = CoroutineScope(Dispatchers.Unconfined),
            runRoot = { command, _ ->
                if (command.startsWith("pm grant")) RootResult.Output(emptyList(), 255)
                else RootResult.Output(emptyList(), 0)
            },
            connected = { false },
            setupDone = { done },
            markSetupDone = { done = true },
        )
        assertFalse(setup.runAtStart())
        assertFalse(done)
    }

    @Test
    fun aStepThatIsDoneRunsNothing() = runTest {
        val rig = Rig("a/.A", done = true)
        assertTrue(rig.setup.runAtStart())
        assertTrue(rig.commands.isEmpty())
    }

    @Test
    fun turnOnWithTheEntryListedAndNotConnectedWritesTheListWithoutThenWith() = runTest {
        val rig = Rig("a/.A:$entry:b/.B", connected = false)
        assertTrue(rig.setup.turnOn())
        assertEquals(
            listOf(
                "settings get secure enabled_accessibility_services",
                "$put 'a/.A:b/.B'",
                "$put 'a/.A:b/.B:$entry'",
            ),
            rig.commands,
        )
    }

    @Test
    fun turnOnWithTheEntryNotListedRunsEnable() = runTest {
        val rig = Rig("a/.A")
        assertTrue(rig.setup.turnOn())
        assertEquals(
            listOf("settings get secure enabled_accessibility_services", "$put 'a/.A:$entry'", tail[0]),
            rig.commands,
        )
    }

    @Test
    fun turnOnWithTheEntryListedAndConnectedRunsEnable() = runTest {
        val rig = Rig(entry, connected = true)
        assertTrue(rig.setup.turnOn())
        assertEquals(listOf("settings get secure enabled_accessibility_services", tail[0]), rig.commands)
    }

    @Test
    fun turnOnReportsAFailureSoTheCallerOpensTheSettings() = runTest {
        assertFalse(Rig(entry, failAt = 2).setup.turnOn())
        assertFalse(Rig(entry, failAt = 3).setup.turnOn())
        assertFalse(Rig("a/.A", failAt = 1).setup.turnOn())
    }
}
