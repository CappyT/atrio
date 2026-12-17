package sh.cappyt.atrio.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.R
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootLimits
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.store.HubState

class HomeSetupTest {
    private class Rig(
        var held: Boolean = false,
        var state: HubState = HubState(),
        val grantsRole: Boolean = false,
        val reply: RootResult = RootResult.Output(emptyList(), 0),
    ) {
        val commands = mutableListOf<Pair<String, Duration>>()
        var dialogs = 0
        val log = mutableListOf<String>()

        val setup = HomeSetup(
            roleHeld = { held },
            runRoot = { command, limit ->
                commands += command to limit
                if (grantsRole) held = true
                reply
            },
            setupDone = { state.setupDone },
            markSetupDone = { state = state.copy(setupDone = true) },
            dialogRequest = { "dialog${++dialogs}" },
            log = { log += it },
        )
    }

    private fun failed(kind: RootFailure) = RootResult.Failure(kind)

    @Test
    fun aRoleThatCameDespiteAHelperTimeoutNeedsNoDialog() = runTest {
        val rig = Rig(grantsRole = true, reply = failed(RootFailure.Timeout))
        assertEquals(SetupResult.TakenThroughHelper, rig.setup.run())
        assertEquals(0, rig.dialogs)
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun roleAlreadyHeldRunsNoCommand() = runTest {
        val rig = Rig(held = true)
        assertEquals(SetupResult.AlreadyHeld, rig.setup.run())
        assertTrue(rig.commands.isEmpty())
        assertEquals(0, rig.dialogs)
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun roleTakenThroughTheHelper() = runTest {
        val rig = Rig(grantsRole = true)
        assertEquals(SetupResult.TakenThroughHelper, rig.setup.run())
        assertEquals(
            listOf("cmd role add-role-holder android.app.role.HOME sh.cappyt.atrio" to RootLimits.HomeRole),
            rig.commands,
        )
        assertEquals(0, rig.dialogs)
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun eachHelperFailureGivesItsMessageAndTheDialog() = runTest {
        val expected = mapOf(
            RootFailure.NotAvailable to R.string.setup_failed_not_available,
            RootFailure.Busy to R.string.setup_failed_busy,
            RootFailure.Timeout to R.string.setup_failed_timeout,
            RootFailure.TooLong to R.string.setup_failed_too_long,
        )
        assertEquals(RootFailure.entries.toSet(), expected.keys)
        for ((kind, message) in expected) {
            val rig = Rig(reply = failed(kind))
            assertEquals(
                SetupResult.NeedsDialog(SetupFailure.Helper(kind), message, "dialog1"),
                rig.setup.run(),
                "$kind",
            )
            assertTrue(rig.state.setupDone, "$kind")
        }
    }

    @Test
    fun nonZeroExitCodeNeedsTheDialog() = runTest {
        val rig = Rig(reply = RootResult.Output(listOf("denied"), 3))
        assertEquals(
            SetupResult.NeedsDialog(SetupFailure.NotGranted(3), R.string.setup_failed_not_granted, "dialog1"),
            rig.setup.run(),
        )
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun exitCodeZeroWithoutTheRoleNeedsTheDialog() = runTest {
        val rig = Rig(grantsRole = false)
        assertEquals(
            SetupResult.NeedsDialog(SetupFailure.NotGranted(0), R.string.setup_failed_not_granted, "dialog1"),
            rig.setup.run(),
        )
        assertEquals(1, rig.commands.size)
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun startDoesNothingWhenSetupIsDone() = runTest {
        val rig = Rig(state = HubState(setupDone = true))
        assertEquals(SetupResult.Skipped, rig.setup.runAtStart())
        assertTrue(rig.commands.isEmpty())
        assertEquals(0, rig.dialogs)
    }

    @Test
    fun startRunsTheStepsWhenSetupIsNotDone() = runTest {
        val rig = Rig(grantsRole = true)
        assertEquals(SetupResult.TakenThroughHelper, rig.setup.runAtStart())
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun secondEntryPointRunsAgainAfterSetupIsDone() = runTest {
        val rig = Rig(state = HubState(setupDone = true), grantsRole = true)
        assertEquals(SetupResult.TakenThroughHelper, rig.setup.run())
        assertEquals(1, rig.commands.size)
        assertTrue(rig.state.setupDone)
    }

    @Test
    fun eachStepIsLogged() = runTest {
        val rig = Rig(reply = failed(RootFailure.Busy))
        rig.setup.run()
        assertEquals(
            listOf(
                "role not held, running the Root Helper command",
                "helper failed: Busy",
                "role not granted, asking for the system dialog",
                "setup_done set",
            ),
            rig.log,
        )
    }
}
