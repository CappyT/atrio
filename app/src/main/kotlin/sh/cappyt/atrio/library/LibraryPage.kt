package sh.cappyt.atrio.library

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.combine
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.R
import sh.cappyt.atrio.apps.startAppInfo
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.LabelledPlate
import sh.cappyt.atrio.design.Legend
import sh.cappyt.atrio.design.ListPanel
import sh.cappyt.atrio.design.ListPanelRow
import sh.cappyt.atrio.design.Motion
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.ReadingsRow
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.listFade
import sh.cappyt.atrio.design.scrollThumb
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

private const val ROWS_IN_VIEW = 2

// A plate shows nothing while the icon of its app loads.
private val NoIcon = ColorPainter(Color.Transparent)

@Composable
fun LibraryPage(hub: Hub) {
    var savedFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<LibraryState?>(null) }
    fun show(next: LibraryState) {
        state = next
        savedFocus = next.focus
    }
    LaunchedEffect(hub) {
        combine(hub.apps.library, hub.apps.hidden) { library, hidden -> library to hidden.size }
            .collect { (library, hidden) -> show((state ?: LibraryState(focus = savedFocus)).withApps(library, hidden)) }
    }

    val context = LocalContext.current
    val notInstalled = stringResource(R.string.library_not_installed)
    val cannotOpen = stringResource(R.string.library_cannot_open)
    fun run(step: LibraryStep): Outcome {
        show(step.state)
        val done = when (val effect = step.effect) {
            null -> true
            is LibraryEffect.Start -> hub.apps.start(effect.component).also { started ->
                if (!started) {
                    // The refresh drops an app that is gone from the lists.
                    hub.apps.refresh()
                    hub.say(if (hub.apps.isListed(effect.component)) cannotOpen else notInstalled)
                }
            }
            is LibraryEffect.Pin -> true.also { hub.store.update { it.pin(effect.component) } }
            is LibraryEffect.Hide -> true.also { hub.store.update { it.hide(effect.component) } }
            is LibraryEffect.Profile -> true.also { hub.openAppProfile(effect.packageName) }
            is LibraryEffect.AppInfo -> startAppInfo(context, effect.component).also { if (!it) hub.say(cannotOpen) }
        }
        return if (done) step.outcome else Outcome.Silent
    }
    hub.ActionHandler { action -> state?.let { run(libraryAct(it, action)) } ?: Outcome.NotHandled }
    val onTouch by rememberUpdatedState<(LibraryStep) -> Unit> { hub.report(run(it)) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop)) {
            Label(stringResource(R.string.library_title), Type.PageTitle)
            Spacer(Modifier.height(Sizes.TitleToCounts))
            state?.let { Label(counts(it), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha)) }
        }
        if (!hub.panelOpen) {
            ReadingsRow(
                hub.readingsRow(),
                Modifier.align(Alignment.TopEnd).padding(top = Sizes.ReadingsTop, end = Sizes.ScreenSide),
            )
        }
        state?.let { shown ->
            if (shown.apps.isEmpty()) {
                Label(
                    stringResource(R.string.library_empty),
                    Type.Secondary,
                    Modifier.padding(start = Sizes.ScreenSide, top = Sizes.GridTop),
                    color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha),
                )
            } else {
                Grid(hub, shown, onTap = { onTouch(shown.tap(it)) }, onLongPress = { onTouch(shown.longPress(it)) })
            }
            val app = shown.focused
            if (shown.panel != null && app != null) {
                // A touch outside the panel closes it and reaches no plate.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTouch(libraryAct(state ?: return@detectTapGestures, Action.Back)) } })
                ListPanel(
                    rows = LibraryOption.entries.map { ListPanelRow(stringResource(optionText(it)), rememberVectorPainter(optionIcon(it))) },
                    focused = shown.panel,
                    onRowClick = { onTouch(shown.tapOption(it)) },
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = Sizes.ListPanelEdge, bottom = Sizes.ListPanelEdge),
                    title = app.label,
                )
            }
            if (!hub.panelOpen) {
                Legend(
                    libraryLegend(shown).map { hub.legendEntry(it.action, stringResource(legendText(it))) },
                    Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
                )
            }
        }
    }
}

@Composable
private fun Grid(hub: Hub, state: LibraryState, onTap: (String) -> Unit, onLongPress: (String) -> Unit) {
    val grid = rememberLazyGridState()
    KeepInView(grid, state.focusIndex)
    // The content padding holds the fade of the rows that leave the view, and the ring of a plate in focus.
    val edge = Sizes.ListFade
    val cell = Sizes.Plate + Sizes.CellLabelGap + with(LocalDensity.current) { Type.CellLabel.lineHeight.toDp() }
    LazyVerticalGrid(
        GridCells.Fixed(LIBRARY_COLUMNS),
        Modifier
            .padding(start = Sizes.ScreenSide, top = Sizes.GridTop - edge, end = Sizes.ScreenSide)
            .height(cell * ROWS_IN_VIEW + Sizes.GridRowGap * (ROWS_IN_VIEW - 1) + edge * 2)
            .scrollThumb(grid)
            .listFade(grid),
        state = grid,
        contentPadding = PaddingValues(vertical = edge),
        verticalArrangement = Arrangement.spacedBy(Sizes.GridRowGap),
    ) {
        items(state.apps, key = { it.component }) { app ->
            LabelledPlate(
                icon = hub.appIcon(app.component) ?: NoIcon,
                label = app.label,
                focused = app.component == state.focus,
                onClick = { onTap(app.component) },
                modifier = Modifier.fillMaxWidth().animateItem(Motion.focus(), Motion.focus(), Motion.focus()),
                onLongClick = { onLongPress(app.component) },
            )
        }
    }
}

@Composable
private fun counts(state: LibraryState): String = stringResource(
    R.string.library_counts,
    pluralStringResource(R.plurals.library_apps, state.apps.size, state.apps.size),
    pluralStringResource(R.plurals.library_hidden, state.hidden, state.hidden),
)

private fun legendText(item: LibraryLegend): Int = when (item) {
    LibraryLegend.Open -> R.string.library_open
    LibraryLegend.Options -> R.string.library_options
    LibraryLegend.Device -> R.string.library_device
    LibraryLegend.Home -> R.string.library_home
    LibraryLegend.Back -> R.string.library_back
    LibraryLegend.Select -> R.string.library_select
    LibraryLegend.Close -> R.string.library_close
}

private fun optionText(option: LibraryOption): Int = when (option) {
    LibraryOption.Pin -> R.string.library_pin
    LibraryOption.Hide -> R.string.library_hide
    LibraryOption.Profile -> R.string.library_profile
    LibraryOption.AppInfo -> R.string.library_info
}

private fun optionIcon(option: LibraryOption): ImageVector = when (option) {
    LibraryOption.Pin -> Glyphs.Box
    LibraryOption.Hide -> Glyphs.Hidden
    LibraryOption.Profile -> Glyphs.Sliders
    LibraryOption.AppInfo -> Glyphs.Info
}
