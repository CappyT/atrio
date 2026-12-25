package sh.cappyt.atrio.devicepage

import sh.cappyt.atrio.R
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusMenu
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.root.RootResult

enum class Section(val title: Int) {
    Performance(R.string.devicepage_section_performance),
    Fan(R.string.devicepage_section_fan),
    Lights(R.string.devicepage_section_lights),
    Battery(R.string.devicepage_section_battery),
    Controller(R.string.devicepage_section_controller),
    Sticks(R.string.parity_section_sticks),
    Mouse(R.string.parity_section_mouse),
    Screen(R.string.devicepage_section_screen),
    Tv(R.string.parity_section_tv),
    Sound(R.string.parity_section_sound),
    Commands(R.string.devicepage_section_commands),
    AppProfiles(R.string.profiles_section),
}

/**
 * Left and right change a [Segment], a [Slider], the [Colors] or a [Choice], which shows one value of a long list. Confirm
 * changes a [Switch] and opens a [Row].
 */
enum class Kind { Segment, Slider, Colors, Choice, Switch, Row }

/** The controls of the page, in the order of their sections. Only the driver of Atrio applies a [driver] row. */
enum class Control(val section: Section, val kind: Kind, val driver: Boolean = false) {
    PerformanceMode(Section.Performance, Kind.Segment),
    CpuLimit(Section.Performance, Kind.Segment),
    GpuLimit(Section.Performance, Kind.Segment),
    SwapFile(Section.Performance, Kind.Switch, driver = true),
    ProcessLimit(Section.Performance, Kind.Choice, driver = true),
    FanMode(Section.Fan, Kind.Segment),
    FanSpeed(Section.Fan, Kind.Slider),
    FanSource(Section.Fan, Kind.Segment),
    SmartCurve(Section.Fan, Kind.Row),
    FanCurve(Section.Fan, Kind.Row, driver = true),
    ChargeFan(Section.Fan, Kind.Switch, driver = true),
    LedsOn(Section.Lights, Kind.Switch),
    LedColour(Section.Lights, Kind.Colors),
    LedHue(Section.Lights, Kind.Slider),
    LedSaturation(Section.Lights, Kind.Slider),
    LedBrightness(Section.Lights, Kind.Slider),
    ChargeLimit(Section.Battery, Kind.Switch),
    ChargeSeparation(Section.Battery, Kind.Switch),
    SlowCharge(Section.Battery, Kind.Switch, driver = true),
    ControllerStyle(Section.Controller, Kind.Segment),
    TriggerMode(Section.Controller, Kind.Segment),
    ButtonM1(Section.Controller, Kind.Choice, driver = true),
    ButtonM2(Section.Controller, Kind.Choice, driver = true),
    ButtonBack(Section.Controller, Kind.Choice, driver = true),
    ControllerTest(Section.Controller, Kind.Row),
    KeyMapping(Section.Controller, Kind.Row),
    ControllerSettings(Section.Controller, Kind.Row),
    LeftStickZone(Section.Sticks, Kind.Slider, driver = true),
    RightStickZone(Section.Sticks, Kind.Slider, driver = true),
    L2Zone(Section.Sticks, Kind.Slider, driver = true),
    R2Zone(Section.Sticks, Kind.Slider, driver = true),
    Calibration(Section.Sticks, Kind.Row),
    GyroOn(Section.Sticks, Kind.Switch, driver = true),
    GyroButton(Section.Sticks, Kind.Choice, driver = true),
    GyroStick(Section.Sticks, Kind.Segment, driver = true),
    GyroSensitivity(Section.Sticks, Kind.Slider, driver = true),
    GyroDeadZone(Section.Sticks, Kind.Slider, driver = true),
    SticksOff(Section.Sticks, Kind.Switch, driver = true),
    MouseMode(Section.Mouse, Kind.Switch, driver = true),
    MouseSpeed(Section.Mouse, Kind.Slider, driver = true),
    MouseScroll(Section.Mouse, Kind.Slider, driver = true),
    MouseStick(Section.Mouse, Kind.Segment, driver = true),
    RefreshRate(Section.Screen, Kind.Segment),
    ScreenBrightness(Section.Screen, Kind.Slider),
    KeepAwake(Section.Screen, Kind.Switch),
    ForceLandscape(Section.Screen, Kind.Switch, driver = true),
    NetworkSpeed(Section.Screen, Kind.Switch),
    HideHomeBar(Section.Screen, Kind.Switch),
    UltraBlack(Section.Screen, Kind.Switch, driver = true),
    TvMode(Section.Tv, Kind.Choice, driver = true),
    TvAudio(Section.Tv, Kind.Switch, driver = true),
    TvScreenOff(Section.Tv, Kind.Switch, driver = true),
    TvAwake(Section.Tv, Kind.Switch, driver = true),
    TvLandscape(Section.Tv, Kind.Switch, driver = true),
    Vibration(Section.Sound, Kind.Segment, driver = true),
    Equalizer(Section.Sound, Kind.Switch),
    EqualizerPreset(Section.Sound, Kind.Choice),
    EqualizerCurve(Section.Sound, Kind.Row),
    BootMusic(Section.Sound, Kind.Switch, driver = true),
}

/**
 * What decides which rows show. A row that opens a screen of an app in [missing] would open nothing. [driver] is true
 * while Atrio drives the hardware, and [ownCurve] while the preset of the equalizer is the curve of the owner. The rows in
 * [hidden] do nothing on this console.
 */
data class Shown(val missing: Set<String> = emptySet(), val driver: Boolean = false, val ownCurve: Boolean = false, val hidden: Set<Control> = emptySet())

fun controls(section: Section, shown: Shown = Shown()): List<Control> = Control.entries.filter {
    it.section == section && vendorScreen(it)?.packageName !in shown.missing && (shown.driver || !it.driver) &&
        (shown.ownCurve || it != Control.EqualizerCurve) && it !in shown.hidden
}

/** A section with no row does not show. The rows of the commands and of the profiles are not controls. */
fun sections(shown: Shown = Shown()): List<Section> =
    Section.entries.filter { it == Section.Commands || it == Section.AppProfiles || controls(it, shown).isNotEmpty() }

/** [to], or the next section that shows in the direction of the move when the section of [to] does not show. */
fun skipHidden(from: MenuFocus, to: MenuFocus, shown: Shown): MenuFocus {
    val visible = sections(shown).map { it.ordinal }
    if (to.entry in visible) return to
    val entry = if (to.entry >= from.entry) visible.firstOrNull { it > to.entry } else visible.lastOrNull { it < to.entry }
    return MenuFocus(entry ?: visible.first())
}

const val CUSTOM_FAN_MODE = 6

/** The Custom speed takes a change only while the fan mode is Custom. */
fun fanSpeedEnabled(fanMode: Int?): Boolean = fanMode == CUSTOM_FAN_MODE

/**
 * What a control with values holds. [index] is the place of its value in its values, and null for a value that is
 * not one of them. [last] is the last place. A control that is not [enabled] takes no change.
 */
data class ControlState(val index: Int?, val last: Int, val enabled: Boolean = true, val readable: Boolean = true)

sealed interface Run {
    /** One step to the value before or after. From a value that is not in the values, it selects the first one. A value that the Hub cannot read takes no step. */
    data class Step(val control: Control, val direction: Int) : Run
    data class Toggle(val control: Control) : Run
    data class Open(val control: Control) : Run
}

/** The answer of the page to an action: the new focus, the outcome, and what to run. */
data class Handled(val focus: MenuFocus, val outcome: Outcome, val run: Run? = null)

fun handle(action: Action, focus: MenuFocus, state: (Control) -> ControlState, shown: Shown = Shown()): Handled {
    val sections = Section.entries.size
    val rows = controls(Section.entries[focus.entry.coerceIn(0, sections - 1)], shown)
    val from = FocusMenu.clamp(focus, sections, rows.size)
    val control = if (from.inContent) rows[from.row] else null

    fun moved(): Handled {
        val to = skipHidden(from, FocusMenu.move(from, sections, rows.size, action).focus, shown)
        return Handled(to, if (to != from) Outcome.Moved else Outcome.Silent)
    }

    return when (action) {
        Action.MoveUp, Action.MoveDown -> moved()
        Action.MoveLeft, Action.MoveRight -> when (control?.kind) {
            // On a switch or a row, left returns to the menu and right has no use.
            null, Kind.Switch, Kind.Row -> moved()
            Kind.Segment, Kind.Slider, Kind.Colors, Kind.Choice -> step(from, control, if (action == Action.MoveLeft) -1 else 1, state(control))
        }
        Action.Confirm -> when (control?.kind) {
            null -> {
                val to = FocusMenu.move(from, sections, rows.size, action).focus
                Handled(to, if (to != from) Outcome.Confirmed else Outcome.NotHandled)
            }
            Kind.Switch -> Handled(from, Outcome.Confirmed, Run.Toggle(control))
            Kind.Row -> Handled(from, Outcome.Confirmed, Run.Open(control))
            Kind.Segment, Kind.Slider, Kind.Colors, Kind.Choice -> Handled(from, Outcome.NotHandled)
        }
        // In the menu, back keeps the default of the Hub: it closes the page.
        Action.Back -> if (from.inContent) Handled(from.copy(inContent = false), Outcome.Closed) else Handled(from, Outcome.NotHandled)
        else -> Handled(from, Outcome.NotHandled)
    }
}

/** The outcome of a change of [control]. A slider place gives the move feedback, because a held direction repeats it. */
fun changeOutcome(control: Control): Outcome = if (control.kind == Kind.Slider) Outcome.Moved else Outcome.Confirmed

private fun step(focus: MenuFocus, control: Control, direction: Int, state: ControlState): Handled {
    // A value that the Hub cannot read takes no step. A slider with a value outside its places has no place to move from.
    val changes = state.enabled && state.last >= 0 && state.readable &&
        if (state.index == null) control.kind != Kind.Slider else state.index + direction in 0..state.last
    return if (changes) Handled(focus, changeOutcome(control), Run.Step(control, direction)) else Handled(focus, Outcome.Silent)
}

enum class LegendItem(val action: Action, val text: Int) {
    Select(Action.Confirm, R.string.devicepage_legend_select),
    Change(Action.Confirm, R.string.devicepage_legend_change),
    Open(Action.Confirm, R.string.devicepage_legend_open),
    Back(Action.Back, R.string.devicepage_legend_back),
}

/** The actions that work with [focus]. */
fun legend(focus: MenuFocus, shown: Shown = Shown()): List<LegendItem> {
    val sections = Section.entries.size
    val rows = controls(Section.entries[focus.entry.coerceIn(0, sections - 1)], shown)
    val at = FocusMenu.clamp(focus, sections, rows.size)
    val first = when {
        !at.inContent -> LegendItem.Select.takeIf { rows.isNotEmpty() }
        rows[at.row].kind == Kind.Switch -> LegendItem.Change
        rows[at.row].kind == Kind.Row -> LegendItem.Open
        else -> null
    }
    return listOfNotNull(first, LegendItem.Back)
}

/** The start of a vendor screen. An [action] of null starts the component alone. [throughRoot] is for a screen that is not exported. */
class VendorScreen(val packageName: String, val className: String, val action: String? = null, val throughRoot: Boolean = false) {
    val command: String get() = "am start -n $packageName/$className"
}

fun vendorScreen(control: Control): VendorScreen? = when (control) {
    Control.SmartCurve -> VendorScreen(
        "com.rp.settings",
        "com.ro.settings.activity.fan.FanTempControlCurveConfigActivity",
        "action_fan_temp_control_curve_config",
    )
    // "atcion" is the spelling of the vendor.
    Control.ControllerTest -> VendorScreen(
        "com.rp.gameassistant",
        "com.ro.gameassistant.activity.GamepadTestActivity",
        "settings.atcion.start.gamepad.test",
    )
    Control.KeyMapping -> VendorScreen("com.rp.settings", "com.ro.settings.activity.MainSettingsActivity")
    Control.Calibration -> VendorScreen("com.rp.factorytest", "com.ro.factorytest.itemstest.GamepadCalibrationActivity")
    Control.ControllerSettings -> VendorScreen("com.rp.settings", "com.ro.settings.activity.InputControlActivity", throughRoot = true)
    else -> null
}

/** A start through the Root Helper works when the exit code is 0 and no line of the output starts with `Error`. */
fun startWorked(result: RootResult): Boolean =
    result is RootResult.Output && result.exitCode == 0 && result.lines.none { it.trimStart().startsWith("Error") }

/** The readings of a section head, joined. Null when the Hub can read none of them. */
fun headInfo(vararg readings: String?): String? = readings.filterNotNull().joinToString(", ").ifEmpty { null }
