package sh.cappyt.atrio.overlay

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import sh.cappyt.atrio.design.LegendCap
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.device.Volume
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.ButtonKind
import sh.cappyt.atrio.input.KeyMap
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.panel.DevicePanel
import sh.cappyt.atrio.panel.PanelHost
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

/**
 * Shows the Overlay over a stand-in game, with a fake host: the Device Panel reads the settings of the device and
 * writes nothing. Buttons move the focus as in the Overlay, and B or a tap on the veil closes the activity.
 * The long extra `atrio.recorded` is the milliseconds of a recording that runs.
 */
class OverlayGalleryActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var state by mutableStateOf(OverlayState())
    private var open by mutableStateOf(true)
    private lateinit var host: FakeHost

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        host = FakeHost(this, scope, ::act)
        host.functions.start()
        val recorded = intent.getLongExtra("atrio.recorded", -1L).takeIf { it >= 0 }
        setContent {
            Box(Modifier.fillMaxSize()) {
                GameBackground()
                OverlayScreen(
                    state = state,
                    appLabel = "Dolphin",
                    readings = DeviceState(frameRate = 60, cpuLoad = 34, memoryUsed = 3.1, cpuTemperature = 41.0, power = -6.2),
                    recordedMillis = recorded,
                    legendEntry = { action, text -> host.legendEntry(action, text) },
                    onRun = { row -> if (row == SessionRow.Resume) open = false },
                    onClose = { open = false },
                    devicePanel = { inFocus, focusKey -> DevicePanel(host, inFocus, focusKey = focusKey) },
                    open = open,
                    onClosed = ::finish,
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val action = KeyMap.actionFor(keyCode) ?: return super.onKeyDown(keyCode, event)
        act(action)
        return true
    }

    override fun onDestroy() {
        host.functions.stop()
        scope.cancel()
        super.onDestroy()
    }

    private fun act(action: Action) {
        if (!open) return
        val handled = handleOverlay(action, state, host.handler ?: { Outcome.NotHandled })
        state = handled.state
        when (handled.effect) {
            OverlayEffect.Close, OverlayEffect.CloseAndOpenDevicePage -> open = false
            is OverlayEffect.Run -> if (handled.effect.row == SessionRow.Resume) open = false
            null -> Unit
        }
    }
}

@Composable
private fun GameBackground() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF10252D), Color(0xFF1F4A48), Color(0xFF0C1519))))
        drawCircle(Color(0xFF6B6354), radius = size.height * 0.13f, center = Offset(size.width * 0.32f, size.height * 0.45f))
    }
}

private class FakeHost(context: Context, scope: CoroutineScope, private val onAct: (Action) -> Unit) : PanelHost {
    override val functions = DeviceFunctions(
        { _, _ -> RootResult.Failure(RootFailure.NotAvailable) },
        VendorSettings(context.contentResolver),
        { 120f },
        scope,
    )
    override val volume = Volume(context)
    override val volumeLevel: StateFlow<Int> = MutableStateFlow(volume.read())
    override val readings: StateFlow<DeviceState> =
        MutableStateFlow(DeviceState(cpuTemperature = 41.0, fanSpeed = 3900, power = -6.2))

    override val performanceBar = MutableStateFlow(false)
    override val mouseUsable = MutableStateFlow(true)

    override fun setPerformanceBar(on: Boolean) {
        performanceBar.value = on
    }

    // Nothing and Nothing: this package imports no `commands` type, and the gallery has no tile.
    override val tiles = MutableStateFlow(emptyList<Nothing>())
    override val runningTile = MutableStateFlow(null)

    override fun runTile(id: Int) = error("The gallery has no Command Tile")

    var handler: ((Action) -> Outcome)? = null
        private set

    @Composable
    override fun PanelActionHandler(handler: (Action) -> Outcome) {
        val latest = rememberUpdatedState(handler)
        DisposableEffect(Unit) {
            this@FakeHost.handler = { latest.value(it) }
            onDispose { this@FakeHost.handler = null }
        }
    }

    @Composable
    override fun legendEntry(action: Action, text: String): LegendEntry {
        val cap = when (KeyMap.kindFor(action)) {
            ButtonKind.LeftShoulder -> LegendCap.BumperLeft
            ButtonKind.RightShoulder -> LegendCap.BumperRight
            ButtonKind.Face, ButtonKind.Start, null -> LegendCap.Round
        }
        return LegendEntry(KeyMap.labelFor(action).orEmpty(), text, cap) { onAct(action) }
    }

    override fun report(outcome: Outcome) = Unit

    override fun say(text: String) = Unit
}
