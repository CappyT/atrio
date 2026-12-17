package sh.cappyt.atrio.backdrop

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** The colours that the system reports for its wallpaper. [brightest] is the one with the highest luminance. */
data class SystemColors(val primary: Color, val secondary: Color?, val brightest: Color)

/** The colours of the system wallpaper, now and after each change. The value is null when the system reports none. */
fun wallpaperColors(context: Context): Flow<SystemColors?> = callbackFlow {
    val manager = WallpaperManager.getInstance(context)
    val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) trySend(colors?.toSystemColors())
    }
    manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
    send(manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.toSystemColors())
    awaitClose { manager.removeOnColorsChangedListener(listener) }
}.conflate().distinctUntilChanged()

private fun WallpaperColors.toSystemColors(): SystemColors {
    val primary = Color(primaryColor.toArgb())
    val secondary = secondaryColor?.let { Color(it.toArgb()) }
    val tertiary = tertiaryColor?.let { Color(it.toArgb()) }
    return SystemColors(primary, secondary, listOfNotNull(primary, secondary, tertiary).maxBy(::luminance))
}
