package sh.cappyt.atrio.icons

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** The longest side of a stored owner image, in pixels. */
const val OWNER_IMAGE_LIMIT = 512

/** The file name of the owner image of an app: the first 16 hex digits of the SHA-256 of its component. */
fun ownerImageName(component: String): String =
    MessageDigest.getInstance("SHA-256").digest(component.toByteArray())
        .take(8).joinToString("") { "%02x".format(it) } + ".png"

/** The size of an image after it is scaled down so that its longer side is at most [limit]. */
fun scaledSize(width: Int, height: Int, limit: Int = OWNER_IMAGE_LIMIT): Pair<Int, Int> {
    val longer = maxOf(width, height)
    if (longer <= limit) return width to height
    return maxOf(1, (width.toLong() * limit / longer).toInt()) to maxOf(1, (height.toLong() * limit / longer).toInt())
}

/**
 * The images that the owner picked, in `<filesDir>/icons`. A file is the record of its app.
 * [onChange] runs after a file is written or deleted.
 */
class OwnerImages(
    private val resources: Resources,
    filesDir: File,
    private val onChange: () -> Unit = {},
) {
    private val dir = File(filesDir, "icons")

    private fun file(component: String) = File(dir, ownerImageName(component))

    /**
     * Stores the image from [open] for [component]. Returns false, and keeps the old image, when it does not decode
     * or gives no mask, such as a fully transparent image.
     */
    fun set(component: String, open: () -> InputStream): Boolean {
        val bitmap = decode(open) ?: return false
        if (silhouetteMask(BitmapDrawable(resources, bitmap)) == null) {
            bitmap.recycle()
            return false
        }
        val target = file(component)
        val temp = File(dir, "${target.name}.tmp")
        val written = try {
            dir.mkdirs()
            temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } && temp.renameTo(target)
        } catch (_: IOException) {
            false
        } finally {
            bitmap.recycle()
        }
        if (!written) temp.delete() else onChange()
        return written
    }

    /** Gives the image of [from] to [to], and replaces the image of [to]. Returns false when [from] has none. */
    fun move(from: String, to: String): Boolean {
        if (from == to) return false
        val source = file(from)
        if (!source.isFile) return false
        val moved = try {
            Files.move(source.toPath(), file(to).toPath(), StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (_: IOException) {
            false
        }
        if (moved) onChange()
        return moved
    }

    /** Deletes the image of [component]. Returns false when there was none. */
    fun remove(component: String): Boolean {
        val removed = file(component).delete()
        if (removed) onChange()
        return removed
    }

    /** The mask of the image of [component], or null when there is none or it does not decode. */
    fun mask(component: String): ByteArray? {
        val target = file(component)
        if (!target.isFile) return null
        val bitmap = BitmapFactory.decodeFile(target.path) ?: return null
        return try {
            silhouetteMask(BitmapDrawable(resources, bitmap))
        } finally {
            bitmap.recycle()
        }
    }

    private fun decode(open: () -> InputStream): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val (width, height) = scaledSize(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = open().use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        if (decoded.width == width && decoded.height == height) return decoded
        return Bitmap.createScaledBitmap(decoded, width, height, true).also { if (it !== decoded) decoded.recycle() }
    }
}
