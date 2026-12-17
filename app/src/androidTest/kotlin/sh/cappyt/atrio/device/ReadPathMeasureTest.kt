package sh.cappyt.atrio.device

import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Measures which read path works from the app process, and logs each result with the tag [TAG].
 * Nothing here writes. [observerFiresOnChange] needs a change of `fan_mode` from outside, so it runs
 * only with the instrumentation argument `observerChange`, inside a script that holds the device lock.
 */
class ReadPathMeasureTest {
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver

    private fun log(message: String) {
        Log.i(TAG, message)
    }

    @Test
    fun settingsReads() {
        for (key in KEYS) {
            val asInt = try {
                "int=${Settings.System.getInt(resolver, key)}"
            } catch (e: Settings.SettingNotFoundException) {
                "int=not found"
            } catch (e: Throwable) {
                "int=threw ${e.javaClass.simpleName}"
            }
            val asString = try {
                "string=${Settings.System.getString(resolver, key)}"
            } catch (e: Throwable) {
                "string=threw ${e.javaClass.simpleName}"
            }
            log("settings $key $asInt $asString")
        }
    }

    @Test
    fun thermalReads() {
        val zones = File("/sys/class/thermal").listFiles { f -> f.name.startsWith("thermal_zone") }.orEmpty()
        log("thermal zones listed=${zones.size}")
        var typeOk = 0
        var tempOk = 0
        var cpuTempOk = 0
        val failures = sortedSetOf<String>()
        for (zone in zones) {
            val type = try {
                File(zone, "type").readText().trim().also { typeOk++ }
            } catch (e: Throwable) {
                failures += "type ${e.javaClass.simpleName}: ${e.message}"
                null
            }
            try {
                File(zone, "temp").readText()
                tempOk++
                if (type?.contains("cpu") == true) cpuTempOk++
            } catch (e: Throwable) {
                failures += "temp ${e.javaClass.simpleName}: ${e.message?.substringAfterLast(" (")}"
            }
        }
        log("thermal type readable=$typeOk temp readable=$tempOk cpu temp readable=$cpuTempOk")
        for (failure in failures) log("thermal failure $failure")
    }

    @Test
    fun observerFiresOnChange() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("observerChange"))
        val fired = CountDownLatch(1)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                log("observer fired uri=$uri")
                fired.countDown()
            }
        }
        resolver.registerContentObserver(Settings.System.getUriFor("fan_mode"), false, observer)
        try {
            log("READY")
            val seen = fired.await(10, TimeUnit.SECONDS)
            log("observer seen=$seen")
            assertTrue(seen)
        } finally {
            resolver.unregisterContentObserver(observer)
        }
    }

    private companion object {
        const val TAG = "AtrioReadPath"
        val KEYS = listOf("fan_mode", "performance_mode", "temp_abxy_layout_mode")
    }
}
