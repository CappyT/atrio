package sh.cappyt.atrio.device

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.root.RootShell

/**
 * Writes real Device Functions through the Root Helper. It runs only with `-e deviceWrite 1`. Each test reads
 * the start value first and sets it again in a `finally` block: `settings delete` for a setting that was not set.
 * The performance mode is not part of this class.
 */
class DeviceFunctionsDeviceTest {
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    private val shell = RootShell()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val vendor = VendorSettings(resolver)
    private val functions = DeviceFunctions(shell::run, vendor, { 120f }, scope)

    @After
    fun close() {
        scope.cancel()
    }

    private fun requireWrite() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("deviceWrite") == "1")
    }

    private fun root(command: String): String {
        val result = runBlocking { shell.run(command, 5.seconds) }
        check(result is RootResult.Output && result.exitCode == 0) { "helper failed for '$command': $result" }
        return result.lines.joinToString(" ")
    }

    private fun restore(key: String, first: String?) {
        if (first == null) root("settings delete system $key") else root("settings put system $key $first")
        assertEquals("restore of $key", first ?: "null", root("settings get system $key"))
    }

    @Test
    fun fanModeChangesThroughTheHelper() {
        requireWrite()
        val first = vendor.read("fan_mode")
        val firstMode = functions.fanMode.function.read(vendor::read)
        val other = if (firstMode == 1) 4 else 1
        try {
            val result = runBlocking { functions.fanMode.write(other) }
            val get = root("settings get system fan_mode")
            Log.i("AtrioFunctions", "fan_mode first=$first asked=$other result=$result get=$get state=${functions.fanMode.state.value}")
            assertEquals(WriteResult.Done, result)
            assertEquals(other.toString(), get)
            assertEquals(other, functions.fanMode.state.value)
        } finally {
            restore("fan_mode", first)
        }
    }

    @Test
    fun chargeLimitChangesThroughTheHelper() {
        requireWrite()
        val first = vendor.read("percent_80_charge_limit")
        val firstValue = functions.chargeLimit.function.read(vendor::read)
        val other = firstValue != true
        try {
            val result = runBlocking { functions.chargeLimit.write(other) }
            val get = root("settings get system percent_80_charge_limit")
            Log.i("AtrioFunctions", "charge_limit first=$first asked=$other result=$result get=$get state=${functions.chargeLimit.state.value}")
            assertEquals(WriteResult.Done, result)
            assertEquals(if (other) "1" else "0", get)
            assertEquals(other, functions.chargeLimit.state.value)
        } finally {
            restore("percent_80_charge_limit", first)
        }
    }
}
