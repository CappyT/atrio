package sh.cappyt.atrio

import android.content.Intent
import android.hardware.input.InputManager
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import java.time.LocalDateTime
import kotlinx.coroutines.launch
import sh.cappyt.atrio.backdrop.BACKDROP_WALLPAPER
import sh.cappyt.atrio.backdrop.FullVeil
import sh.cappyt.atrio.backdrop.HomeVeil
import sh.cappyt.atrio.backdrop.Landscape
import sh.cappyt.atrio.backdrop.paletteAt
import sh.cappyt.atrio.design.ComponentColors
import sh.cappyt.atrio.design.LocalComponentColors
import sh.cappyt.atrio.design.Message
import sh.cappyt.atrio.design.PageFade
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.devicepage.DevicePage
import sh.cappyt.atrio.home.HomeScreen
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.KeyMap
import sh.cappyt.atrio.input.RepeatLimit
import sh.cappyt.atrio.library.LibraryPage
import sh.cappyt.atrio.settings.SettingsPage
import sh.cappyt.atrio.setup.SetupResult

private const val STACK_KEY = "pages"
private val MessageBottom = 12.dp
private val MessageMaxWidth = 380.dp

class HomeActivity : ComponentActivity() {
    private lateinit var pages: PageStack
    private val wallClock = { LocalDateTime.now() }
    private val repeatLimit = RepeatLimit()
    private val keyPresses = KeyPresses(repeatLimit)
    private lateinit var hub: Hub
    private lateinit var sticks: StickInput
    private val roleDialog = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}

    // A change of the controller style replaces the input device under a new id: a held direction must not repeat.
    private val inputDevices = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {}

        override fun onInputDeviceChanged(deviceId: Int) {}

        override fun onInputDeviceRemoved(deviceId: Int) = sticks.stop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pages = PageStack(savedInstanceState?.getIntArray(STACK_KEY))
        hub = Hub(this, pages, wallClock)
        sticks = StickInput(lifecycleScope, SystemClock::uptimeMillis, hub::act, repeatLimit)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        // A restored instance keeps its stack and its debug options: only a new start intent changes them.
        if (savedInstanceState == null) handle(intent)
        lifecycleScope.launch { hub.backdrop.showsWallpaper.collect { showWallpaper(it) } }
        setContent { Content(hub) }
        lifecycleScope.launch { setUpHome() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        hub.resume()
        getSystemService(InputManager::class.java).registerInputDeviceListener(inputDevices, null)
    }

    override fun onPause() {
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(inputDevices)
        sticks.stop()
        hub.pause()
        super.onPause()
    }

    override fun onStop() {
        hub.stopped()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        sticks.onWindowFocusChanged(hasFocus)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putIntArray(STACK_KEY, pages.save())
    }

    override fun onDestroy() {
        hub.close()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        DebugOptions.logKey(event)
        if (KeyMap.takesWithNoAction(event.keyCode)) return true
        val action = KeyMap.actionFor(event.keyCode, hub.controllerStyle.value)
        if (action == null || keyGoesToText(hub.textFocus, action)) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && keyPresses.shouldRun(action, event.repeatCount, event.eventTime)) {
            hub.act(action)
        }
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val joystick = event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!joystick || event.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(event)
        if (hub.textFocus) {
            // The platform turns the motion into D-pad keys, which move the cursor of the text field.
            sticks.stop()
            return super.dispatchGenericMotionEvent(event)
        }
        // The D-pad can come as hat axes. The platform would turn an event that nothing consumed into D-pad keys,
        // and it repeats them for ever when it misses the release. So the hat moves through its own driver.
        sticks.update(
            event.getAxisValue(MotionEvent.AXIS_X),
            event.getAxisValue(MotionEvent.AXIS_Y),
            event.getAxisValue(MotionEvent.AXIS_HAT_X),
            event.getAxisValue(MotionEvent.AXIS_HAT_Y),
        )
        return true
    }

    private fun handle(intent: Intent) {
        if (intent.hasCategory(Intent.CATEGORY_HOME)) hub.homeIntent()
        hub.clock = DebugOptions.clock(intent) ?: wallClock
        hub.applyDebugSetting(intent)
        DebugOptions.startPage(intent)?.let {
            hub.closePanel()
            pages.show(it)
        }
        if (DebugOptions.panelOpen(intent)) hub.openPanel()
    }

    private fun showWallpaper(show: Boolean) {
        if (show) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        }
    }

    private suspend fun setUpHome() {
        if (!ProcessWide.homeSetupAtStart.claim()) return
        val result = hub.setup.runAtStart()
        if (result is SetupResult.NeedsDialog) {
            hub.say(getString(result.message))
            roleDialog.launch(result.dialog)
        }
    }
}

private data class PageKey(val id: Int, val page: Page)

@Composable
private fun Content(hub: Hub) {
    val holder = rememberSaveableStateHolder()
    BackHandler { hub.act(Action.Back) }
    // A row with the text focus ends with its page: no key may stay with a field that is gone.
    LaunchedEffect(hub.pages.topId) { hub.holdTextFocus(false) }
    val known = remember { mutableSetOf<Int>() }
    val live = hub.pages.ids.toSet()
    SideEffect {
        (known - live).forEach(holder::removeState)
        known.clear()
        known.addAll(live)
    }
    val onWallpaper by hub.backdrop.showsWallpaper
        .collectAsStateWithLifecycle(hub.store.state.value.backdrop == BACKDROP_WALLPAPER)
    val colors by hub.backdrop.colors.collectAsStateWithLifecycle(ComponentColors())
    val veilInput by hub.backdrop.veilInput.collectAsStateWithLifecycle(if (onWallpaper) Color.White else null)
    val message by hub.message.text.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalComponentColors provides colors) {
        Box(Modifier.fillMaxSize()) {
            if (!onWallpaper) {
                val palette by hub.palettes.collectAsStateWithLifecycle(paletteAt(hub.clock().toLocalTime()))
                Landscape(palette)
            }
            PageFade(hub.pages.top == Page.Home) { home -> if (home) HomeVeil(veilInput) else FullVeil() }
            PageFade(PageKey(hub.pages.topId, hub.pages.top)) { key ->
                CompositionLocalProvider(LocalPageId provides key.id) {
                    holder.SaveableStateProvider(key.id) {
                        when (key.page) {
                            Page.Home -> HomeScreen(hub)
                            Page.Library -> LibraryPage(hub)
                            Page.Settings -> SettingsPage(hub)
                            Page.Device -> DevicePage(hub)
                        }
                    }
                }
            }
            PanelOverlay(hub)
            message?.let {
                Message(
                    it,
                    Modifier.align(Alignment.BottomStart)
                        .padding(start = Sizes.ScreenSide, bottom = MessageBottom)
                        .widthIn(max = MessageMaxWidth),
                )
            }
        }
    }
}
