package sh.cappyt.atrio.icons

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

class GlyphBoxDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val packageManager = context.packageManager
    private val lawnicons = "app.lawnchair.lawnicons"
    private val report = StringBuilder()

    private class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = right - left
        val height get() = bottom - top
        override fun toString() = "${width}x$height at ($left,$top) in 0..${right}x$bottom"
    }

    private fun box(mask: ByteArray, side: Int): Box {
        var left = side
        var top = side
        var right = 0
        var bottom = 0
        for (i in mask.indices) if (mask[i].toInt() and 0xFF >= 128) {
            left = minOf(left, i % side)
            right = maxOf(right, i % side + 1)
            top = minOf(top, i / side)
            bottom = maxOf(bottom, i / side + 1)
        }
        return Box(left, top, right, bottom)
    }

    private fun launchComponent(packageName: String): String {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        assertNotNull("$packageName is not installed", intent)
        return intent!!.component!!.flattenToString()
    }

    private fun save(mask: ByteArray, name: String) {
        val pixels = IntArray(mask.size) { 0xFF shl 24 or ((mask[it].toInt() and 0xFF) * 0x010101) }
        val bitmap = Bitmap.createBitmap(pixels, MASK_SIZE, MASK_SIZE, Bitmap.Config.ARGB_8888)
        val dir = context.filesDir.resolve("checks").also(File::mkdirs)
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The mask at [RULE_SIZE] that the rule gave before the glyph box rule scaled it. */
    private fun ruleMask(component: String, source: IconSource): ByteArray? {
        val icon = packageManager.getActivityIcon(ComponentName.unflattenFromString(component)!!)
        return when (source) {
            IconSource.Monochrome -> {
                val pixels = render((icon as AdaptiveIconDrawable).monochrome!!, cropped = true)
                ByteArray(pixels.size) { (pixels[it] ushr 24).toByte() }
            }
            IconSource.Silhouette -> silhouetteMask(silhouetteInput(icon), RULE_SIZE, RULE_SIZE)
            IconSource.Pack -> {
                val resources = packageManager.getResourcesForApplication(lawnicons)
                val name = loadAppFilter(resources, lawnicons)!![normalizeComponent(component)!!] ?: return null
                val drawable = resources.getDrawable(resources.getIdentifier(name, "drawable", lawnicons), null)
                silhouetteMask(silhouetteInput(drawable), RULE_SIZE, RULE_SIZE)
            }
            IconSource.Owner -> null
        }
    }

    private fun check(name: String, packageName: String, expected: IconSource?) {
        val installed = packageManager.getLaunchIntentForPackage(packageName) != null
        assumeTrue("$packageName is not installed", installed)
        val component = launchComponent(packageName)
        val resolver = IconResolver(DeviceIconSources(context, OwnerImages(context.resources, context.filesDir)))
        val icon = resolver.resolve(component, lawnicons)
        assertNotNull("$name: no mask", icon)
        icon!!
        if (expected != null) assertEquals("$name: source", expected, icon.source)
        assertEquals(MASK_SIZE * MASK_SIZE, icon.mask.size)
        save(icon.mask, "6.4-$name")

        val before = ruleMask(component, icon.source)?.let { box(it, RULE_SIZE) }
        val after = box(icon.mask, MASK_SIZE)
        report.append("$name source=${icon.source} before=${before?.let { "${it.width}x${it.height} of $RULE_SIZE" }} after=$after\n")
        val longer = maxOf(after.width, after.height)
        assertTrue("$name: longer side $longer is not 80 % of $MASK_SIZE", abs(longer - 0.8 * MASK_SIZE) <= 0.03 * MASK_SIZE)
        assertTrue("$name: not centred horizontally: $after", abs(after.left + after.right - MASK_SIZE) <= 4)
        assertTrue("$name: not centred vertically: $after", abs(after.top + after.bottom - MASK_SIZE) <= 4)
    }

    private fun finish() {
        val dir = context.filesDir.resolve("checks").also(File::mkdirs)
        File(dir, "6.4-report-${System.nanoTime()}.txt").writeText(report.toString())
    }

    @Test
    fun maskFilesOfThePackApps() {
        assumeTrue("$lawnicons is not installed", installedIconPacks(packageManager).any { it.packageName == lawnicons })
        check("retroarch", "com.retroarch.aarch64", IconSource.Pack)
        check("ppsspp", "org.ppsspp.ppsspp", IconSource.Pack)
        check("settings", "com.android.settings", IconSource.Pack)
        check("files", "com.android.documentsui", IconSource.Pack)
        check("gallery", "com.android.gallery3d", IconSource.Pack)
        finish()
    }

    @Test
    fun maskFilesOfTheOtherApps() {
        assumeTrue("$lawnicons is not installed", installedIconPacks(packageManager).any { it.packageName == lawnicons })
        check("esde", "org.es_de.frontend", null)
        check("punktfunk", "io.unom.punktfunk", null)
        check("dolphin", "org.dolphinemu.dolphinemu", null)
        check("flycast", "com.flycast.emulator", null)
        finish()
    }

    @Test
    fun ownerImageWithASmallGlyphGetsTheSameSize() {
        val component = launchComponent("org.es_de.frontend")
        val owner = OwnerImages(context.resources, context.filesDir)
        try {
            val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawRect(180f, 130f, 220f, 170f, Paint().apply { color = Color.WHITE })
            val png = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            assertTrue(owner.set(component) { ByteArrayInputStream(png) })
            val mask = owner.mask(component)
            assumeNotNull(mask)
            val after = box(mask!!, MASK_SIZE)
            assertTrue("owner: $after", abs(maxOf(after.width, after.height) - 0.8 * MASK_SIZE) <= 0.03 * MASK_SIZE)
            save(mask, "6.4-owner")
        } finally {
            owner.remove(component)
        }
    }
}
