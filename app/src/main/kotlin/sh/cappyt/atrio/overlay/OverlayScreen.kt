package sh.cappyt.atrio.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.BarTexts
import sh.cappyt.atrio.design.Legend
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.Motion
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.ReadingsBar
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.cpuLoadText
import sh.cappyt.atrio.device.frameRateText
import sh.cappyt.atrio.device.memoryText
import sh.cappyt.atrio.device.powerText
import sh.cappyt.atrio.device.temperatureText
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.profiles.ProfileEditorPanel
import sh.cappyt.atrio.profiles.ProfileEditorView
import sh.cappyt.atrio.schemes.SchemeElement
import sh.cappyt.atrio.schemes.SchemeMarkers

/** The Device Panel as the Overlay shows it: its parameters `inFocus` and `focusKey`. It keeps its own legend. */
typealias DevicePanelSlot = @Composable (inFocus: Boolean, focusKey: Int) -> Unit

/**
 * The scheme editor as the Overlay shows it. While [placing] is true only the markers and the two texts [placeText] and
 * [cancelText] show, and a touch gives its place to [onTouch], as shares of the screen.
 */
class SchemeLayer(
    val editor: ProfileEditorView,
    val elements: List<SchemeElement>,
    val current: Int?,
    val placing: Boolean,
    val placeText: String,
    val cancelText: String,
    val inputText: (String) -> String,
    val onChange: (row: Int, step: Int) -> Unit,
    val onConfirm: (row: Int) -> Unit,
    val onTouch: (x: Int, y: Int) -> Unit,
)

/**
 * The Overlay over a game: the veil, the readings bar, the session panel and the Device Panel.
 *
 * [state] is the focus of the two panels. [appLabel] is the name of the app in front, and [summary] is the summary of
 * its profile, or null for none. [editor] is the profile editor: it shows in place of the session panel while
 * [OverlayState.editor] is true. [onEditorChange] and [onEditorConfirm] are its taps, and [onEditProfile] is a tap on
 * the edit profile row. [scheme] is the scheme editor: it shows in place of both panels while [OverlayState.scheme] is
 * true, and [onTouchScheme] is a tap on its row. [recordedMillis] is the time of the recording, or null for none. [legendEntry] gives the entry
 * of an action with the letter of the controller style in use. [onRun] runs a session row that the owner tapped, and
 * [onClose] closes the Overlay on a tap of the veil.
 *
 * The screen opens on its first composition. With [open] false it plays the close, then calls [onClosed]: the window
 * stays until then.
 */
@Composable
fun OverlayScreen(
    state: OverlayState,
    appLabel: String,
    readings: DeviceState,
    recordedMillis: Long?,
    legendEntry: @Composable (Action, String) -> LegendEntry,
    onRun: (SessionRow) -> Unit,
    onClose: () -> Unit,
    devicePanel: DevicePanelSlot,
    modifier: Modifier = Modifier,
    summary: String? = null,
    editor: ProfileEditorView? = null,
    onEditProfile: () -> Unit = {},
    onEditorChange: (row: Int, step: Int) -> Unit = { _, _ -> },
    onEditorConfirm: (row: Int) -> Unit = {},
    scheme: SchemeLayer? = null,
    onTouchScheme: () -> Unit = {},
    open: Boolean = true,
    onClosed: () -> Unit = {},
) {
    val veil = remember { Animatable(0f) }
    val slide = remember { Animatable(0f) }
    val closed by rememberUpdatedState(onClosed)
    LaunchedEffect(open) {
        val target = if (open) 1f else 0f
        coroutineScope {
            launch { veil.animateTo(target, tween(Motion.OverlayVeilMillis, easing = Motion.EaseOut)) }
            launch {
                val millis = if (open) Motion.OverlayOpenMillis else Motion.OverlayCloseMillis
                slide.animateTo(target, tween(millis, easing = Motion.EaseOut))
            }
        }
        if (!open) closed()
    }
    val close by rememberUpdatedState(onClose)
    val schemeLayer = scheme?.takeIf { state.scheme }
    val placing = schemeLayer?.placing == true

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = if (placing) 0f else veil.value }
                .background(Palette.GameVeil.copy(alpha = Sizes.GameVeilAlpha))
                .pointerInput(open) { if (open) detectTapGestures { close() } },
        )
        if (!placing) {
            ReadingsBar(
                rememberBarTexts(readings),
                Modifier.align(Alignment.TopStart).padding(start = Sizes.BarEdge, top = Sizes.BarEdge),
                recordTime = recordedMillis?.let(::recordClock),
            )
        }
        if (schemeLayer != null) {
            SchemeLayer(schemeLayer, legendEntry, open, slide)
        } else if (state.editor && editor != null) {
            ProfileEditorPanel(
                state = editor,
                legendEntry = legendEntry,
                onChange = onEditorChange,
                onConfirm = onEditorConfirm,
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(start = Sizes.ListPanelEdge, top = Sizes.BarEdge + Sizes.BarHeight + Sizes.BarEdge, bottom = Sizes.ListPanelEdge)
                    .fillMaxHeight()
                    .slideIn(open, slide)
                    .pointerInput(Unit) { detectTapGestures { } },
            )
        } else {
            Column(
                Modifier.align(Alignment.BottomStart)
                    .padding(start = Sizes.ListPanelEdge, bottom = Sizes.ListPanelEdge)
                    .slideIn(open, slide)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Legend(
                    legendSpecs(state.panel).map { legendEntry(it.action, stringResource(it.label)) },
                    Modifier.padding(start = Sizes.ListPanelPadding)
                        .graphicsLayer { alpha = if (state.panel == OverlayPanel.Session) 1f else Sizes.PanelFooterAlpha },
                )
                Spacer(Modifier.height(Sizes.ListPanelRowsTop))
                SessionPanel(
                    appLabel = appLabel,
                    summary = summary,
                    focused = state.row.takeIf { state.panel == OverlayPanel.Session },
                    recordedMillis = recordedMillis,
                    onRowClick = { row ->
                        when (row) {
                            PanelRow.EditProfile -> onEditProfile()
                            PanelRow.TouchScheme -> onTouchScheme()
                            else -> row.session?.let(onRun)
                        }
                    },
                )
            }
        }
        if (schemeLayer == null) Box(
            Modifier.align(Alignment.CenterEnd)
                .width(Sizes.PanelWidth + Sizes.PanelEdge)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = (1f - slide.value) * size.width
                    alpha = if (open) 1f else slide.value
                }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            devicePanel(state.panel == OverlayPanel.Device, state.focusKey)
        }
    }
}

@Composable
private fun BoxScope.SchemeLayer(
    layer: SchemeLayer,
    legendEntry: @Composable (Action, String) -> LegendEntry,
    open: Boolean,
    slide: Animatable<Float, *>,
) {
    val touch by rememberUpdatedState(layer.onTouch)
    SchemeMarkers(
        layer.elements,
        layer.current,
        layer.inputText,
        Modifier
            .graphicsLayer { alpha = slide.value }
            .then(
                if (!layer.placing || !open) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        fun at(place: Offset) = touch(
                            (place.x * (SchemeElement.Max + 1) / size.width).toInt(),
                            (place.y * (SchemeElement.Max + 1) / size.height).toInt(),
                        )
                        awaitEachGesture {
                            at(awaitFirstDown().position)
                            do {
                                val change = awaitPointerEvent().changes.first()
                                if (change.pressed) at(change.position)
                                change.consume()
                            } while (change.pressed)
                        }
                    }
                },
            ),
    )
    if (layer.placing) {
        Legend(
            listOf(legendEntry(Action.Confirm, layer.placeText), legendEntry(Action.Back, layer.cancelText)),
            Modifier.align(Alignment.BottomCenter).padding(bottom = Sizes.ListPanelEdge),
        )
    } else {
        ProfileEditorPanel(
            state = layer.editor,
            legendEntry = legendEntry,
            onChange = layer.onChange,
            onConfirm = layer.onConfirm,
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = Sizes.ListPanelEdge, top = Sizes.BarEdge + Sizes.BarHeight + Sizes.BarEdge, bottom = Sizes.ListPanelEdge)
                .fillMaxHeight()
                .slideIn(open, slide)
                .pointerInput(Unit) { detectTapGestures { } },
        )
    }
}

/** The slide of the left panel: it comes from the left edge at the open and goes back at the close. */
private fun Modifier.slideIn(open: Boolean, slide: Animatable<Float, *>): Modifier = graphicsLayer {
    translationX = -(1f - slide.value) * (size.width + Sizes.ListPanelEdge.toPx())
    alpha = if (open) 1f else slide.value
}

/** The texts of the bar from the readings, the clock text and the locale of the system, which gives the decimal mark. */
fun barTexts(readings: DeviceState, clock: String?, locale: Locale): BarTexts = BarTexts(
    frameRate = readings.frameRate?.let(::frameRateText),
    cpuLoad = readings.cpuLoad?.let(::cpuLoadText),
    memoryUsed = readings.memoryUsed?.let { memoryText(it, locale) },
    temperature = readings.cpuTemperature?.let(::temperatureText),
    power = readings.power?.let { powerText(it, locale) },
    clock = clock,
)

/** The texts of the bar for [readings]. The clock follows the time of the system, in its 24 h or 12 h format. */
@Composable
fun rememberBarTexts(readings: DeviceState): BarTexts {
    val locale = LocalConfiguration.current.locales[0]
    val clock = clockText(locale)
    return remember(readings, clock, locale) { barTexts(readings, clock, locale) }
}

@Composable
private fun clockText(locale: Locale): String {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalTime.now()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = LocalTime.now()
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        now = LocalTime.now()
        onDispose { context.unregisterReceiver(receiver) }
    }
    val hours24 = DateFormat.is24HourFormat(context)
    val skeleton = if (hours24) "Hm" else "hm"
    return now.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}
