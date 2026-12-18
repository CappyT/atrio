package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

private class FakeVendor : VendorSource {
    val values = mutableMapOf<String, String>()
    private val version = MutableStateFlow(0)

    fun put(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
        version.value++
    }

    override fun read(key: String): String? = values[key]

    override fun observe(key: String): Flow<String?> = version.map { values[key] }.distinctUntilChanged()
}

/** Applies each `settings put system` of a command to [vendor], as the device does. */
private class FakeRoot(private val vendor: FakeVendor) {
    val commands = mutableListOf<String>()
    var gate: CompletableDeferred<Unit>? = null
    var apply = true
    var result: RootResult? = null
    var output = emptyList<String>()

    suspend fun run(command: String, limit: Duration): RootResult {
        commands += command
        gate?.await()
        if (apply) {
            for (part in command.split(" && ")) {
                val words = part.split(" ")
                if (part.startsWith("settings put system ")) vendor.put(words[3], words[4].trim('\''))
            }
        }
        return result ?: RootResult.Output(output, 0)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceFunctionsTest {
    private class Rig(scope: CoroutineScope) {
        val vendor = FakeVendor()
        val root = FakeRoot(vendor)
        val functions = DeviceFunctions(root::run, vendor, { 120.00001f }, scope)
        val failures = mutableListOf<String>()

        init {
            scope.launch { functions.failedWrites.collect { failures += it } }
        }
    }

    private fun TestScope.rig() = Rig(backgroundScope).also { runCurrent() }

    @Test
    fun theHubWritesNothingAtStart() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "5")
        rig.functions.start()
        runCurrent()
        assertEquals(emptyList(), rig.root.commands)
        assertEquals(5, rig.functions.fanMode.state.value)
    }

    @Test
    fun aWriteReachesTheDeviceAndTheStateShowsTheRead() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "4")
        rig.functions.start()
        rig.functions.fanMode.set(5)
        runCurrent()
        assertEquals(listOf("settings put system fan_mode 5"), rig.root.commands)
        assertEquals(5, rig.functions.fanMode.state.value)
        assertEquals(emptyList(), rig.failures)
    }

    @Test
    fun theStateFollowsAnotherWriter() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "4")
        rig.functions.start()
        runCurrent()
        rig.vendor.put("fan_mode", "1")
        runCurrent()
        assertEquals(1, rig.functions.fanMode.state.value)
        rig.functions.stop()
        rig.vendor.put("fan_mode", "5")
        runCurrent()
        assertEquals(1, rig.functions.fanMode.state.value)
    }

    @Test
    fun aFailedHelperCallKeepsTheOldValueAndNamesTheFunction() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "4")
        rig.root.result = RootResult.Failure(RootFailure.NotAvailable)
        rig.root.apply = false
        rig.functions.start()
        rig.functions.fanMode.set(5)
        runCurrent()
        assertEquals(4, rig.functions.fanMode.state.value)
        assertEquals(listOf("fan_mode"), rig.failures)
    }

    @Test
    fun aTimeoutIsAFailure() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "4")
        rig.root.result = RootResult.Failure(RootFailure.Timeout)
        rig.root.apply = false
        rig.functions.fanMode.set(5)
        runCurrent()
        assertEquals(listOf("fan_mode"), rig.failures)
        assertEquals(4, rig.functions.fanMode.state.value)
    }

    @Test
    fun anExitCodeThatIsNotZeroIsAFailure() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "4")
        rig.root.result = RootResult.Output(listOf("error"), 1)
        rig.functions.fanMode.set(5)
        runCurrent()
        assertEquals(listOf("fan_mode"), rig.failures)
        assertEquals(5, rig.functions.fanMode.state.value)
    }

    @Test
    fun aReadThatDiffersFromTheAskedValueIsAFailure() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "4")
        rig.root.apply = false
        rig.functions.fanMode.set(5)
        runCurrent()
        assertEquals(listOf("fan_mode"), rig.failures)
        assertEquals(4, rig.functions.fanMode.state.value)
    }

    @Test
    fun aValueThatTheFirmwareChangesAfterTheWriteIsAFailure() = runTest {
        val rig = rig()
        rig.vendor.put("performance_mode", "0")
        rig.root.output = listOf("2")
        rig.functions.performanceMode.set(1)
        runCurrent()
        assertEquals(listOf("performance_mode"), rig.failures)
    }

    @Test
    fun thePerformanceOutputMustEqualTheAskedNumber() = runTest {
        val rig = rig()
        rig.vendor.put("performance_mode", "0")
        rig.root.output = listOf("1")
        rig.functions.performanceMode.set(1)
        runCurrent()
        assertEquals(emptyList(), rig.failures)
        assertEquals(1, rig.functions.performanceMode.state.value)
        rig.root.output = listOf("0")
        rig.functions.performanceMode.set(2)
        runCurrent()
        assertEquals(listOf("performance_mode"), rig.failures)
        rig.root.output = emptyList()
        rig.functions.performanceMode.set(0)
        runCurrent()
        assertEquals(listOf("performance_mode", "performance_mode"), rig.failures)
    }

    @Test
    fun aNewValueReplacesTheValueThatWaits() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "1")
        val gate = CompletableDeferred<Unit>()
        rig.root.gate = gate
        rig.functions.fanMode.set(4)
        runCurrent()
        rig.functions.fanMode.set(5)
        rig.functions.fanMode.set(6)
        assertEquals(6, rig.functions.fanMode.pending)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("settings put system fan_mode 4", "settings put system fan_mode 6"), rig.root.commands)
        assertEquals(6, rig.functions.fanMode.state.value)
        assertNull(rig.functions.fanMode.pending)
    }

    @Test
    fun aStepStartsFromTheValueThatWaits() = runTest {
        val rig = rig()
        rig.vendor.put("screen_brightness", "128")
        rig.functions.start()
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        rig.root.gate = gate
        rig.functions.screenBrightness.step(1)
        runCurrent()
        rig.functions.screenBrightness.step(1)
        gate.complete(Unit)
        runCurrent()
        val values = DeviceFunctionTable.ScreenBrightness.values
        assertEquals(
            listOf(values[11], values[12]).map { "settings put system screen_brightness $it" },
            rig.root.commands,
        )
    }

    @Test
    fun aStepFromTheStateMovesOnePlaceAndStopsAtTheEnds() = runTest {
        val rig = rig()
        rig.vendor.put("trigger_input_mode", "1")
        rig.vendor.put("fan_mode", "4")
        rig.functions.start()
        runCurrent()
        rig.functions.triggerMode.step(1)
        runCurrent()
        rig.functions.triggerMode.step(1)
        runCurrent()
        assertEquals(listOf("settings put system trigger_input_mode 2"), rig.root.commands)
        assertEquals(2, rig.functions.triggerMode.state.value)
        rig.functions.fanMode.step(-1)
        runCurrent()
        rig.functions.fanMode.step(-1)
        runCurrent()
        assertEquals(listOf("settings put system fan_mode 1", "settings put system fan_mode 0"), rig.root.commands.drop(1))
        rig.functions.fanMode.step(-1)
        runCurrent()
        assertEquals(3, rig.root.commands.size)
    }

    @Test
    fun aStepFromAValueOutsideTheTableSelectsTheFirstValue() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "7")
        rig.functions.start()
        runCurrent()
        rig.functions.fanMode.step(1)
        runCurrent()
        assertEquals(listOf("settings put system fan_mode 0"), rig.root.commands)
    }

    @Test
    fun aStepOnAValueThatTheHubCannotReadWritesNothing() = runTest {
        val rig = rig()
        rig.functions.start()
        runCurrent()
        assertNull(rig.functions.performanceMode.state.value)
        rig.functions.performanceMode.step(1)
        runCurrent()
        rig.functions.performanceMode.step(-1)
        runCurrent()
        assertEquals(emptyList(), rig.root.commands)
        assertNull(rig.functions.performanceMode.pending)
    }

    @Test
    fun aWriteThatWaitsRunsAfterTheSurfaceCloses() = runTest {
        val rig = rig()
        rig.vendor.put("fan_mode", "1")
        rig.functions.start()
        val gate = CompletableDeferred<Unit>()
        rig.root.gate = gate
        rig.functions.fanMode.set(4)
        runCurrent()
        rig.functions.fanMode.set(5)
        rig.functions.stop()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(4, 5).map { "settings put system fan_mode $it" }, rig.root.commands)
        assertEquals(5, rig.functions.fanMode.state.value)
    }

    @Test
    fun aValueOutsideTheTableIsRefusedBeforeTheHelper() = runTest {
        val rig = rig()
        val failure = runCatching { rig.functions.screenBrightness.set(0) }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class, failure!!::class)
        assertEquals(emptyList(), rig.root.commands)
    }

    @Test
    fun theWriteHasATimeLimitOfFiveSeconds() = runTest {
        val rig = rig()
        var limit: Duration? = null
        val functions = DeviceFunctions({ _, d -> limit = d; RootResult.Output(emptyList(), 0) }, rig.vendor, { 120f }, backgroundScope)
        functions.fanMode.set(5)
        runCurrent()
        assertEquals(5.seconds, limit)
    }

    @Test
    fun theBrightnessReadOfZeroShowsPlaceZero() = runTest {
        val rig = rig()
        rig.vendor.put("screen_brightness", "0")
        rig.functions.start()
        runCurrent()
        val state = rig.functions.screenBrightness.state.value!!
        assertEquals(0, DeviceFunctionTable.ScreenBrightness.indexOf(state))
    }
}
