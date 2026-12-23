package sh.cappyt.atrio

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import sh.cappyt.atrio.design.Message
import sh.cappyt.atrio.design.ReadingsBar
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.overlay.OverlayScreen
import sh.cappyt.atrio.overlay.recordClock
import sh.cappyt.atrio.overlay.rememberBarTexts
import sh.cappyt.atrio.panel.DevicePanel

private val MessageTop = 16.dp
private val MessageMaxWidth = 380.dp

/**
 * The three windows of the service, all of type `TYPE_ACCESSIBILITY_OVERLAY`, each with one `ComposeView`.
 * [onOverlayGone] runs when the Overlay window is removed: the close animation and the focus hold are over.
 */
internal class OverlayWindows(
    private val service: AccessibilityService,
    private val host: OverlayHost,
    private val input: InputAdapter,
    private val onOverlayGone: () -> Unit,
) {
    private val manager = service.getSystemService(WindowManager::class.java)
    private val owner = ViewOwner()
    private val density = service.resources.displayMetrics.density
    private val overlaySlot = WindowSlot(manager::addView, ::removeFromManager, onOverlayGone)
    private val barSlot = WindowSlot(manager::addView, ::removeFromManager)
    private val messageSlot = WindowSlot(manager::addView, ::removeFromManager)
    private val landscapeSlot = WindowSlot(manager::addView, ::removeFromManager)
    private var messageText by mutableStateOf("")
    private val main = Handler(Looper.getMainLooper())
    private val holdEnded: Runnable = Runnable { hold.timerEnded() }
    private val hold: FocusHold = FocusHold({ main.postDelayed(holdEnded, it) }, { main.removeCallbacks(holdEnded) }, ::focusReleased)
    private var fadeEnded = false

    fun addOverlay() {
        hold.reset()
        val view = OverlayView(service, input, hold)
        view.attach()
        fadeEnded = false
        view.content.setContent {
            val readings by host.readings.collectAsState()
            val recorded by host.recordedMillis.collectAsState()
            OverlayScreen(
                state = host.state,
                appLabel = host.appLabel,
                readings = readings,
                recordedMillis = recorded,
                legendEntry = { action, text -> host.legendEntry(action, text) },
                onRun = host::tap,
                onClose = host::tapOutside,
                devicePanel = { inFocus, focusKey -> DevicePanel(host, inFocus, focusKey) },
                summary = host.summary,
                editor = host.editorView,
                onEditProfile = host::tapEditProfile,
                onEditorChange = host::tapEditor,
                onEditorConfirm = host::tapEditorConfirm,
                scheme = host.schemeLayer,
                onTouchScheme = host::tapTouchScheme,
                open = host.isOpen,
                onClosed = { if (overlaySlot.current === view) fadeEnded() },
            )
        }
        overlaySlot.replace(view, overlayParams())
        view.post { view.hideBars() }
    }

    /**
     * The app gets the touch at once. It gets the focus when the key that closed the Overlay is up, or after 300 ms.
     * The window stays until its close animation and that hold end.
     */
    fun fadeOverlay() {
        val view = overlaySlot.current ?: return
        addFlags(view, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        hold.closing()
    }

    fun removeOverlay() {
        hold.reset()
        overlaySlot.clear()
    }

    private fun fadeEnded() {
        fadeEnded = true
        if (!hold.holding) removeOverlay()
    }

    private fun focusReleased() {
        val view = overlaySlot.current ?: return
        if (fadeEnded) removeOverlay() else addFlags(view, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
    }

    private fun addFlags(view: View, flags: Int) {
        if (!view.isAttachedToWindow) return
        val params = view.layoutParams as WindowManager.LayoutParams
        params.flags = params.flags or flags
        manager.updateViewLayout(view, params)
    }

    fun addBar() {
        val view = wrapping {
            val readings by host.readings.collectAsState()
            val recorded by host.recordedMillis.collectAsState()
            ReadingsBar(rememberBarTexts(readings), recordTime = recorded?.let(::recordClock))
        }
        val params = passive(WindowManager.LayoutParams.WRAP_CONTENT, "AtrioBar").apply {
            gravity = Gravity.TOP or Gravity.START
            x = (Sizes.BarEdge.value * density).toInt()
            y = x
        }
        barSlot.replace(view, params)
    }

    fun removeBar() = barSlot.clear()

    /** Shows [text] in the message window, or removes the window for null. */
    fun showMessage(text: String?) {
        if (text == null) {
            messageSlot.clear()
            return
        }
        messageText = text
        if (messageSlot.current != null) return
        val view = wrapping { Message(messageText, Modifier.widthIn(max = MessageMaxWidth)) }
        val params = passive(WindowManager.LayoutParams.WRAP_CONTENT, "AtrioMessage").apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (MessageTop.value * density).toInt()
        }
        messageSlot.replace(view, params)
    }

    /** An empty window with an orientation of its own turns every app under it to landscape. */
    fun forceLandscape(on: Boolean) {
        if (!on) return landscapeSlot.clear()
        if (landscapeSlot.current != null) return
        val params = passive(0, "AtrioLandscape").apply { screenOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        landscapeSlot.replace(View(service), params)
    }

    fun removeAll() {
        removeOverlay()
        removeBar()
        forceLandscape(false)
        showMessage(null)
        owner.destroy()
    }

    /** The system drops the windows of a service that it unbinds, so the view may be gone already. */
    private fun removeFromManager(view: View) {
        try {
            manager.removeView(view)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun wrapping(content: @Composable () -> Unit): View {
        val root = WrapRoot(service, service.resources.displayMetrics.widthPixels)
        root.attach()
        root.addView(ComposeView(service).apply { setContent(content) })
        return root
    }

    private fun View.attach() {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
    }

    private fun overlayParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        title = "AtrioOverlay"
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        setFitInsetsTypes(0)
    }

    /** A window that takes no focus and no touch. */
    private fun passive(size: Int, title: String) = WindowManager.LayoutParams(
        size,
        size,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        this.title = title
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        setFitInsetsTypes(0)
    }
}

/**
 * The root of a window with the size of its content. The system measures a window that wraps its content with a width
 * limit of about a dialog, and a Compose root does not report that the content was too wide for it: the bar would be
 * cut. So the root measures with the width of the screen.
 */
private class WrapRoot(context: Context, private val limit: Int) : FrameLayout(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        super.onMeasure(MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST), heightMeasureSpec)
}

/** The root of the Overlay window. It gives each key and each gamepad motion event to [input] and keeps them from the app. */
private class OverlayView(
    context: Context,
    private val input: InputAdapter,
    private val hold: FocusHold,
) : FrameLayout(context) {
    val content = ComposeView(context).also { addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)) }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        DebugOptions.logKey(event)
        return overlayKey(input, hold, event.keyCode, event.action, event.repeatCount, event.eventTime)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        input.motion(event) || super.dispatchGenericMotionEvent(event)

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        input.onWindowFocusChanged(hasWindowFocus)
    }

    /** Asks the insets controller to hide the system bars, so a game in immersive mode keeps its look. */
    fun hideBars() {
        windowInsetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

/** The lifecycle and the saved state that a `ComposeView` outside an activity needs. It runs from the first window. */
private class ViewOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)

    init {
        saved.performAttach()
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    override val lifecycle: Lifecycle get() = registry

    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
