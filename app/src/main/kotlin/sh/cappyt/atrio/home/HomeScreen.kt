package sh.cappyt.atrio.home

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.Page
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.Legend
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.ListPanel
import sh.cappyt.atrio.design.ListPanelRow
import sh.cappyt.atrio.design.Motion
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Plate
import sh.cappyt.atrio.design.ReadingsRow
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.dockFocusMargin
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

private const val DEVICE_PACKAGE = "com.rp.settings"
private const val DEVICE_ACTIVITY = "com.ro.settings.activity.MainSettingsActivity"
private const val LIBRARY_KEY = "library"

// The row clips its content: this space holds the ring of the plate in focus and the shadow of the plates.
private val DockBleed = Sizes.PlateRingGap + Sizes.PlateRingWidth

private val NoIcon = ColorPainter(Color.Transparent)

// The panel and move mode do not outlive the page. A plate in move mode is saved at its old place.
private val StateSaver = listSaver<HomeState?, Any>(
    save = { state -> state?.settled()?.let { listOf(it.focus) + it.pinned } ?: emptyList() },
    restore = { saved -> if (saved.isEmpty()) null else HomeState(saved.drop(1).map { it as String }, saved[0] as Int) },
)

@Composable
fun HomeScreen(hub: Hub) {
    val context = LocalContext.current
    val apps by hub.apps.pinned.collectAsStateWithLifecycle(null)
    var state by rememberSaveable(stateSaver = StateSaver) { mutableStateOf<HomeState?>(null) }
    LaunchedEffect(apps) {
        val pinned = apps?.map { it.component } ?: return@LaunchedEffect
        state = state?.withPinned(pinned) ?: HomeState(pinned)
    }

    val messages = Messages(stringResource(R.string.home_not_installed), stringResource(R.string.home_cannot_open))
    fun run(step: Step): Outcome {
        state = step.state
        val done = step.effect?.let { perform(it, hub, context, messages) } ?: true
        return if (done) step.outcome else Outcome.Silent
    }
    hub.ActionHandler { action -> state?.let { run(it.handle(action)) } ?: Outcome.NotHandled }
    val onTouch by rememberUpdatedState<(Step) -> Unit> { hub.report(run(it)) }

    val now = now(hub)
    val locale = LocalConfiguration.current.locales[0]
    Box(Modifier.fillMaxSize()) {
        Clock(now, locale, Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop))
        ReadingsRow(hub.readingsRow(), Modifier.align(Alignment.TopEnd).padding(top = Sizes.ReadingsTop, end = Sizes.ScreenSide))
        val shown = state
        if (shown != null) {
            val labels = remember(apps) { apps.orEmpty().associate { it.component to it.label } }
            val name = shown.app?.let { labels[it].orEmpty() } ?: stringResource(R.string.home_library)
            val nameAlpha by animateFloatAsState(if (shown.panel == null) 1f else 0f, Motion.focus(), label = "name")
            Column(
                Modifier.align(Alignment.BottomStart)
                    .padding(start = Sizes.ScreenSide, end = Sizes.ScreenSide, bottom = Sizes.FocusNameBottom)
                    .alpha(nameAlpha),
            ) {
                Label(name, Type.FocusName)
                Spacer(Modifier.height(Sizes.FocusNameToLine))
                Label(focusLine(hub, shown, now, locale), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
            }
            Dock(hub, shown) { onTouch(it) }
            shown.panel?.let { row ->
                // A touch outside the panel closes it and reaches no plate.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTouch(state?.handle(Action.Back) ?: return@detectTapGestures) } })
                ListPanel(
                    rows = shown.options.map { ListPanelRow(optionLabel(it), optionIcon(it)) },
                    focused = row,
                    onRowClick = { onTouch(shown.tapOption(it)) },
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = Sizes.ListPanelEdge, bottom = Sizes.ListPanelEdge),
                    title = name,
                )
            }
            Legend(
                shown.legend().map { legendEntry(hub, it) },
                Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
            )
        }
    }
}

@Composable
private fun BoxScope.Dock(hub: Hub, state: HomeState, onTouch: (Step) -> Unit) {
    val list = rememberLazyListState()
    KeepInView(list, state.focus)
    val moving = state.moveFrom != null
    // A lazy row follows its first visible item by key. Without this, a plate that moves from the left end
    // takes the row with it, and the plate that took its place is out of view. Only in move mode: the request
    // stops the scroll that brings the focus in view after a larger change.
    if (moving) {
        remember(state.pinned) {
            Snapshot.withoutReadObservation { list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) }
        }
    }
    val slide = dockSlide(state)
    LazyRow(
        Modifier.align(Alignment.BottomStart)
            .padding(bottom = Sizes.DockBottom - DockBleed)
            .fillMaxWidth()
            .height(Sizes.PlateFocused + Sizes.DockFocusMargin + DockBleed * 2),
        state = list,
        contentPadding = PaddingValues(start = Sizes.ScreenSide, top = DockBleed, end = Sizes.ScreenSide, bottom = DockBleed),
        horizontalArrangement = Arrangement.spacedBy(Sizes.DockGap),
        verticalAlignment = Alignment.Bottom,
    ) {
        itemsIndexed(state.pinned, key = { _, component -> component }) { index, component ->
            val focused = index == state.focus
            // The plate that moves passes over the plate that gives it its place.
            val over = Modifier.zIndex(if (focused) 1f else 0f).graphicsLayer { translationX = slide[component] ?: 0f }
            DockPlate(hub.appIcon(component) ?: NoIcon, focused, { onTouch(state.tap(index)) }, over) {
                onTouch(state.longPress(index))
            }
        }
        item(key = LIBRARY_KEY) {
            val index = state.pinned.size
            DockPlate(rememberVectorPainter(Glyphs.Grid), index == state.focus, { onTouch(state.tap(index)) }) {
                onTouch(state.longPress(index))
            }
        }
    }
}

@Composable
private fun DockPlate(icon: Painter, focused: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: () -> Unit) {
    Plate(icon, focused, onClick, modifier.dockFocusMargin(focused), grows = true, onLongClick = onLongClick)
}

/**
 * The slide of move mode: for each plate, how far it draws from its place, in pixels. It starts at
 * [slideFrom] and goes to nothing with the focus timing.
 *
 * The slide only draws a plate at another place. The row lays out the new order at once, so the scroll to the
 * focus works as it does with no animation. The item animation of the lazy row stopped that scroll.
 */
@Composable
private fun dockSlide(state: HomeState): Map<String, Float> {
    val slide = remember { mutableStateMapOf<String, Float>() }
    val shown = remember { arrayOf(state) }
    val starts = with(LocalDensity.current) {
        state.slideFrom(shown[0], Sizes.Plate.toPx(), (Sizes.PlateFocused + Sizes.DockFocusMargin * 2).toPx(), Sizes.DockGap.toPx())
    }
    shown[0] = state
    // Set in the composition, so the first frame of the new order already draws each plate at its old place.
    for ((component, distance) in starts) slide[component] = (slide[component] ?: 0f) + distance
    LaunchedEffect(state.pinned) {
        val start = slide.toMap()
        if (start.isEmpty()) return@LaunchedEffect
        animate(1f, 0f, animationSpec = Motion.focus()) { left, _ ->
            for ((component, distance) in start) slide[component] = distance * left
        }
        slide.clear()
    }
    return slide
}

@Composable
private fun Clock(now: LocalDateTime, locale: Locale, modifier: Modifier) {
    val hours24 = DateFormat.is24HourFormat(LocalContext.current)
    val time = remember(now, locale, hours24) { now.format(pattern(locale, if (hours24) "Hm" else "hm")) }
    val date = remember(now.toLocalDate(), locale) { now.format(pattern(locale, "EEEEdMMMM")) }
    Column(modifier) {
        Label(time, Type.Clock)
        Spacer(Modifier.height(Sizes.ClockToDate))
        Label(date, Type.Date, color = Palette.Paper.copy(alpha = Sizes.DateAlpha))
    }
}

/** The time of the clock of the Hub. It changes on each time tick of the system, while the page is started. */
@Composable
private fun now(hub: Hub): LocalDateTime {
    val context = LocalContext.current
    var now by remember { mutableStateOf(hub.clock()) }
    LifecycleStartEffect(hub) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = hub.clock()
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        now = hub.clock()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return now
}

@Composable
private fun focusLine(hub: Hub, state: HomeState, now: LocalDateTime, locale: Locale): String {
    val app = state.app
    if (app != null) {
        val stored by hub.store.state.collectAsStateWithLifecycle()
        return when (val opened = lastOpened(stored.opened[app], now, ZoneId.systemDefault())) {
            LastOpened.Never -> stringResource(R.string.home_not_opened)
            LastOpened.Today -> stringResource(R.string.home_opened_today)
            LastOpened.Yesterday -> stringResource(R.string.home_opened_yesterday)
            is LastOpened.DaysAgo -> stringResource(R.string.home_opened_days_ago, opened.days)
            is LastOpened.On -> stringResource(R.string.home_opened_on, opened.date.format(pattern(locale, "dMMMMy")))
        }
    }
    if (state.pinned.isEmpty()) return stringResource(R.string.home_pin_hint)
    val library by hub.apps.library.collectAsStateWithLifecycle(null)
    val hidden by hub.apps.hidden.collectAsStateWithLifecycle(null)
    val apps = library?.size ?: return ""
    val hiddenApps = hidden?.size ?: return ""
    return stringResource(
        R.string.home_library_counts,
        pluralStringResource(R.plurals.home_library_apps, apps, apps),
        pluralStringResource(R.plurals.home_library_hidden, hiddenApps, hiddenApps),
    )
}

@Composable
private fun legendEntry(hub: Hub, item: LegendItem): LegendEntry {
    val text = stringResource(
        when (item) {
            LegendItem.Open -> R.string.home_open
            LegendItem.Options -> R.string.home_options
            LegendItem.Settings -> R.string.home_settings
            LegendItem.Device -> R.string.home_device
            LegendItem.Library -> R.string.home_library
            LegendItem.Select -> R.string.home_select
            LegendItem.Close -> R.string.home_close
            LegendItem.Move -> R.string.home_move
            LegendItem.Keep -> R.string.home_keep
            LegendItem.Cancel -> R.string.home_cancel
        },
    )
    val action = item.action ?: return LegendEntry(stringResource(R.string.home_key_dpad), text) {}
    return hub.legendEntry(action, text)
}

@Composable
private fun optionLabel(option: PlateOption): String = stringResource(
    when (option) {
        PlateOption.Move -> R.string.home_move
        PlateOption.Unpin -> R.string.home_option_unpin
        PlateOption.Hide -> R.string.home_option_hide
        PlateOption.AppInfo -> R.string.home_option_info
        PlateOption.Settings -> R.string.home_option_settings
    },
)

@Composable
private fun optionIcon(option: PlateOption): Painter = rememberVectorPainter(
    when (option) {
        PlateOption.Move -> Glyphs.Move
        PlateOption.Unpin -> Glyphs.Close
        PlateOption.Hide -> Glyphs.Hidden
        PlateOption.AppInfo -> Glyphs.Info
        PlateOption.Settings -> Glyphs.Cog
    },
)

private fun pattern(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

private class Messages(val notInstalled: String, val cannotOpen: String)

/** Runs [effect]. False when the system refuses a start, and the page then says why. */
private fun perform(effect: Effect, hub: Hub, context: Context, messages: Messages): Boolean = when (effect) {
    is Effect.Start -> hub.apps.start(effect.component).also { started ->
        if (!started) {
            // The refresh drops an app that is gone from the lists.
            hub.apps.refresh()
            hub.say(if (hub.apps.isListed(effect.component)) messages.cannotOpen else messages.notInstalled)
        }
    }
    Effect.OpenLibrary -> true.also { hub.pages.push(Page.Library) }
    Effect.OpenSettings -> true.also { hub.pages.push(Page.Settings) }
    Effect.OpenDevice -> context.start(Intent().setClassName(DEVICE_PACKAGE, DEVICE_ACTIVITY)).also { if (!it) hub.say(messages.cannotOpen) }
    is Effect.AppInfo -> context.start(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", effect.component.substringBefore('/'), null)),
    ).also { if (!it) hub.say(messages.cannotOpen) }
    is Effect.Unpin -> true.also { hub.store.update { it.unpin(effect.component) } }
    is Effect.Hide -> true.also { hub.store.update { it.hide(effect.component) } }
    is Effect.Place -> true.also { hub.store.update { it.place(effect.component, effect.index) } }
}

private fun Context.start(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
