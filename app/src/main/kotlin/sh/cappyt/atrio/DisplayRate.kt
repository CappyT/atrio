package sh.cappyt.atrio

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display

private const val LOW_RATE = 60f

/** The highest refresh rate of the display modes of the system. It is `120.00001` on the device. */
internal fun highestRefreshRate(context: Context): () -> Float {
    val displays = context.getSystemService(DisplayManager::class.java)
    return { displays.getDisplay(Display.DEFAULT_DISPLAY)?.supportedModes?.maxOfOrNull { it.refreshRate } ?: LOW_RATE }
}
