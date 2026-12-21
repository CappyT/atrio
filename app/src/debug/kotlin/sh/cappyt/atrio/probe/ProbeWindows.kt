package sh.cappyt.atrio.probe

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager

/**
 * Windows of type `TYPE_ACCESSIBILITY_OVERLAY` that the probe service adds. `overlay` covers the screen and takes the
 * focus. `bar` is small, takes no focus and no touch. The window titles are `AtrioProbeOverlay` and `AtrioProbeBar`: a
 * script reads them in `mCurrentFocus`. [context] is the service, which holds the window token.
 */
internal class ProbeWindows(private val context: Context) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val views = LinkedHashMap<String, ProbeView>()

    fun add(kind: String) {
        remove(kind)
        val overlay = kind == OVERLAY
        val view = if (overlay) {
            ProbeView(context, kind, "ATRIO PROBE OVERLAY", 0xAA102060.toInt())
        } else {
            ProbeView(context, kind, "BAR", 0xCC206010.toInt())
        }
        val params = if (overlay) {
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            )
        } else {
            WindowManager.LayoutParams(
                BAR_WIDTH,
                BAR_HEIGHT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.START }
        }
        params.title = if (overlay) "AtrioProbeOverlay" else "AtrioProbeBar"
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        params.setFitInsetsTypes(0)
        manager.addView(view, params)
        views[kind] = view
        ProbeLog.event(kind, "added")
        if (overlay) view.post { view.hideBars() }
    }

    fun remove(kind: String) {
        val view = views.remove(kind) ?: return
        manager.removeView(view)
        ProbeLog.event(kind, "removed")
    }

    fun removeAll() = views.keys.toList().forEach(::remove)

    companion object {
        const val OVERLAY = "overlay"
        const val BAR = "bar"
        private const val BAR_WIDTH = 640
        private const val BAR_HEIGHT = 120
    }
}
