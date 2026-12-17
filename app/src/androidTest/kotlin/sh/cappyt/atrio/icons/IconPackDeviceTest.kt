package sh.cappyt.atrio.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class IconPackDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val packageManager = context.packageManager
    private val lawnicons = "app.lawnchair.lawnicons"
    private lateinit var resolver: IconResolver
    private lateinit var owner: OwnerImages

    @Before
    fun setUp() {
        owner = OwnerImages(context.resources, context.filesDir) { resolver.invalidate() }
        resolver = IconResolver(DeviceIconSources(context, owner))
        File(context.filesDir, "icons").deleteRecursively()
    }

    @After
    fun tearDown() {
        File(context.filesDir, "icons").deleteRecursively()
    }

    private fun launchComponent(packageName: String): String? =
        packageManager.getLaunchIntentForPackage(packageName)?.component?.flattenToString()

    private fun image(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.BLACK)
            drawCircle(width / 2f, height / 2f, height / 4f, Paint().apply { color = Color.WHITE })
        }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    @Test
    fun packListCallWorksWithAnyNumberOfPacks() {
        val packs = installedIconPacks(packageManager)
        assertEquals(packs.map { it.packageName }.distinct().size, packs.size)
        packs.forEach { assertTrue(it.label.isNotEmpty()) }
    }

    @Test
    fun ownerImageGivesItsMaskAndIsOnDiskUnderTheNameRule() {
        val component = launchComponent("org.es_de.frontend")
        assumeNotNull(component)
        component!!
        val png = image(1000, 600)
        assertTrue(owner.set(component) { ByteArrayInputStream(png) })

        val file = File(context.filesDir, "icons/${ownerImageName(component)}")
        assertTrue("${file.path} is missing", file.isFile)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        assertEquals(512, maxOf(bounds.outWidth, bounds.outHeight))

        val icon = resolver.resolve(component, null)
        assertNotNull(icon)
        assertEquals(IconSource.Owner, icon!!.source)
        assertEquals(MASK_SIZE * MASK_SIZE, icon.mask.size)
        assertTrue(icon.mask.any { it.toInt() and 0xFF >= 128 })
    }

    @Test
    fun afterRemovalOfTheOwnerImageTheNextSourceApplies() {
        val component = launchComponent("org.es_de.frontend")
        assumeNotNull(component)
        component!!
        assertEquals(IconSource.Silhouette, resolver.resolve(component, null)!!.source)
        assertTrue(owner.set(component) { ByteArrayInputStream(image(300, 300)) })
        assertEquals(IconSource.Owner, resolver.resolve(component, null)!!.source)
        assertTrue(owner.remove(component))
        assertFalse(File(context.filesDir, "icons/${ownerImageName(component)}").exists())
        assertEquals(IconSource.Silhouette, resolver.resolve(component, null)!!.source)
        assertFalse(owner.remove(component))
    }

    @Test
    fun undecodableOwnerImageIsRefusedAndKeepsTheOldOne() {
        val component = launchComponent("org.es_de.frontend")
        assumeNotNull(component)
        component!!
        assertTrue(owner.set(component) { ByteArrayInputStream(image(64, 64)) })
        assertFalse(owner.set(component) { ByteArrayInputStream(byteArrayOf(1, 2, 3)) })
        assertEquals(IconSource.Owner, resolver.resolve(component, null)!!.source)
    }

    @Test
    fun resolverGivesTheMonochromeSourceForPunktfunkAndTheSilhouetteForEsDe() {
        val punktfunk = launchComponent("io.unom.punktfunk")
        val esDe = launchComponent("org.es_de.frontend")
        assumeNotNull(punktfunk, esDe)
        assertEquals(IconSource.Monochrome, resolver.resolve(punktfunk!!, null)!!.source)
        assertEquals(IconSource.Silhouette, resolver.resolve(esDe!!, null)!!.source)
    }

    @Test
    fun selectedPackThatIsNotInstalledIsIgnored() {
        val esDe = launchComponent("org.es_de.frontend")
        assumeNotNull(esDe)
        assertEquals(null, resolver.activePack("pack.that.is.not.installed"))
        assertEquals(IconSource.Silhouette, resolver.resolve(esDe!!, "pack.that.is.not.installed")!!.source)
    }

    @Test
    fun lawniconsGivesTheMaskOfPpsspp() {
        val installed = installedIconPacks(packageManager).any { it.packageName == lawnicons }
        assumeTrue("$lawnicons is not installed", installed)
        val ppsspp = launchComponent("org.ppsspp.ppsspp")
        assumeNotNull(ppsspp)
        val icon = resolver.resolve(ppsspp!!, lawnicons)
        assertNotNull(icon)
        assertEquals(IconSource.Pack, icon!!.source)
        assertEquals(MASK_SIZE * MASK_SIZE, icon.mask.size)
        assertTrue(icon.mask.any { it.toInt() and 0xFF >= 128 })
    }
}
