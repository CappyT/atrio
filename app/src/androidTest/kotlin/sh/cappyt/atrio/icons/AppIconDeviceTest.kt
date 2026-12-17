package sh.cappyt.atrio.icons

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppIconDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val packageManager = instrumentation.targetContext.packageManager

    private fun launchComponent(packageName: String): String {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        assertNotNull("$packageName is not installed", intent)
        return intent!!.component!!.flattenToString()
    }

    private fun assertShape(mask: ByteArray?, name: String) {
        assertNotNull("$name: no mask", mask)
        mask!!
        assertEquals(MASK_SIZE * MASK_SIZE, mask.size)
        val values = mask.map { it.toInt() and 0xFF }
        val covered = values.count { it >= 128 }
        Log.i("AppIconDeviceTest", "$name: covered=$covered of ${values.size}")
        assertTrue("$name is empty", covered > 0)
        assertTrue("$name is full", covered < values.size)
    }

    private fun save(mask: ByteArray, name: String) {
        val pixels = IntArray(mask.size) { 0xFF shl 24 or ((mask[it].toInt() and 0xFF) * 0x010101) }
        save(Bitmap.createBitmap(pixels, MASK_SIZE, MASK_SIZE, Bitmap.Config.ARGB_8888), name)
    }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = instrumentation.targetContext.filesDir.resolve("checks").also(File::mkdirs)
        val file = File(dir, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i("AppIconDeviceTest", "saved ${file.absolutePath}")
    }

    private fun checkNoMonochromeApp(packageName: String, name: String) {
        val component = launchComponent(packageName)
        assertNull("$packageName ships a monochrome layer", monochromeMask(packageManager, component))
        val icon = packageManager.getActivityIcon(ComponentName.unflattenFromString(component)!!)
        val colour = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 256, 256)
        icon.draw(Canvas(colour))
        val input = silhouetteInput(icon)
        save(Bitmap.createBitmap(input, RULE_SIZE, RULE_SIZE, Bitmap.Config.ARGB_8888), "6.3-$name-input")
        val reading = readSilhouette(input, RULE_SIZE, RULE_SIZE)
        val share = reading.far?.let { it * 100.0 / reading.shapeSize }
        Log.i(
            "AppIconDeviceTest",
            "$name: glyphOnPlate=${reading.glyphOnPlate} far=${share?.let { "%.1f".format(it) }}% threshold=${reading.threshold} shape=${reading.shapeSize}",
        )
        val mask = silhouetteMask(packageManager, component)
        assertShape(mask, "$name silhouette")
        assertTrue("$name: the mask differs from the rule", mask!!.contentEquals(glyphMask(reading.mask, RULE_SIZE, RULE_SIZE)))
        save(colour, "6.3-$name-icon")
        save(mask, "6.3-$name-mask")
    }

    @Test
    fun punktfunkGivesItsMonochromeLayer() {
        val component = launchComponent("io.unom.punktfunk")
        val mask = monochromeMask(packageManager, component)
        assertShape(mask, "punktfunk monochrome")
        save(mask!!, "6.1-punktfunk")
    }

    @Test
    fun esDeHasNoMonochromeLayerAndGivesASilhouette() {
        val component = launchComponent("org.es_de.frontend")
        assertNull(monochromeMask(packageManager, component))
        val mask = silhouetteMask(packageManager, component)
        assertShape(mask, "es-de silhouette")
        save(mask!!, "6.1-esde")
    }

    @Test
    fun esDeSilhouetteFiles() = checkNoMonochromeApp("org.es_de.frontend", "esde")

    @Test
    fun retroArchSilhouetteFiles() = checkNoMonochromeApp("com.retroarch.aarch64", "retroarch")

    @Test
    fun ppssppSilhouetteFiles() = checkNoMonochromeApp("org.ppsspp.ppsspp", "ppsspp")

    @Test
    fun flycastSilhouetteFiles() = checkNoMonochromeApp("com.flycast.emulator", "flycast")

    @Test
    fun settingsSilhouetteFiles() = checkNoMonochromeApp("com.android.settings", "settings")

    @Test
    fun filesSilhouetteFiles() = checkNoMonochromeApp("com.android.documentsui", "files")

    @Test
    fun gallerySilhouetteFiles() = checkNoMonochromeApp("com.android.gallery3d", "gallery")

    @Test
    fun unknownComponentGivesNoMask() {
        assertNull(monochromeMask(packageManager, "com.gone/com.gone.Main"))
        assertNull(silhouetteMask(packageManager, "com.gone/com.gone.Main"))
    }

    @Test
    fun cacheKeepsMasksUntilCleared() {
        val cache = IconCache()
        var calls = 0
        val compute = { calls++; ByteArray(1) }
        cache.getOrPut("a/b", IconSource.Silhouette, compute)
        cache.getOrPut("a/b", IconSource.Silhouette, compute)
        cache.getOrPut("a/b", IconSource.Monochrome, compute)
        assertEquals(2, calls)
        cache.clear()
        cache.getOrPut("a/b", IconSource.Silhouette, compute)
        assertEquals(3, calls)
    }
}
