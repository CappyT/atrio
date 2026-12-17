package sh.cappyt.atrio.library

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.combine
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.LabelledPlate
import sh.cappyt.atrio.design.Legend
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

    val notInstalled = stringResource(R.string.library_not_installed)
    val cannotOpen = stringResource(R.string.library_cannot_open)
    val effects = remember(hub, notInstalled, cannotOpen) {
        LibraryEffects(
            start = hub.apps::start,
            pin = { component -> hub.store.update { it.pin(component) } },
            hide = { component -> hub.store.update { it.hide(component) } },
            // The page says why the start was refused: the focused app is the one that did not start.
            notInstalled = {
                val component = state?.focused?.component
                hub.apps.refresh()
                hub.say(if (component != null && hub.apps.isListed(component)) cannotOpen else notInstalled)
            },
        )
    }
    hub.ActionHandler { action ->
        val current = state ?: return@ActionHandler Outcome.NotHandled
        val step = libraryAct(current, action, effects)
        // A pin or a hide leaves the state as it is: the new app list brings the change.
        if (step.state != current) show(step.state)
        step.outcome
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop)) {
            Label(stringResource(R.string.library_title), Type.PageTitle)
            Spacer(Modifier.height(Sizes.TitleToCounts))
            state?.let { Label(counts(it), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha)) }
        }
        ReadingsRow(
            hub.readingsRow(),
            Modifier.align(Alignment.TopEnd).padding(top = Sizes.ReadingsTop, end = Sizes.ScreenSide),
        )
        state?.let { shown ->
            if (shown.apps.isEmpty()) {
                Label(
                    stringResource(R.string.library_empty),
                    Type.Secondary,
                    Modifier.padding(start = Sizes.ScreenSide, top = Sizes.GridTop),
                    color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha),
                )
            } else {
                Grid(
                    hub = hub,
                    state = shown,
                    onTap = { component ->
                        show(shown.focusOn(component))
                        hub.act(Action.Confirm)
                    },
                    onLongPress = { component ->
                        if (component != shown.focus) {
                            show(shown.focusOn(component))
                            hub.report(Outcome.Moved)
                        }
                    },
                )
            }
            Legend(
                libraryLegend(shown).map { hub.legendEntry(it, stringResource(legendText(it))) },
                Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
            )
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

private fun legendText(action: Action): Int = when (action) {
    Action.Confirm -> R.string.library_open
    Action.Options -> R.string.library_pin
    Action.Secondary -> R.string.library_hide
    Action.Home -> R.string.library_home
    else -> R.string.library_back
}
