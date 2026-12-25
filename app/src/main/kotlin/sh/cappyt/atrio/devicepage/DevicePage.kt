package sh.cappyt.atrio.devicepage

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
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
import sh.cappyt.atrio.design.CurveColumn
import sh.cappyt.atrio.design.CurveEditor
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.HeldPlace
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.ListPanel
import sh.cappyt.atrio.design.ListPanelRow
import sh.cappyt.atrio.design.MenuEntry
import sh.cappyt.atrio.design.MenuPage
import sh.cappyt.atrio.design.OptionRow
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.SegmentedControl
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.SliderRow
import sh.cappyt.atrio.design.Switch
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.ValueRow
import sh.cappyt.atrio.design.listFade
import sh.cappyt.atrio.design.rememberSliderHold
import sh.cappyt.atrio.design.scrollThumb
import sh.cappyt.atrio.device.ButtonFunctions
import sh.cappyt.atrio.device.DeviceFunctionTable
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.FanCurve
import sh.cappyt.atrio.device.FunctionControl
import sh.cappyt.atrio.device.StickColour
import sh.cappyt.atrio.device.TvMode
import sh.cappyt.atrio.device.VendorModes
import sh.cappyt.atrio.device.cpuLimitText
import sh.cappyt.atrio.device.gpuLimitText
import sh.cappyt.atrio.device.powerText
import sh.cappyt.atrio.driver.EqualizerRules
import sh.cappyt.atrio.driver.GyroConfig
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
        Section.Sticks -> Glyphs.Ring
        Section.Mouse -> Glyphs.Pointer
        Section.Screen -> Glyphs.Screen
        Section.Tv -> Glyphs.Tv
        Section.Sound -> Glyphs.Wave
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

/**
 * A slider of the page: its last place, the place that it shows during a move, and the write of a place. [percents] is the
 * percent of each place. Without it, a place is a share of the last one.
 */
private class PageSlider(
    val last: Int,
    val held: HeldPlace,
    val place: () -> Int?,
    val percents: List<Int>? = null,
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
private fun <T : Any> rememberSlider(control: FunctionControl<T>, percents: List<Int>? = null): PageSlider {
    val value by control.state.collectAsState()
    val values = control.function.values
    return PageSlider(values.lastIndex, rememberSliderHold(value?.let(control.function::indexOf)), control::place, percents) {
        control.set(values[it])
    }
}

/** A slider of the dead zones and of the mouse speeds: its values are percents. */
@Composable
private fun rememberPercentSlider(control: FunctionControl<Int>) = rememberSlider(control, control.function.values)

@Composable
private fun rememberGyroSlider(gyro: GyroAccess, control: Control, percents: List<Int>): PageSlider {
    val config by gyro.state.collectAsState()
    val field = checkNotNull(gyroField(control))
    return PageSlider(field.last, rememberSliderHold(config?.let(field.place)), { gyro.state.value?.let(field.place) }, percents) { place ->
        gyro.state.value?.let { gyro.set(field.set(it, place)) }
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
    Control.SwapFile -> swapFile
    Control.FanCurve -> fanCurve
    Control.SlowCharge -> slowCharge
    Control.ButtonM1 -> buttonM1
    Control.ButtonM2 -> buttonM2
    Control.ButtonBack -> buttonBack
    Control.LeftStickZone -> leftStickZone
    Control.RightStickZone -> rightStickZone
    Control.L2Zone -> l2Zone
    Control.R2Zone -> r2Zone
    Control.MouseMode -> mouse
    Control.MouseSpeed -> mouseSpeed
    Control.MouseScroll -> mouseScroll
    Control.MouseStick -> mouseStick
    Control.KeepAwake -> keepAwake
    Control.ForceLandscape -> forceLandscape
    Control.NetworkSpeed -> networkSpeed
    Control.Vibration -> vibration
    Control.Equalizer -> equalizer
    Control.EqualizerPreset -> equalizerPreset
    Control.EqualizerCurve -> equalizerCurve
    Control.TvMode -> tvMode
    Control.ProcessLimit -> processLimit
    Control.TvLandscape -> tvLandscape
    Control.TvScreenOff -> tvScreenOff
    Control.TvAwake -> tvAwake
    Control.TvAudio -> tvAudio
    Control.UltraBlack -> ultraBlack
    Control.HideHomeBar -> hideHomeBar
    Control.ChargeFan -> chargeFan
    Control.BootMusic -> bootMusic
    Control.SticksOff -> sticksOff
    Control.SmartCurve, Control.ControllerTest, Control.KeyMapping, Control.ControllerSettings, Control.Calibration,
    Control.GyroOn, Control.GyroButton, Control.GyroStick, Control.GyroSensitivity, Control.GyroDeadZone,
    -> null
}

private fun DeviceFunctions.switchOf(control: Control): FunctionControl<Boolean>? = when (control) {
    Control.LedsOn -> ledsOn
    Control.ChargeLimit -> chargeLimit
    Control.ChargeSeparation -> chargeSeparation
    Control.SwapFile -> swapFile
    Control.SlowCharge -> slowCharge
    Control.MouseMode -> mouse
    Control.KeepAwake -> keepAwake
    Control.ForceLandscape -> forceLandscape
    Control.NetworkSpeed -> networkSpeed
    Control.Equalizer -> equalizer
    Control.TvLandscape -> tvLandscape
    Control.TvScreenOff -> tvScreenOff
    Control.TvAwake -> tvAwake
    Control.TvAudio -> tvAudio
    Control.UltraBlack -> ultraBlack
    Control.HideHomeBar -> hideHomeBar
    Control.ChargeFan -> chargeFan
    Control.BootMusic -> bootMusic
    Control.SticksOff -> sticksOff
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
    var missing by remember { mutableStateOf(hub.missingVendorApps()) }
    var hidden by remember { mutableStateOf(hub.missingControls()) }
    LifecycleResumeEffect(hub) {
        missing = hub.missingVendorApps()
        hidden = hub.missingControls()
        hub.gyro.refresh()
        onPauseOrDispose {}
    }
    val driver by hub.driverWorks.collectAsState()
    val preset by functions.equalizerPreset.state.collectAsState()
    val shown = Shown(missing, driver, ownCurve = preset == OWN_PRESET, hidden = hidden)
    val visible = sections(shown)
    val section = Section.entries[skipHidden(focus, focus, shown).entry.coerceIn(Section.entries.indices)]
    val rows = controls(section, shown)
    var curve by remember { mutableStateOf<CurveState?>(null) }
    // The answer with the focus, while the page asks about the Back button: 0 keeps it.
    var backQuestion by remember { mutableStateOf<Int?>(null) }
    val gyroConfig by hub.gyro.state.collectAsState()
    val service by hub.overlayConnected.collectAsState()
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
        skipHidden(focus, focus, shown),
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
        Control.LeftStickZone to rememberPercentSlider(functions.leftStickZone),
        Control.RightStickZone to rememberPercentSlider(functions.rightStickZone),
        Control.L2Zone to rememberPercentSlider(functions.l2Zone),
        Control.R2Zone to rememberPercentSlider(functions.r2Zone),
        Control.MouseSpeed to rememberPercentSlider(functions.mouseSpeed),
        Control.MouseScroll to rememberPercentSlider(functions.mouseScroll),
        Control.GyroSensitivity to rememberGyroSlider(hub.gyro, Control.GyroSensitivity, GyroConfig.Sensitivities),
        Control.GyroDeadZone to rememberGyroSlider(hub.gyro, Control.GyroDeadZone, GyroConfig.DeadZones),
    )

    val cannotOpen = stringResource(R.string.devicepage_cannot_open)

    val mouseNeedsOff = stringResource(R.string.parity_mouse_needs_off)
    val notChanged = stringResource(R.string.parity_not_changed)

    fun write(state: CurveState) {
        when (state.kind) {
            CurveKind.Fan -> functions.fanCurve.set(FanCurve(state.values))
            CurveKind.Equalizer -> functions.equalizerCurve.set(state.values)
        }
    }

    fun change(next: CurveState?) {
        if (next != null && next.values != curve?.values) write(next)
        curve = next
    }

    fun open(control: Control) {
        val kind = CurveKind.entries.firstOrNull { it.control == control }
        if (kind != null) {
            curve = CurveState(
                kind,
                when (kind) {
                    CurveKind.Fan -> (functions.fanCurve.pending ?: functions.fanCurve.state.value)?.shares
                    CurveKind.Equalizer -> functions.equalizerCurve.pending ?: functions.equalizerCurve.state.value
                } ?: kind.default,
            )
            return
        }
        val screen = vendorScreen(control) ?: return
        if (screen.throughRoot) {
            scope.launch { if (!startWorked(hub.root.run(screen.command, StartLimit))) hub.say(cannotOpen) }
        } else if (!startScreen(context, screen)) {
            hub.say(cannotOpen)
        }
    }

    fun stepGyro(control: Control, direction: Int) {
        val field = gyroField(control) ?: return
        val config = hub.gyro.state.value
        if (config == null) {
            hub.say(notChanged)
            return
        }
        hub.gyro.set(field.set(config, (field.place(config) + direction).coerceIn(0, field.last)))
    }

    fun step(control: Control, direction: Int) {
        val slider = sliders[control]
        when {
            slider != null -> slider.step(direction)
            gyroField(control) != null -> stepGyro(control, direction)
            // Without its function, the button no longer leaves an app: the owner confirms the first step.
            control == Control.ButtonBack && functions.buttonBack.place() == 0 -> if (direction > 0) backQuestion = 0
            else -> functions.of(control)?.step(direction)
        }
    }

    fun flip(control: Control) {
        when {
            control == Control.GyroOn -> stepGyro(control, if (hub.gyro.state.value?.on == true) -1 else 1)
            control == Control.MouseMode && functions.mouse.place() != 1 && !hub.mouseUsable.value -> hub.say(mouseNeedsOff)
            else -> functions.switchOf(control)?.let(::toggle)
        }
    }

    fun answerBack(change: Boolean) {
        backQuestion = null
        if (change) functions.buttonBack.step(1)
    }

    fun run(run: Run) {
        when (run) {
            is Run.Step -> step(run.control, run.direction)
            is Run.Toggle -> flip(run.control)
            is Run.Open -> open(run.control)
        }
    }

    fun state(control: Control): ControlState {
        sliders[control]?.let { slider ->
            val place = slider.place()
            return ControlState(place, slider.last, enabled = control != Control.FanSpeed || fanSpeedEnabled(functions.fanMode.state.value), readable = place != null)
        }
        gyroField(control)?.let { field ->
            val place = hub.gyro.state.value?.let(field.place)
            return ControlState(place, field.last, readable = place != null)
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
        val asked = backQuestion
        val open = curve
        if (asked != null) {
            when (action) {
                Action.MoveUp, Action.MoveDown -> {
                    val to = if (action == Action.MoveUp) 0 else 1
                    backQuestion = to
                    if (to != asked) Outcome.Moved else Outcome.Silent
                }
                Action.Confirm -> {
                    answerBack(asked == 1)
                    Outcome.Confirmed
                }
                Action.Back -> {
                    answerBack(false)
                    Outcome.Closed
                }
                else -> Outcome.Silent
            }
        } else if (open != null) {
            val handled = handleCurve(action, open)
            change(handled.state)
            handled.outcome
        } else if (inCommands) {
            commandAct(action)
        } else if (inProfiles) {
            profilesApply(handleProfiles(action, ProfilesState(focus, profileSession), profileEntries, openEntry))
        } else {
            val handled = handle(action, current, ::state, shown)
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
        curve != null -> listOf(Action.Secondary to R.string.parity_default, Action.Back to R.string.devicepage_legend_back)
        inCommands -> commandLegend(CommandsState(current, editor), tiles).map { it.action to it.text }
        inProfiles -> profilesLegend(profilesState, profileEntries.size).map { it.action to it.text }
        else -> legend(current, shown).map { it.action to it.text }
    }

    val entries = visible.map { MenuEntry(stringResource(it.title), rememberVectorPainter(it.glyph)) }
    Box(Modifier.fillMaxSize()) {
        MenuPage(
            title = stringResource(R.string.hub_device_title),
            entries = entries,
            selected = visible.indexOf(section),
            onSelect = {
                val to = MenuFocus(visible[it].ordinal)
                if (to != current || editor != null || profileSession != null || curve != null) {
                    focus = to
                    editor = null
                    curve = null
                    profileSession = null
                    hub.report(Outcome.Moved)
                }
            },
            // The editor of a profile has its own header, over the heading row.
            heading = when {
                inProfiles && profileSession != null -> ""
                else -> curve?.let { stringResource(it.kind.control.label) } ?: stringResource(section.title)
            },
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
            } else if (curve != null) {
                curve?.let { state ->
                    CurveEditor(
                        columns = curveColumns(state),
                        selected = state.column,
                        onTouch = { column, share, first -> curve?.let { change(it.touched(column, share, first)) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                if (!service && rows.any { it.driver }) Line(stringResource(R.string.parity_needs_service))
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
                            gyroField(control) != null -> GyroItem(control, gyroConfig, focused, ::touch) { direction ->
                                if (control.kind == Kind.Switch) flip(control) else stepGyro(control, direction)
                            }
                            control.kind == Kind.Choice -> ChoiceItem(functions, control, focused) { direction ->
                                touch(control) { step(control, direction) }
                            }
                            control.kind == Kind.Switch -> SwitchItem(hub, functions, control, focused) { touch(control) { flip(control) } }
                            else -> FunctionItem(functions, control, focused, ::touch)
                        }
                    }
                }
            }
        }
        backQuestion?.let { focused ->
            BackQuestion(focused, onAnswer = {
                answerBack(it == 1)
                hub.report(Outcome.Confirmed)
            }, onOutside = {
                answerBack(false)
                hub.report(Outcome.Closed)
            })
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
        Control.SwapFile -> R.string.parity_swap_file
        Control.FanCurve -> R.string.parity_fan_curve
        Control.SlowCharge -> R.string.parity_slow_charge
        Control.ButtonM1 -> R.string.parity_button_m1
        Control.ButtonM2 -> R.string.parity_button_m2
        Control.ButtonBack -> R.string.parity_button_back
        Control.LeftStickZone -> R.string.parity_left_stick_zone
        Control.RightStickZone -> R.string.parity_right_stick_zone
        Control.L2Zone -> R.string.parity_l2_zone
        Control.R2Zone -> R.string.parity_r2_zone
        Control.Calibration -> R.string.parity_calibration
        Control.GyroOn -> R.string.parity_gyro
        Control.GyroButton -> R.string.parity_gyro_button
        Control.GyroStick -> R.string.parity_gyro_stick
        Control.GyroSensitivity -> R.string.parity_gyro_sensitivity
        Control.GyroDeadZone -> R.string.parity_gyro_dead_zone
        Control.MouseMode -> R.string.parity_mouse_mode
        Control.MouseSpeed -> R.string.parity_mouse_speed
        Control.MouseScroll -> R.string.parity_mouse_scroll
        Control.MouseStick -> R.string.parity_mouse_stick
        Control.KeepAwake -> R.string.parity_keep_awake
        Control.ForceLandscape -> R.string.parity_force_landscape
        Control.NetworkSpeed -> R.string.parity_network_speed
        Control.Vibration -> R.string.parity_vibration
        Control.Equalizer -> R.string.parity_equalizer
        Control.EqualizerPreset -> R.string.parity_equalizer_preset
        Control.EqualizerCurve -> R.string.parity_equalizer_curve
        Control.TvMode -> R.string.parity_tv_mode
        Control.ProcessLimit -> R.string.parity_process_limit
        Control.TvLandscape -> R.string.parity_tv_landscape
        Control.TvScreenOff -> R.string.parity_tv_screen_off
        Control.TvAwake -> R.string.parity_tv_awake
        Control.TvAudio -> R.string.parity_tv_audio
        Control.UltraBlack -> R.string.parity_ultra_black
        Control.HideHomeBar -> R.string.parity_hide_home_bar
        Control.ChargeFan -> R.string.parity_charge_fan
        Control.BootMusic -> R.string.parity_boot_music
        Control.SticksOff -> R.string.parity_sticks_off
    }

/** The preset of the equalizer that is the curve of the owner. */
private const val OWN_PRESET = 7

@Composable
private fun curveColumns(state: CurveState): List<CurveColumn> {
    val kind = state.kind
    fun share(value: Int) = (value - kind.lowest).toFloat() / (kind.highest - kind.lowest)
    return state.values.mapIndexed { index, value ->
        CurveColumn(
            value = if (kind == CurveKind.Fan) stringResource(R.string.devicepage_percent, value) else value.toString(),
            label = when (kind) {
                CurveKind.Fan -> "${FanCurve.Degrees[index]}°"
                CurveKind.Equalizer -> EqualizerRules.Frequencies[index].let { if (it < 1000) "$it" else "${it / 1000}k" }
            },
            share = share(value),
            zero = share(0),
        )
    }
}

/** The name of a button of the gamepad, by its name in the Controller Driver. */
@Composable
private fun gamepadText(name: String): String = when (name) {
    "UP" -> stringResource(R.string.scheme_dpad, stringResource(R.string.scheme_up))
    "DOWN" -> stringResource(R.string.scheme_dpad, stringResource(R.string.scheme_down))
    "LEFT" -> stringResource(R.string.scheme_dpad, stringResource(R.string.scheme_left))
    "RIGHT" -> stringResource(R.string.scheme_dpad, stringResource(R.string.scheme_right))
    else -> name
}

@Composable
private fun functionText(code: Int, default: Int): String = when (code) {
    default -> stringResource(R.string.parity_default)
    ButtonFunctions.None -> stringResource(R.string.parity_none)
    ButtonFunctions.Home -> "Home"
    ButtonFunctions.Back -> stringResource(R.string.parity_function_back)
    ButtonFunctions.Recents -> stringResource(R.string.parity_recents)
    ButtonFunctions.Mode -> "Mode"
    else -> ButtonFunctions.Gamepad[code]?.let { gamepadText(it) } ?: code.toString()
}

private val PresetNames = listOf(
    R.string.parity_preset_flat, R.string.parity_preset_bass, R.string.parity_preset_soft, R.string.parity_preset_lively,
    R.string.parity_preset_clear, R.string.parity_preset_treble, R.string.parity_preset_own,
)

/** A row with one value of a long list. */
@Composable
private fun ChoiceItem(functions: DeviceFunctions, control: Control, focused: Boolean, onStep: (Int) -> Unit) {
    val text = when (control) {
        Control.EqualizerPreset -> {
            val preset by functions.equalizerPreset.state.collectAsState()
            preset?.let { PresetNames.getOrNull(it - 1) }?.let { stringResource(it) }
        }
        Control.TvMode -> {
            val mode by functions.tvMode.state.collectAsState()
            mode?.let { tvModeText(it) }
        }
        Control.ProcessLimit -> {
            val limit by functions.processLimit.state.collectAsState()
            when (limit) {
                -1 -> stringResource(R.string.parity_default)
                0 -> stringResource(R.string.parity_none)
                else -> limit?.toString()
            }
        }
        else -> {
            val button = when (control) {
                Control.ButtonM1 -> functions.buttonM1
                Control.ButtonM2 -> functions.buttonM2
                else -> functions.buttonBack
            }
            val code by button.state.collectAsState()
            code?.let { functionText(it, button.function.values.first()) }
        }
    }
    val line = when (control) {
        Control.TvMode -> R.string.parity_tv_mode_line
        Control.ProcessLimit -> R.string.parity_process_limit_line
        else -> null
    }
    Column {
        ValueRow(stringResource(control.label), text ?: "-", focused, { onStep(-1) }, { onStep(1) }, Modifier.fillMaxWidth())
        line?.let { Line(stringResource(it)) }
    }
}

@Composable
private fun tvModeText(place: Int): String? {
    if (place !in TvMode.All.indices) return null
    val mode = TvMode.All[place] ?: return stringResource(R.string.parity_tv_auto)
    return "${mode.height}p, ${mode.hertz} Hz" + if (mode.rds) " (RDS)" else ""
}

/** The rows of the gyroscope that are not sliders. The Controller Driver stores them, and not a settings key. */
@Composable
private fun GyroItem(
    control: Control,
    config: GyroConfig?,
    focused: Boolean,
    touch: (Control, (() -> Unit)?) -> Unit,
    onStep: (Int) -> Unit,
) {
    val label = stringResource(control.label)
    when (control) {
        Control.GyroOn -> Column {
            OptionRow(label, focused, { touch(control) { onStep(1) } }, Modifier.fillMaxWidth()) { Switch(config?.on == true) }
            Line(stringResource(R.string.parity_gyro_line))
        }
        Control.GyroButton -> ValueRow(
            label, config?.let { gamepadText(it.safe().button) } ?: "-", focused,
            { touch(control) { onStep(-1) } }, { touch(control) { onStep(1) } }, Modifier.fillMaxWidth(),
        )
        else -> {
            val selected = config?.let { if (it.rightStick) 1 else 0 } ?: -1
            val options = listOf(stringResource(R.string.scheme_left), stringResource(R.string.scheme_right))
            Card(Modifier.fillMaxWidth(), label) {
                SegmentedControl(
                    options, selected, focused,
                    { if (it == selected) touch(control, null) else touch(control) { onStep(it - selected) } },
                    Modifier.padding(top = RingBleed).fillMaxWidth(),
                )
            }
        }
    }
}

/** A switch with the line that says when it cannot work. */
@Composable
private fun SwitchItem(hub: Hub, functions: DeviceFunctions, control: Control, focused: Boolean, onClick: () -> Unit) {
    val switch = functions.switchOf(control) ?: return
    val service by hub.overlayConnected.collectAsState()
    val usable by hub.mouseUsable.collectAsState()
    val held by hub.equalizerHeld.collectAsState()
    // A row of the driver has one line for its whole section.
    val needsService = control == Control.KeepAwake || control == Control.Equalizer
    val line = when {
        needsService && !service -> R.string.parity_needs_service
        control == Control.MouseMode -> if (usable) R.string.parity_mouse_line else R.string.parity_mouse_needs_off
        control == Control.KeepAwake -> R.string.parity_keep_awake_line
        control == Control.SwapFile -> R.string.parity_swap_line
        control == Control.UltraBlack -> R.string.parity_ultra_black_line
        control == Control.SticksOff -> R.string.parity_sticks_off_line
        control == Control.Equalizer && held -> R.string.parity_equalizer_held
        control == Control.ChargeLimit -> R.string.devicepage_charge_limit_line
        control == Control.ChargeSeparation -> R.string.devicepage_charge_separation_line
        else -> null
    }
    SwitchRow(control, switch, line, focused, onClick)
}

/** The question before the Back button loses its function. A touch outside the panel keeps it. */
@Composable
private fun BoxScope.BackQuestion(focused: Int, onAnswer: (Int) -> Unit, onOutside: () -> Unit) {
    val outside by rememberUpdatedState(onOutside)
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { outside() } })
    ListPanel(
        rows = listOf(
            ListPanelRow(stringResource(R.string.parity_back_keep), rememberVectorPainter(Glyphs.Left)),
            ListPanelRow(stringResource(R.string.parity_back_change), rememberVectorPainter(Glyphs.Close)),
        ),
        focused = focused,
        onRowClick = onAnswer,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = Sizes.ListPanelEdge, bottom = Sizes.ListPanelEdge),
        title = stringResource(R.string.parity_button_back),
        subtitle = stringResource(R.string.parity_back_question),
    )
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
            if (control == Control.LedHue) {
                (it * StickColour.HueStep).toString()
            } else {
                stringResource(R.string.devicepage_percent, slider.percents?.getOrNull(it) ?: (it * 100 / last))
            }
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
    when {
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
        control == Control.MouseStick -> Segment(control, functions.mouseStick, focused, touch, inCard = true) { stick ->
            stringResource(if (stick == 1) R.string.scheme_right else R.string.scheme_left)
        }
        control == Control.Vibration -> Segment(control, functions.vibration, focused, touch, inCard = true) { strength ->
            stringResource(
                when {
                    strength < 0.4 -> R.string.parity_vibration_light
                    strength < 0.75 -> R.string.parity_vibration_medium
                    strength < 0.95 -> R.string.parity_vibration_strong
                    else -> R.string.parity_vibration_maximum
                },
            )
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
private fun SwitchRow(control: Control, switch: FunctionControl<Boolean>, line: Int?, focused: Boolean, onClick: () -> Unit) {
    val on by switch.state.collectAsState()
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
