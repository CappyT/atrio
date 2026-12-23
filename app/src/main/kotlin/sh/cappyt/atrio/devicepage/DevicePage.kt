package sh.cappyt.atrio.devicepage

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sh.cappyt.atrio.Hub
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Card
import sh.cappyt.atrio.design.ColorRow
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.HeldPlace
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.MenuEntry
import sh.cappyt.atrio.design.MenuPage
import sh.cappyt.atrio.design.OptionRow
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.SegmentedControl
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.SliderRow
import sh.cappyt.atrio.design.Switch
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.listFade
import sh.cappyt.atrio.design.rememberSliderHold
import sh.cappyt.atrio.design.scrollThumb
import sh.cappyt.atrio.device.DeviceFunctionTable
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.FunctionControl
import sh.cappyt.atrio.device.StickColour
import sh.cappyt.atrio.device.VendorModes
import sh.cappyt.atrio.device.cpuLimitText
import sh.cappyt.atrio.device.gpuLimitText
import sh.cappyt.atrio.device.powerText
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusMenu
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEditor
import sh.cappyt.atrio.profiles.ProfileEditorModel
import sh.cappyt.atrio.profiles.view

private val FocusSaver = listSaver<MenuFocus, Any>(
    save = { listOf(it.entry, it.inContent, it.row) },
    restore = { MenuFocus(it[0] as Int, it[1] as Boolean, it[2] as Int) },
)

// The ring of a control draws outside the control: the list is larger than its place by this much, so it does not clip the ring.
internal val RingBleed = Sizes.RowRingGap + Sizes.RowRingWidth

private val LineGap = 4.dp

private val StartLimit = 5.seconds

private val Section.glyph: ImageVector
    get() = when (this) {
        Section.Performance -> Glyphs.Bolt
        Section.Fan -> Glyphs.Fan
        Section.Lights -> Glyphs.Led
        Section.Battery -> Glyphs.Battery
        Section.Controller -> Glyphs.Pad
        Section.Screen -> Glyphs.Screen
        Section.Commands -> Glyphs.Terminal
        Section.AppProfiles -> Glyphs.Sliders
    }

private fun hexColor(digits: String) = Color(0xFF000000 or digits.toLong(16))

/** The place of the value that waits, or of the value of the device. Null for a value that is not in the values. */
private fun <T : Any> FunctionControl<T>.place(): Int? = (pending ?: state.value)?.let(function::indexOf)

private fun toggle(control: FunctionControl<Boolean>) {
    val on = control.pending ?: control.state.value
    control.set(if (on == null) control.function.values.first() else !on)
}

/** A slider of the page: its last place, the place that it shows during a move, and the write of a place. */
private class PageSlider(
    val last: Int,
    val held: HeldPlace,
    val place: () -> Int?,
    private val write: (Int) -> Unit,
) {
    fun set(place: Int) {
        held.move(place)
        write(place)
    }

    fun step(direction: Int) {
        val index = place() ?: return
        val to = (index + direction).coerceIn(0, last)
        held.move(to)
        if (to != index) write(to)
    }
}

@Composable
private fun <T : Any> rememberSlider(control: FunctionControl<T>): PageSlider {
    val value by control.state.collectAsState()
    val values = control.function.values
    return PageSlider(values.lastIndex, rememberSliderHold(value?.let(control.function::indexOf)), control::place) {
        control.set(values[it])
    }
}

/** A slider of the colour of the stick LEDs. A move writes the colour that [colourOf] gives from the colour that waits. */
@Composable
private fun rememberColourSlider(
    control: FunctionControl<String>,
    places: Int,
    placeOf: (String) -> Int,
    colourOf: (String, Int) -> String,
): PageSlider {
    val value by control.state.collectAsState()
    val colour = { control.pending ?: control.state.value }
    return PageSlider(places - 1, rememberSliderHold(value?.let(placeOf)), { colour()?.let(placeOf) }) { place ->
        colour()?.let { control.set(colourOf(it, place)) }
    }
}

private fun DeviceFunctions.of(control: Control): FunctionControl<*>? = when (control) {
    Control.PerformanceMode -> performanceMode
    Control.CpuLimit -> cpuLimit
    Control.GpuLimit -> gpuLimit
    Control.FanMode -> fanMode
    Control.FanSpeed -> fanSpeed
    Control.FanSource -> fanSource
    Control.LedsOn -> ledsOn
    Control.LedColour, Control.LedHue, Control.LedSaturation -> ledColour
    Control.LedBrightness -> ledBrightness
    Control.ChargeLimit -> chargeLimit
    Control.ChargeSeparation -> chargeSeparation
    Control.ControllerStyle -> controllerStyle
    Control.TriggerMode -> triggerMode
    Control.RefreshRate -> refreshRate
    Control.ScreenBrightness -> screenBrightness
    Control.SmartCurve, Control.ControllerTest, Control.KeyMapping, Control.ControllerSettings -> null
}

private fun DeviceFunctions.switchOf(control: Control): FunctionControl<Boolean>? = when (control) {
    Control.LedsOn -> ledsOn
    Control.ChargeLimit -> chargeLimit
    Control.ChargeSeparation -> chargeSeparation
    else -> null
}

private fun startScreen(context: Context, screen: VendorScreen): Boolean = try {
    val intent = Intent().setClassName(screen.packageName, screen.className).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    screen.action?.let(intent::setAction)
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

@Composable
fun DevicePage(hub: Hub) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val functions = hub.functions
    val readings by hub.readings.collectAsState()
    val fanMode by functions.fanMode.state.collectAsState()
    val ledColour by functions.ledColour.state.collectAsState()
    var lastHue by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(ledColour) { ledColour?.let { lastHue = StickColour.lastHue(it, lastHue) } }

    // The start request is read once: a new activity of the Hub has none, and the saved focus stays.
    val start = remember { hub.takeDeviceStart() }
    var focus by rememberSaveable(stateSaver = FocusSaver) {
        mutableStateOf(start?.let { MenuFocus(it.section.ordinal, inContent = true) } ?: MenuFocus())
    }
    val section = Section.entries[focus.entry.coerceIn(Section.entries.indices)]
    var missing by remember { mutableStateOf(hub.missingVendorApps()) }
    LifecycleResumeEffect(hub) {
        missing = hub.missingVendorApps()
        onPauseOrDispose {}
    }
    val rows = controls(section, missing)
    val tiles by hub.commandTiles.tiles.collectAsState()
    var editor by rememberSaveable(stateSaver = EditorSaver) { mutableStateOf<Editor?>(null) }
    val inCommands = section == Section.Commands
    val inProfiles = section == Section.AppProfiles

    val locale = LocalConfiguration.current.locales[0]
    val storedProfiles by remember { hub.store.state.map { it.profiles }.distinctUntilChanged() }
        .collectAsState(hub.store.state.value.profiles)
    val installed by remember { combine(hub.apps.pinned, hub.apps.library, hub.apps.hidden) { a, b, c -> a + b + c } }
        .collectAsState(null)
    val profileEntries = remember(storedProfiles, installed, locale) { profileList(storedProfiles, installed.orEmpty(), locale) }
    var profileSession by remember { mutableStateOf<ProfileSession?>(null) }
    // The editor of the start request opens when the app list is there: its label comes from it.
    var startWaiting by remember { mutableStateOf(start != null) }

    fun openSession(packageName: String, label: String): ProfileSession {
        val existing = hub.store.state.value.profiles[packageName]?.let(ProfileCodec::profile)
        return ProfileSession(packageName, label, ProfileEditorModel.start(hub.profileChoices(), hub.profileStart(), existing))
    }
    LaunchedEffect(installed) {
        val apps = installed
        if (start != null && startWaiting && apps != null) {
            profileSession = openSession(start.packageName, appLabel(apps, start.packageName, locale))
            startWaiting = false
        }
    }

    val current = FocusMenu.clamp(
        focus,
        Section.entries.size,
        when {
            inCommands -> commandRows(tiles)
            inProfiles -> profileEntries.size
            else -> rows.size
        },
    )

    val typing = editor?.typing == true
    DisposableEffect(typing) {
        hub.holdTextFocus(typing)
        onDispose { hub.holdTextFocus(false) }
    }

    val sliders = mapOf(
        Control.FanSpeed to rememberSlider(functions.fanSpeed),
        Control.LedHue to rememberColourSlider(
            functions.ledColour, StickColour.HuePlaces, { StickColour.huePlace(it, lastHue) }, StickColour::withHue,
        ),
        Control.LedSaturation to rememberColourSlider(
            functions.ledColour, StickColour.SaturationPlaces, StickColour::saturationPlace,
            { colour, place ->
                lastHue = StickColour.lastHue(colour, lastHue)
                StickColour.withSaturation(colour, place, lastHue)
            },
        ),
        Control.LedBrightness to rememberSlider(functions.ledBrightness),
        Control.ScreenBrightness to rememberSlider(functions.screenBrightness),
    )

    val cannotOpen = stringResource(R.string.devicepage_cannot_open)

    fun open(control: Control) {
        val screen = vendorScreen(control) ?: return
        if (screen.throughRoot) {
            scope.launch { if (!startWorked(hub.root.run(screen.command, StartLimit))) hub.say(cannotOpen) }
        } else if (!startScreen(context, screen)) {
            hub.say(cannotOpen)
        }
    }

    fun run(run: Run) {
        when (run) {
            is Run.Step -> sliders[run.control]?.step(run.direction) ?: functions.of(run.control)?.step(run.direction)
            is Run.Toggle -> functions.switchOf(run.control)?.let(::toggle)
            is Run.Open -> open(run.control)
        }
    }

    fun state(control: Control): ControlState {
        sliders[control]?.let { slider ->
            val place = slider.place()
            return ControlState(place, slider.last, enabled = control != Control.FanSpeed || fanSpeedEnabled(functions.fanMode.state.value), readable = place != null)
        }
        val function = functions.of(control) ?: return ControlState(null, -1)
        return ControlState(
            index = function.place(),
            readable = (function.pending ?: function.state.value) != null,
            last = function.function.values.lastIndex,
            enabled = control != Control.FanSpeed || fanSpeedEnabled(functions.fanMode.state.value),
        )
    }

    /** Runs [action] in the commands section, from the state that [from] gives. */
    fun commandAct(action: Action, from: (CommandsState) -> CommandsState = { it }): Outcome {
        val store = hub.commandTiles
        val handled = handleCommands(action, from(CommandsState(focus, editor)), store.tiles.value, store::save, store::remove)
        focus = handled.state.focus
        editor = handled.state.editor
        handled.message?.let { hub.say(context.getString(it.text)) }
        return handled.outcome
    }

    /** Runs the result of the section "App profiles": the focus, the editor and the store. */
    fun profilesApply(handled: ProfilesHandled): Outcome {
        focus = handled.state.focus
        profileSession = handled.state.session
        when (val effect = handled.effect) {
            is ProfilesEffect.Save -> {
                hub.saveProfile(effect.packageName, effect.profile)
                // The store takes the save off the main thread: the row is looked up in the list with the profile in it.
                val stored = hub.store.state.value.profiles + (effect.packageName to ProfileCodec.text(effect.profile))
                val saved = profileList(stored, installed.orEmpty(), locale)
                focus = focus.copy(inContent = true, row = profileRow(saved, effect.packageName))
            }
            is ProfilesEffect.Remove -> hub.removeProfile(effect.packageName)
            null -> Unit
        }
        return handled.outcome
    }

    val openEntry: (ProfileEntry) -> ProfileSession = { openSession(it.packageName, it.label) }

    hub.ActionHandler { action ->
        if (inCommands) {
            commandAct(action)
        } else if (inProfiles) {
            profilesApply(handleProfiles(action, ProfilesState(focus, profileSession), profileEntries, openEntry))
        } else {
            val handled = handle(action, current, ::state, missing)
            focus = handled.focus
            handled.run?.let(::run)
            handled.outcome
        }
    }

    /** A touch on a control gives it the focus. [change] is the change of that touch: null when the touch changes nothing. */
    fun touch(control: Control, change: (() -> Unit)? = null) {
        val to = MenuFocus(current.entry, true, rows.indexOf(control))
        focus = to
        if (change != null) {
            change()
            hub.report(changeOutcome(control))
        } else if (to != current) {
            hub.report(Outcome.Moved)
        }
    }

    val info = when (section) {
        Section.Fan -> headInfo(
            readings.fanSpeed?.let { stringResource(R.string.devicepage_fan_speed, it) },
            readings.cpuTemperature?.let { stringResource(R.string.devicepage_cpu_temperature, it.roundToInt()) },
        )
        Section.Battery -> headInfo(
            readings.battery?.let { stringResource(R.string.devicepage_percent, it.level) },
            readings.power?.let { powerText(it, LocalConfiguration.current.locales[0]) },
        )
        else -> null
    }

    val commandTouch: ((CommandsState) -> CommandsState, Action) -> Unit = { from, action -> hub.report(commandAct(action, from)) }
    val profilesState = ProfilesState(current, profileSession)
    val items = when {
        inCommands -> commandLegend(CommandsState(current, editor), tiles).map { it.action to it.text }
        inProfiles -> profilesLegend(profilesState, profileEntries.size).map { it.action to it.text }
        else -> legend(current, missing).map { it.action to it.text }
    }

    val entries = Section.entries.map { MenuEntry(stringResource(it.title), rememberVectorPainter(it.glyph)) }
    Box(Modifier.fillMaxSize()) {
        MenuPage(
            title = stringResource(R.string.hub_device_title),
            entries = entries,
            selected = current.entry,
            onSelect = {
                val to = MenuFocus(it)
                if (to != current || editor != null || profileSession != null) {
                    focus = to
                    editor = null
                    profileSession = null
                    hub.report(Outcome.Moved)
                }
            },
            // The editor of a profile has its own header, over the heading row.
            heading = if (inProfiles && profileSession != null) "" else entries[current.entry].label,
            legend = items.map { (action, text) -> hub.legendEntry(action, stringResource(text)) },
            info = info,
        ) {
            val open = editor
            if (inProfiles) {
                val session = profileSession
                when {
                    startWaiting -> Unit
                    session == null -> ProfileList(hub, profileEntries, current.row.takeIf { current.inContent }) { row ->
                        hub.report(profilesApply(profilesState.tapRow(row, profileEntries, openEntry)))
                    }
                    else -> {
                        val serviceOn by hub.overlayConnected.collectAsState()
                        val texts = remember(session.label) { hub.profileTexts(session.label) }
                        ProfileEditor(
                            state = session.state.view(texts, serviceOn),
                            legendEntry = { action, text -> hub.legendEntry(action, text) },
                            onChange = { row, step -> hub.report(profilesApply(profilesState.tapChange(row, step))) },
                            onConfirm = { row -> hub.report(profilesApply(profilesState.tapConfirm(row))) },
                            modifier = Modifier.weight(1f).overHeading(),
                            titleStyle = Type.SectionTitle,
                            tagStyle = Type.Label,
                        )
                    }
                }
            } else if (inCommands) {
                key(open != null) {
                    if (open == null) {
                        CommandList(CommandsState(current), tiles, commandTouch)
                    } else {
                        CommandEditor(
                            editor = open,
                            output = tiles.firstOrNull { it.id == open.id }?.output.orEmpty(),
                            change = { change -> editor = editor?.let(change) },
                            touch = { change, action -> commandTouch({ it.copy(editor = it.editor?.let(change)) }, action) },
                        )
                    }
                }
            } else {
                key(section) {
                    RowList(rows.size, current.row.takeIf { current.inContent }, key = { rows[it].name }) { index, focused ->
                        val control = rows[index]
                        val slider = sliders[control]
                        when {
                            slider != null -> {
                                val enabled = control != Control.FanSpeed || fanSpeedEnabled(fanMode)
                                val track = when (control) {
                                    Control.LedHue -> StickColour.hueTrack().map(::hexColor)
                                    Control.LedSaturation -> ledColour?.let { StickColour.saturationTrack(it, lastHue).map(::hexColor) }
                                    else -> null
                                }
                                Slider(control, slider, focused, enabled, track) { place ->
                                    if (enabled) touch(control) { slider.set(place) } else touch(control)
                                }
                            }
                            control.kind == Kind.Row -> OptionRow(
                                stringResource(control.label),
                                focused,
                                onClick = { touch(control) { open(control) } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            else -> FunctionItem(functions, control, focused, ::touch)
                        }
                    }
                }
            }
        }
        val asked = editor
        val answer = asked?.question
        if (asked != null && answer != null) {
            RemoveQuestion(
                name = tiles.firstOrNull { it.id == asked.id }?.name.orEmpty(),
                focused = answer,
                onAnswer = { to -> commandTouch({ it.copy(editor = it.editor?.copy(question = to)) }, Action.Confirm) },
                onOutside = { commandTouch({ it }, Action.Back) },
            )
        }
    }
}

private val Control.label: Int
    get() = when (this) {
        Control.CpuLimit -> R.string.devicepage_cpu_limit
        Control.GpuLimit -> R.string.devicepage_gpu_limit
        Control.FanSpeed -> R.string.devicepage_custom_speed
        Control.FanSource -> R.string.devicepage_fan_source
        Control.SmartCurve -> R.string.devicepage_smart_curve
        Control.LedsOn -> R.string.devicepage_leds
        Control.LedColour -> R.string.devicepage_led_colour
        Control.LedHue -> R.string.devicepage_led_hue
        Control.LedSaturation -> R.string.devicepage_led_saturation
        Control.LedBrightness -> R.string.devicepage_led_brightness
        Control.ChargeLimit -> R.string.devicepage_charge_limit
        Control.ChargeSeparation -> R.string.devicepage_charge_separation
        Control.ControllerStyle -> R.string.devicepage_style
        Control.TriggerMode -> R.string.devicepage_triggers
        Control.ControllerTest -> R.string.devicepage_controller_test
        Control.KeyMapping -> R.string.devicepage_key_mapping
        Control.ControllerSettings -> R.string.devicepage_controller_settings
        Control.ScreenBrightness -> R.string.devicepage_screen_brightness
        Control.PerformanceMode -> R.string.devicepage_section_performance
        Control.FanMode -> R.string.devicepage_section_fan
        Control.RefreshRate -> R.string.devicepage_section_screen
    }

/** The rows of a section, with the row [focused] in view. */
@Composable
internal fun ColumnScope.RowList(count: Int, focused: Int?, key: (Int) -> Any, item: @Composable (Int, Boolean) -> Unit) {
    val list = rememberLazyListState()
    if (focused != null) KeepInView(list, focused, Sizes.ListFade)
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth().bleed(RingBleed).scrollThumb(list).listFade(list),
        state = list,
        contentPadding = PaddingValues(RingBleed),
        verticalArrangement = Arrangement.spacedBy(Sizes.ContentGap),
    ) {
        items(count, key = key) { index -> item(index, index == focused) }
    }
}

@Composable
private fun Slider(
    control: Control,
    slider: PageSlider,
    focused: Boolean,
    enabled: Boolean,
    track: List<Color>?,
    onPlace: (Int) -> Unit,
) {
    val last = slider.last
    SliderRow(
        label = stringResource(control.label),
        value = slider.held.shown?.let {
            if (control == Control.LedHue) (it * StickColour.HueStep).toString() else stringResource(R.string.devicepage_percent, it * 100 / last)
        } ?: "-",
        place = slider.held.shown,
        last = last,
        focused = focused,
        onPlace = onPlace,
        track = track,
        // The layer of the opacity is larger than the row, so it does not clip the ring.
        modifier = Modifier.fillMaxWidth().bleed(RingBleed).alpha(if (enabled) 1f else Sizes.NoChangeAlpha).padding(RingBleed),
    )
}

@Composable
private fun FunctionItem(functions: DeviceFunctions, control: Control, focused: Boolean, touch: (Control, (() -> Unit)?) -> Unit) {
    val switch = functions.switchOf(control)
    when {
        switch != null -> SwitchRow(control, switch, focused) { touch(control) { toggle(switch) } }
        control == Control.PerformanceMode -> Segment(control, functions.performanceMode, focused, touch) { mode ->
            VendorModes.Performance.text(mode)?.let { stringResource(it) } ?: mode.toString()
        }
        control == Control.CpuLimit -> Segment(control, functions.cpuLimit, focused, touch, inCard = true) { limit ->
            cpuLimitText(LocalContext.current, limit)
        }
        control == Control.GpuLimit -> Segment(control, functions.gpuLimit, focused, touch, inCard = true) { limit ->
            gpuLimitText(LocalContext.current, limit)
        }
        control == Control.FanMode -> Segment(control, functions.fanMode, focused, touch) { mode ->
            VendorModes.Fan.text(mode)?.let { stringResource(it) } ?: mode.toString()
        }
        control == Control.FanSource -> Segment(control, functions.fanSource, focused, touch, inRow = true) { it }
        control == Control.ControllerStyle -> Segment(control, functions.controllerStyle, focused, touch, inCard = true) { style ->
            stringResource(if (style == DeviceFunctionTable.XboxStyle) R.string.devicepage_style_xbox else R.string.devicepage_style_retro)
        }
        control == Control.TriggerMode -> Segment(control, functions.triggerMode, focused, touch, inCard = true) { mode ->
            stringResource(
                when (mode) {
                    0 -> R.string.devicepage_trigger_analog
                    1 -> R.string.devicepage_trigger_digital
                    else -> R.string.devicepage_trigger_both
                },
            )
        }
        control == Control.RefreshRate -> Segment(control, functions.refreshRate, focused, touch) { rate ->
            stringResource(R.string.devicepage_refresh_rate, rate)
        }
        control == Control.LedColour -> {
            val colour by functions.ledColour.state.collectAsState()
            val colours = functions.ledColour.function.values
            val selected = colours.indexOf(colour)
            ColorRow(
                label = stringResource(control.label),
                colors = colours.map(::hexColor),
                selected = selected,
                focused = focused,
                onSelect = { if (it == selected) touch(control, null) else touch(control) { functions.ledColour.set(colours[it]) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * A segmented control of a Device Function. It selects the value of the device, and nothing for a value that is not
 * in the table: a line under the control then shows that value. [inRow] puts the small control in an option row, and
 * [inCard] puts the control in a card with its label.
 */
@Composable
private fun <T : Any> Segment(
    control: Control,
    function: FunctionControl<T>,
    focused: Boolean,
    touch: (Control, (() -> Unit)?) -> Unit,
    inRow: Boolean = false,
    inCard: Boolean = false,
    text: @Composable (T) -> String,
) {
    val value by function.state.collectAsState()
    val values = function.function.values
    val selected = value?.let(function.function::indexOf) ?: -1
    val options = values.map { text(it) }
    val onSelect: (Int) -> Unit = { if (it == selected) touch(control, null) else touch(control) { function.set(values[it]) } }
    Column {
        when {
            inRow -> OptionRow(stringResource(control.label), focused, onClick = { touch(control, null) }, modifier = Modifier.fillMaxWidth()) {
                SegmentedControl(options, selected, focused = false, onSelect = onSelect, small = true)
            }
            inCard -> Card(Modifier.fillMaxWidth(), stringResource(control.label)) {
                // The ring of the control stays clear of the label of the card.
                SegmentedControl(options, selected, focused, onSelect, Modifier.padding(top = RingBleed).fillMaxWidth())
            }
            else -> SegmentedControl(options, selected, focused, onSelect, Modifier.fillMaxWidth())
        }
        value?.takeIf { selected < 0 }?.let { Line(stringResource(R.string.devicepage_device_value, it.toString())) }
    }
}

@Composable
private fun SwitchRow(control: Control, switch: FunctionControl<Boolean>, focused: Boolean, onClick: () -> Unit) {
    val on by switch.state.collectAsState()
    val line = when (control) {
        Control.ChargeLimit -> R.string.devicepage_charge_limit_line
        Control.ChargeSeparation -> R.string.devicepage_charge_separation_line
        else -> null
    }
    Column {
        OptionRow(stringResource(control.label), focused, onClick, Modifier.fillMaxWidth()) { Switch(on == true) }
        line?.let { Line(stringResource(it)) }
    }
}

@Composable
private fun Line(text: String) {
    Label(
        text,
        Type.Caption,
        Modifier.padding(start = Sizes.OptionRowPaddingStart, top = LineGap),
        Palette.Paper.copy(alpha = Sizes.SecondaryAlpha),
    )
}

// A list item has no height limit: an edge with no limit stays as it is.
internal fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val edge = by.roundToPx()
    fun grow(size: Int) = if (size == Constraints.Infinity) size else size + 2 * edge
    val placeable = measurable.measure(
        Constraints(grow(constraints.minWidth), grow(constraints.maxWidth), grow(constraints.minHeight), grow(constraints.maxHeight)),
    )
    layout(placeable.width - 2 * edge, placeable.height - 2 * edge) { placeable.place(-edge, -edge) }
}
