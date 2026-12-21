package sh.cappyt.atrio

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private const val SCREENSHOT_FOLDER = "Pictures/Screenshots"

/** The system takes a frame without a window that was just removed only after 16 ms or more (measured): 50 ms is the margin. */
internal const val WINDOWS_GONE_MILLIS = 50L

private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

internal fun screenshotName(at: LocalDateTime, packageName: String): String = "Screenshot_${stamp.format(at)}_$packageName.png"

/**
 * One screenshot: [hide] takes the windows of the service away, the capture waits until they are gone, and [show] brings them
 * back as soon as the capture is done, also when it fails or the caller is cancelled. [capture] gives null for a failure.
 * True when [save] kept the image.
 */
internal suspend fun <T : Any> screenshotRun(
    hide: () -> Unit,
    show: () -> Unit,
    capture: suspend () -> T?,
    save: suspend (T) -> Boolean,
): Boolean {
    hide()
    val image = try {
        delay(WINDOWS_GONE_MILLIS)
        capture()
    } finally {
        show()
    }
    return image != null && save(image)
}

/** Writes [bitmap] as a PNG item of `Pictures/Screenshots`. A failed write leaves no item. True when the item is complete. */
internal fun saveScreenshot(resolver: ContentResolver, bitmap: Bitmap, name: String): Boolean {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, SCREENSHOT_FOLDER)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: return false
    val written = try {
        resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
    } catch (e: java.io.IOException) {
        false
    }
    if (!written) {
        resolver.delete(uri, null, null)
        return false
    }
    resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    return true
}
