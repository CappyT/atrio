package sh.cappyt.atrio.schemes

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import sh.cappyt.atrio.BuiltInSchemes

/** Reads the schemes from the APK of Game Assistant on the device. Run it also while that app is disabled. */
@RunWith(AndroidJUnit4::class)
class BuiltInSchemesDeviceTest {
    @Test
    fun theSchemesOfAGameComeFromTheVendorApk() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val started = System.nanoTime()
        val schemes = BuiltInSchemes.open(context).forPackage("com.ngame.allstar.eu")
        Log.i("AtrioBuiltIn", "ms=${(System.nanoTime() - started) / 1_000_000} titles=${schemes.map { it.title }}")
        assertTrue(schemes.isNotEmpty())
        assertTrue(schemes.all { it.scheme.elements.isNotEmpty() })
        assertEquals(emptyList<BuiltInScheme>(), BuiltInSchemes.open(context).forPackage(context.packageName))
    }
}
