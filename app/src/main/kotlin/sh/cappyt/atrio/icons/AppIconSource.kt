package sh.cappyt.atrio.icons

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable

// An adaptive layer is 108 parts wide and the middle 72 are visible.
private const val LAYER_PARTS = 108
private const val VISIBLE_PARTS = 72

/** The alpha of the monochrome layer of the app icon, or null when the icon has none. */
fun monochromeMask(packageManager: PackageManager, component: String): ByteArray? {
    val layer = (icon(packageManager, component) as? AdaptiveIconDrawable)?.monochrome ?: return null
    val pixels = render(layer, cropped = true)
    return ByteArray(pixels.size) { (pixels[it] ushr 24).toByte() }
}

/** The silhouette mask of the colour icon, or null when the app or its icon is missing. */
fun silhouetteMask(packageManager: PackageManager, component: String): ByteArray? =
    icon(packageManager, component)?.let(::silhouetteMask)

/** The silhouette mask of a drawable. An adaptive icon counts as its foreground layer. */
fun silhouetteMask(drawable: Drawable): ByteArray = silhouetteMask(silhouetteInput(drawable), MASK_SIZE, MASK_SIZE)

/** The pixels that the silhouette rule reads for [drawable]. */
internal fun silhouetteInput(drawable: Drawable): IntArray {
    val layer = (drawable as? AdaptiveIconDrawable)?.foreground
    return render(layer ?: drawable, cropped = layer != null)
}

private fun icon(packageManager: PackageManager, component: String): Drawable? = try {
    packageManager.getActivityIcon(ComponentName(component.substringBefore('/'), component.substringAfter('/')))
} catch (_: PackageManager.NameNotFoundException) {
    null
}

/**
 * Draws [drawable] into [MASK_SIZE] square pixels. A [cropped] layer shows only its middle 72 of 108 parts.
 * Any other drawable keeps its aspect ratio and sits in the middle.
 */
private fun render(drawable: Drawable, cropped: Boolean): IntArray {
    val bitmap = Bitmap.createBitmap(MASK_SIZE, MASK_SIZE, Bitmap.Config.ARGB_8888)
    if (cropped) {
        val margin = (MASK_SIZE * (LAYER_PARTS - VISIBLE_PARTS) / 2f / VISIBLE_PARTS).toInt()
        drawable.setBounds(-margin, -margin, MASK_SIZE + margin, MASK_SIZE + margin)
    } else {
        val (left, top, right, bottom) = fitInSquare(drawable.intrinsicWidth, drawable.intrinsicHeight, MASK_SIZE)
        drawable.setBounds(left, top, right, bottom)
    }
    drawable.draw(Canvas(bitmap))
    return IntArray(MASK_SIZE * MASK_SIZE).also { bitmap.getPixels(it, 0, MASK_SIZE, 0, 0, MASK_SIZE, MASK_SIZE) }
}
