package sh.cappyt.atrio.icons

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.apps.cleanStore
import sh.cappyt.atrio.store.HubState

class OwnerImagesReviewDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "owner-images-review").also { it.deleteRecursively(); it.mkdirs() }
    private var changes = 0
    private val images = OwnerImages(context.resources, dir) { changes++ }
    private val app = "com.review/com.review.Main"

    @After
    fun wipe() {
        dir.deleteRecursively()
    }

    private fun png(width: Int, height: Int, colour: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(colour) }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun glyph(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawCircle(width / 2f, height / 2f, minOf(width, height) / 3f, android.graphics.Paint().apply { color = Color.WHITE })
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    @Test
    fun largeImageIsStoredAtTheLimit() {
        assertTrue(images.set(app) { ByteArrayInputStream(glyph(3000, 1000)) })
        val stored = File(dir, "icons/${ownerImageName(app)}")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(stored.path, bounds)
        assertEquals(512, bounds.outWidth)
        assertEquals(170, bounds.outHeight)
        assertNotNull(images.mask(app))
        assertEquals(1, changes)
        assertFalse(File(dir, "icons/${stored.name}.tmp").exists())
    }

    @Test
    fun fileThatIsNotAnImageIsRefusedAndKeepsTheOldImage() {
        assertTrue(images.set(app) { ByteArrayInputStream(glyph(64, 64)) })
        assertFalse(images.set(app) { ByteArrayInputStream("%PDF-1.4 not an image".toByteArray()) })
        assertFalse(images.set(app) { ByteArrayInputStream(ByteArray(0)) })
        assertNotNull(images.mask(app))
        assertEquals(1, changes)
    }

    @Test
    fun removeDeletesTheImageOnce() {
        assertTrue(images.set(app) { ByteArrayInputStream(glyph(64, 64)) })
        assertTrue(images.remove(app))
        assertFalse(images.remove(app))
        assertNull(images.mask(app))
    }

    // The settings page shows "This image cannot be used" only when set returns false.
    @Test
    fun transparentImageIsRefusedAndStoresNothing() {
        assertFalse(images.set(app) { ByteArrayInputStream(png(256, 256, Color.TRANSPARENT)) })
        assertFalse(File(dir, "icons/${ownerImageName(app)}").exists())
        assertEquals(0, changes)
    }

    @Test
    fun transparentImageKeepsTheOldImage() {
        assertTrue(images.set(app) { ByteArrayInputStream(glyph(64, 64)) })
        assertFalse(images.set(app) { ByteArrayInputStream(png(256, 256, Color.TRANSPARENT)) })
        assertNotNull(images.mask(app))
        assertEquals(1, changes)
    }

    @Test
    fun moveGivesTheImageToTheNewComponent() {
        val old = "com.review/com.review.Old"
        val new = "com.review/com.review.New"
        assertTrue(images.set(old) { ByteArrayInputStream(glyph(64, 64)) })
        assertTrue(images.move(old, new))
        assertNull(images.mask(old))
        assertNotNull(images.mask(new))
        assertEquals(2, changes)
    }

    @Test
    fun moveReplacesTheImageOfTheNewComponent() {
        val old = "com.review/com.review.Old"
        val new = "com.review/com.review.New"
        assertTrue(images.set(old) { ByteArrayInputStream(glyph(64, 32)) })
        assertTrue(images.set(new) { ByteArrayInputStream(glyph(32, 64)) })
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(File(dir, "icons/${ownerImageName(old)}").path, bounds)
        assertTrue(images.move(old, new))
        val after = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(File(dir, "icons/${ownerImageName(new)}").path, after)
        assertEquals(bounds.outWidth to bounds.outHeight, after.outWidth to after.outHeight)
        assertFalse(File(dir, "icons/${ownerImageName(old)}").exists())
    }

    @Test
    fun moveOfAComponentWithNoImageOrToItselfChangesNothing() {
        assertFalse(images.move("com.review/com.review.None", "com.review/com.review.New"))
        assertTrue(images.set(app) { ByteArrayInputStream(glyph(64, 64)) })
        assertFalse(images.move(app, app))
        assertNotNull(images.mask(app))
        assertEquals(1, changes)
    }

    // The store moves a pinned app to its renamed launch activity. The Hub gives each rename that `Apps` reports
    // to `OwnerImages.move`, so the image follows.
    @Test
    fun ownerImageFollowsARenamedLaunchActivity() {
        val old = "com.review/com.review.Old"
        val new = "com.review/com.review.New"
        assertTrue(images.set(old) { ByteArrayInputStream(glyph(64, 64)) })
        val before = HubState(pinned = listOf(old))
        val renames = before.launchRenames(setOf(new))
        assertEquals(mapOf(old to new), renames)
        renames.forEach { (from, to) -> images.move(from, to) }
        assertEquals(listOf(new), cleanStore(before, listOf(AppEntry(new, "Review"))).pinned)
        assertNotNull(images.mask(new))
        assertNull(images.mask(old))
    }

    @Test
    fun oddDrawablesGiveAMaskOrNothingAndNeverThrow() {
        val tiny = BitmapDrawable(context.resources, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) })
        assertNotNull(silhouetteMask(tiny))
        val huge = BitmapDrawable(context.resources, Bitmap.createBitmap(4096, 4096, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) })
        assertNotNull(silhouetteMask(huge))
        val tall = BitmapDrawable(context.resources, Bitmap.createBitmap(10, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) })
        assertNotNull(silhouetteMask(tall))
        assertNull(silhouetteMask(ColorDrawable(Color.TRANSPARENT)))
        assertNotNull(silhouetteMask(ColorDrawable(Color.BLUE)))
        assertNotNull(silhouetteMask(GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.GREEN) }))
        assertNull(silhouetteMask(AnimationDrawable()))
        val animated = AnimationDrawable().apply { addFrame(tiny, 100); addFrame(ColorDrawable(Color.TRANSPARENT), 100) }
        assertNotNull(silhouetteMask(animated))
    }
}
