package sh.cappyt.atrio.settings

import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import sh.cappyt.atrio.BuildConfig
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.R
import sh.cappyt.atrio.apps.AppLists
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.MenuEntry
import sh.cappyt.atrio.design.MenuPage
import sh.cappyt.atrio.design.OptionRow
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Switch
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.listFade
import sh.cappyt.atrio.design.scrollThumb
import sh.cappyt.atrio.icons.IconSource
import sh.cappyt.atrio.icons.installedIconPacks
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome

private val FocusSaver = listSaver<MenuFocus, Any>(
    save = { listOf(it.entry, it.inContent, it.row) },
    restore = { MenuFocus(it[0] as Int, it[1] as Boolean, it[2] as Int) },
)

// The ring of a row draws outside the row: the list is larger than its place by this much, so it does not clip the ring.
private val RingBleed = Sizes.RowRingGap + Sizes.RowRingWidth

// Keeps the place of an icon that still loads, so the label does not move when it comes.
private val NoIcon = ColorPainter(Color.Transparent)

private val Section.glyph: ImageVector
    get() = when (this) {
        Section.Backdrop -> Glyphs.Image
        Section.Icons -> Glyphs.Grid
        Section.Feedback -> Glyphs.Speaker
        Section.Overlay -> Glyphs.Chip
        Section.Hidden -> Glyphs.Hidden
        Section.About -> Glyphs.Info
    }

private class Shown(var section: Section? = null, var keys: List<String>? = null)

@Composable
fun SettingsPage(hub: Hub) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by hub.store.state.collectAsState()
    val overlayOn by hub.overlayConnected.collectAsState()
    val gameAssistant by hub.gameAssistant.collectAsState()
    val lists by remember(hub) { combine(hub.apps.pinned, hub.apps.library, hub.apps.hidden, ::AppLists) }.collectAsState(null)
    val apps = remember(lists) { lists?.let { everyApp(it.pinned, it.library, it.hidden) }.orEmpty() }
    val packs = remember(apps) { installedIconPacks(context.packageManager) }

    var images by remember { mutableIntStateOf(0) }
    val sources = remember { mutableStateMapOf<String, IconSource>() }
    LaunchedEffect(apps, state.iconPack, images) {
        for (app in apps) {
            val source = withContext(Dispatchers.Default) { hub.icons.resolve(app.component, state.iconPack)?.source }
            if (source == null) sources.remove(app.component) else sources[app.component] = source
        }
    }

    var rootAvailable by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(hub) { rootAvailable = hub.root.probe() }

    val roles = remember { context.getSystemService(RoleManager::class.java) }
    var homeHeld by remember { mutableStateOf(roles.isRoleHeld(RoleManager.ROLE_HOME)) }
    LifecycleResumeEffect(roles) {
        homeHeld = roles.isRoleHeld(RoleManager.ROLE_HOME)
        hub.refreshGameAssistant()
        onPauseOrDispose {}
    }

    var focus by rememberSaveable(stateSaver = FocusSaver) { mutableStateOf(MenuFocus()) }
    val section = Section.entries[focus.entry.coerceIn(Section.entries.indices)]
    val rows = rows(
        section,
        SettingsInput(state, apps, lists?.hidden.orEmpty(), packs, sources, BuildConfig.VERSION_NAME, rootAvailable, homeHeld, overlayOn, gameAssistant),
    )
    val keys = rows.map { it.key }
    val shown = remember { Shown() }
    // Until the app lists come, the rows are not complete and the focus waits.
    val current = if (lists == null) focus else refocus(focus, shown.keys.takeIf { shown.section == section }, keys)
    SideEffect {
        if (lists != null) {
            shown.section = section
            shown.keys = keys
            if (focus != current) focus = current
        }
    }

    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val unreadable = stringResource(R.string.settings_image_unreadable)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val component = pending
        pending = null
        if (uri != null && component != null) {
            scope.launch {
                val stored = withContext(Dispatchers.IO) {
                    try {
                        hub.ownerImages.set(component) { context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException() }
                    } catch (_: IOException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                }
                if (!stored) hub.say(unreadable)
                images++
            }
        }
    }

    val roleDialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    var roleJob by remember { mutableStateOf<Job?>(null) }
    var serviceJob by remember { mutableStateOf<Job?>(null) }
    var assistantJob by remember { mutableStateOf<Job?>(null) }

    fun run(action: RowAction) {
        when (action) {
            is RowAction.PickImage -> {
                pending = action.component
                picker.launch(arrayOf("image/*"))
            }
            is RowAction.RemoveImage -> {
                hub.ownerImages.remove(action.component)
                images++
            }
            RowAction.TakeHomeRole -> if (roleJob?.isActive != true) {
                roleJob = scope.launch {
                    val step = roleStep(hub.setup.run())
                    homeHeld = roles.isRoleHeld(RoleManager.ROLE_HOME)
                    step.message?.let { hub.say(context.getString(it)) }
                    step.dialog?.let(roleDialog::launch)
                }
            }
            RowAction.TurnOnService -> if (serviceJob?.isActive != true) {
                serviceJob = scope.launch {
                    if (!hub.overlaySetup.turnOn()) context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
            is RowAction.SwitchGameAssistant -> if (assistantJob?.isActive != true) {
                assistantJob = scope.launch {
                    val done = hub.switchGameAssistant(action.on)
                    if (!done) hub.say(context.getString(R.string.settings_game_assistant_failed))
                    if (done && !action.on) hub.say(context.getString(R.string.settings_game_assistant_restart))
                }
            }
            else -> hub.store.update { it.after(action) }
        }
    }

    hub.ActionHandler { action ->
        val handled = handle(action, current, rows)
        focus = handled.focus
        handled.run?.let(::run)
        handled.outcome
    }

    val entries = Section.entries.map { MenuEntry(stringResource(it.title), rememberVectorPainter(it.glyph)) }
    MenuPage(
        title = stringResource(R.string.settings_title),
        entries = entries,
        selected = current.entry,
        onSelect = {
            val to = MenuFocus(it)
            if (to != current) {
                focus = to
                hub.report(Outcome.Moved)
            }
        },
        heading = entries[current.entry].label,
        legend = legend(current, rows).map { hub.legendEntry(it.action, stringResource(it.text)) },
    ) {
        if (section == Section.Hidden && rows.isEmpty()) {
            if (lists != null) {
                Label(
                    stringResource(R.string.settings_hidden_none),
                    Type.Secondary,
                    color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha),
                )
            }
        } else {
            key(section) {
                RowList(
                    hub,
                    rows,
                    current.row.takeIf { current.inContent },
                    onHold = { index ->
                        val to = MenuFocus(current.entry, true, index)
                        focus = to
                        if (to != current) hub.report(Outcome.Moved)
                    },
                ) { index ->
                    val to = MenuFocus(current.entry, true, index)
                    val action = rows[index].confirm
                    focus = to
                    if (action != null) {
                        run(action)
                        hub.report(Outcome.Confirmed)
                    } else if (to != current) {
                        hub.report(Outcome.Moved)
                    }
                }
            }
        }
    }
}

/**
 * Tells whether the touch on a row lasts as long as a long press. The row reads it when its tap arrives: the row
 * of the design has no long press of its own.
 */
private class Hold {
    var long = false
}

private fun Modifier.watchHold(hold: Hold): Modifier = pointerInput(hold) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        hold.long = false
        var released = false
        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            waitForUpOrCancellation(PointerEventPass.Initial)
            released = true
        }
        if (!released) {
            hold.long = true
            waitForUpOrCancellation(PointerEventPass.Initial)
        }
    }
}

/** A tap runs [onClick]. A tap that lasts as long as a long press runs [onHold] instead. */
@Composable
private fun ColumnScope.RowList(hub: Hub, rows: List<SettingsRow>, focused: Int?, onHold: (Int) -> Unit, onClick: (Int) -> Unit) {
    val hold = remember { Hold() }
    val list = rememberLazyListState()
    if (focused != null) KeepInView(list, focused, Sizes.ListFade)
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth().bleed(RingBleed).scrollThumb(list).listFade(list),
        state = list,
        contentPadding = PaddingValues(RingBleed),
        verticalArrangement = Arrangement.spacedBy(Sizes.ContentGap),
    ) {
        itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
            OptionRow(
                label = row.label.text(),
                focused = index == focused,
                onClick = { if (hold.long) onHold(index) else onClick(index) },
                modifier = Modifier.fillMaxWidth().watchHold(hold),
                value = row.value?.text(),
                icon = row.icon?.let { hub.appIcon(it) ?: NoIcon },
                trailing = row.switch?.let { on -> { Switch(on) } },
            )
        }
    }
}

@Composable
private fun RowText.text(): String = when (this) {
    is RowText.Res -> stringResource(id)
    is RowText.Plain -> text
}

private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val edge = by.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + 2 * edge,
            maxWidth = constraints.maxWidth + 2 * edge,
            minHeight = constraints.minHeight + 2 * edge,
            maxHeight = constraints.maxHeight + 2 * edge,
        ),
    )
    layout(placeable.width - 2 * edge, placeable.height - 2 * edge) { placeable.place(-edge, -edge) }
}
