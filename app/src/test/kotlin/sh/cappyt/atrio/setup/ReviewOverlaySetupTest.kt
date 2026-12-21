package sh.cappyt.atrio.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootResult

/** Adversarial checks of the setup step and of "Turn on" (review of task 4.3). */
class ReviewOverlaySetupTest {
    private val put = "settings put secure enabled_accessibility_services"
    private val shortEntry = "sh.cappyt.atrio/.OverlayService"

    // The system settings (SettingsLib AccessibilityUtils.setAccessibilityServiceState) write each entry with
    // ComponentName.flattenToString(): the full form. The owner reaches that screen through the fallback of "Turn on".
    private val fullEntry = "sh.cappyt.atrio/sh.cappyt.atrio.OverlayService"
    private val owner = "io.unom.punktfunk/.KeyCaptureService"

    /** A device list that the commands change: `settings put` writes it, `settings get` reads it. */
    private class Device(var list: String, private val millisPerCall: Long = 0) {
        val commands = mutableListOf<String>()
        val runRoot: suspend (String, kotlin.time.Duration) -> RootResult = { command, _ ->
            commands += command
            if (millisPerCall > 0) delay(millisPerCall)
            when {
                command.startsWith("settings get secure enabled_accessibility_services") ->
                    RootResult.Output(listOf(list), 0)
                command.startsWith("settings put secure enabled_accessibility_services") -> {
                    list = command.substringAfter("'").substringBeforeLast("'")
                    RootResult.Output(emptyList(), 0)
                }
                else -> RootResult.Output(emptyList(), 0)
            }
        }
    }

    /** The system holds a set of components: both forms name one component, so the rebind needs a write without it. */
    @Test
    fun turnOnRebindsAServiceThatTheSystemSettingsListedInTheFullForm() = runTest {
        val device = Device("$owner:$fullEntry")
        val setup = OverlaySetup(this, device.runRoot, connected = { false }, setupDone = { true }, markSetupDone = {})
        assertTrue(setup.turnOn())
        val puts = device.commands.filter { it.startsWith(put) }
        assertEquals(listOf("$put '$owner'", "$put '$owner:$shortEntry'"), puts, "no write without the entry: no rebind")
    }

    @Test
    fun turnOnWithTheServiceConnectedAndListedInTheFullFormWritesNoList() = runTest {
        val device = Device("$owner:$fullEntry")
        val setup = OverlaySetup(this, device.runRoot, connected = { true }, setupDone = { true }, markSetupDone = {})
        assertTrue(setup.turnOn())
        assertTrue(device.commands.none { it.startsWith(put) })
    }

    @Test
    fun theSetupStepDoesNotAddASecondEntryForAServiceListedInTheFullForm() = runTest {
        val device = Device("$owner:$fullEntry")
        val setup = OverlaySetup(this, device.runRoot, connected = { true }, setupDone = { false }, markSetupDone = {})
        assertTrue(setup.runAtStart())
        assertEquals("$owner:$fullEntry", device.list)
    }

    /**
     * "Turn on" runs in the scope of the settings page (`rememberCoroutineScope`). The owner confirms and leaves the
     * page (B or Home) while the first write runs: the scope ends between "without" and "with".
     */
    @Test
    fun aTurnOnThatEndsEarlyNeverLeavesTheListWithoutTheService() = runTest {
        val device = Device("$owner:$shortEntry", millisPerCall = 30)
        val setup = OverlaySetup(this, device.runRoot, connected = { false }, setupDone = { true }, markSetupDone = {})
        val job = launch { setup.turnOn() }
        advanceTimeBy(61)
        job.cancel()
        advanceUntilIdle()
        assertTrue(shortEntry in device.list.split(':'), "the list lost the service: '${device.list}'")
    }
}
