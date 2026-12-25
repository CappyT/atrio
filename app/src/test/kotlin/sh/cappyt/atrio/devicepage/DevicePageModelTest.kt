package sh.cappyt.atrio.devicepage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class DevicePageModelTest {
    private val everything = Shown(driver = true, ownCurve = true)

    private val fan = Section.Fan.ordinal
    private val lights = Section.Lights.ordinal
    private val middle: (Control) -> ControlState = { ControlState(index = 1, last = 4) }

    private fun on(section: Section, control: Control, shown: Shown = Shown()) =
        MenuFocus(section.ordinal, true, controls(section, shown).indexOf(control).also { check(it >= 0) { "$control does not show" } })

    @Test
    fun eachSectionHasItsControlsInTheOrderOfTheTable() {
        val expected = mapOf(
            Section.Performance to listOf(Control.PerformanceMode, Control.CpuLimit, Control.GpuLimit, Control.SwapFile, Control.ProcessLimit),
            Section.Fan to listOf(Control.FanMode, Control.FanSpeed, Control.FanSource, Control.SmartCurve, Control.FanCurve, Control.ChargeFan),
            Section.Lights to listOf(Control.LedsOn, Control.LedColour, Control.LedHue, Control.LedSaturation, Control.LedBrightness),
            Section.Battery to listOf(Control.ChargeLimit, Control.ChargeSeparation, Control.SlowCharge),
            Section.Controller to listOf(
                Control.ControllerStyle, Control.TriggerMode, Control.ButtonM1, Control.ButtonM2, Control.ButtonBack, Control.ControllerTest,
                Control.KeyMapping, Control.ControllerSettings,
            ),
            Section.Sticks to listOf(
                Control.LeftStickZone, Control.RightStickZone, Control.L2Zone, Control.R2Zone, Control.Calibration, Control.GyroOn,
                Control.GyroButton, Control.GyroStick, Control.GyroSensitivity, Control.GyroDeadZone, Control.SticksOff,
            ),
            Section.Mouse to listOf(Control.MouseMode, Control.MouseSpeed, Control.MouseScroll, Control.MouseStick),
            Section.Screen to listOf(
                Control.RefreshRate, Control.ScreenBrightness, Control.KeepAwake, Control.ForceLandscape, Control.NetworkSpeed,
                Control.HideHomeBar, Control.UltraBlack,
            ),
            Section.Tv to listOf(Control.TvMode, Control.TvAudio, Control.TvScreenOff, Control.TvAwake, Control.TvLandscape),
            Section.Sound to listOf(Control.Vibration, Control.Equalizer, Control.EqualizerPreset, Control.EqualizerCurve, Control.BootMusic),
            Section.Commands to emptyList(),
            Section.AppProfiles to emptyList(),
        )
        assertEquals(expected, Section.entries.associateWith { controls(it, everything) })
    }

    @Test
    fun aRowThatDoesNothingOnThisConsoleDoesNotShow() {
        val shown = controls(Section.Screen, everything.copy(hidden = setOf(Control.UltraBlack)))
        assertFalse(Control.UltraBlack in shown)
        assertTrue(Control.HideHomeBar in shown)
    }

    @Test
    fun thePageOpensOnTheFirstSectionOfTheMenu() {
        assertEquals(MenuFocus(0, false, 0), MenuFocus())
        assertEquals(Section.Performance, Section.entries[0])
    }

    @Test
    fun theMenuMovesBetweenTheSectionsAndEntersTheContent() {
        assertEquals(Handled(MenuFocus(1), Outcome.Moved), handle(Action.MoveDown, MenuFocus(0), middle))
        assertEquals(Handled(MenuFocus(0), Outcome.Silent), handle(Action.MoveUp, MenuFocus(0), middle))
        assertEquals(Handled(MenuFocus(fan, true, 0), Outcome.Moved), handle(Action.MoveRight, MenuFocus(fan), middle))
        assertEquals(Handled(MenuFocus(fan, true, 0), Outcome.Confirmed), handle(Action.Confirm, MenuFocus(fan), middle))
        assertEquals(Handled(MenuFocus(fan), Outcome.NotHandled), handle(Action.Back, MenuFocus(fan), middle))
    }

    @Test
    fun theCommandsSectionHasNoControlToEnter() {
        val commands = MenuFocus(Section.Commands.ordinal)
        assertEquals(Handled(commands, Outcome.Silent), handle(Action.MoveRight, commands, middle))
        assertEquals(Handled(commands, Outcome.NotHandled), handle(Action.Confirm, commands, middle))
        assertEquals(listOf(LegendItem.Back), legend(commands))
    }

    @Test
    fun upAndDownMoveBetweenTheControls() {
        assertEquals(Handled(MenuFocus(fan, true, 1), Outcome.Moved), handle(Action.MoveDown, MenuFocus(fan, true, 0), middle))
        assertEquals(Handled(MenuFocus(fan, true, 2), Outcome.Moved), handle(Action.MoveUp, MenuFocus(fan, true, 3), middle))
        assertEquals(Handled(MenuFocus(fan, true, 0), Outcome.Silent), handle(Action.MoveUp, MenuFocus(fan, true, 0), middle))
        assertEquals(Handled(MenuFocus(fan, true, 3), Outcome.Silent), handle(Action.MoveDown, MenuFocus(fan, true, 3), middle))
    }

    @Test
    fun leftAndRightChangeASegmentedControlASliderAndTheColourRow() {
        for (control in listOf(Control.FanMode, Control.FanSpeed, Control.FanSource)) {
            val focus = on(Section.Fan, control)
            val outcome = if (control.kind == Kind.Slider) Outcome.Moved else Outcome.Confirmed
            assertEquals(Handled(focus, outcome, Run.Step(control, -1)), handle(Action.MoveLeft, focus, middle))
            assertEquals(Handled(focus, outcome, Run.Step(control, 1)), handle(Action.MoveRight, focus, middle))
        }
        val colour = on(Section.Lights, Control.LedColour)
        assertEquals(Handled(colour, Outcome.Confirmed, Run.Step(Control.LedColour, 1)), handle(Action.MoveRight, colour, middle))
    }

    @Test
    fun leftAtTheFirstValueDoesNothing() {
        val focus = on(Section.Fan, Control.FanMode)
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveLeft, focus, { ControlState(0, 4) }))
        val slider = on(Section.Fan, Control.FanSpeed)
        assertEquals(Handled(slider, Outcome.Silent), handle(Action.MoveLeft, slider, { ControlState(0, 20) }))
    }

    @Test
    fun rightAtTheLastValueDoesNothing() {
        val focus = on(Section.Fan, Control.FanMode)
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveRight, focus, { ControlState(4, 4) }))
    }

    @Test
    fun aValueOutsideTheTableStepsInBothDirections() {
        val focus = on(Section.Fan, Control.FanMode)
        val unknown: (Control) -> ControlState = { ControlState(null, 4) }
        assertEquals(Run.Step(Control.FanMode, -1), handle(Action.MoveLeft, focus, unknown).run)
        assertEquals(Run.Step(Control.FanMode, 1), handle(Action.MoveRight, focus, unknown).run)
    }

    @Test
    fun aControlThatTakesNoChangeGivesNoSound() {
        val focus = on(Section.Fan, Control.FanSpeed)
        val off: (Control) -> ControlState = { ControlState(5, 20, enabled = false) }
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveLeft, focus, off))
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveRight, focus, off))
    }

    @Test
    fun theCustomSpeedTakesAChangeOnlyInTheCustomMode() {
        assertTrue(fanSpeedEnabled(6))
        assertFalse(fanSpeedEnabled(4))
        assertFalse(fanSpeedEnabled(null))
    }

    @Test
    fun leftOnASwitchReturnsToTheMenu() {
        val focus = on(Section.Lights, Control.LedsOn)
        assertEquals(Handled(MenuFocus(lights, false, 0), Outcome.Moved), handle(Action.MoveLeft, focus, middle))
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveRight, focus, middle))
    }

    @Test
    fun leftOnARowReturnsToTheMenu() {
        val focus = on(Section.Fan, Control.SmartCurve)
        assertEquals(Handled(MenuFocus(fan, false, 3), Outcome.Moved), handle(Action.MoveLeft, focus, middle))
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveRight, focus, middle))
    }

    @Test
    fun aRowOfAMissingVendorAppDoesNotShow() {
        val gone = Shown(setOf("com.rp.settings", "com.rp.gameassistant"))
        assertEquals(listOf(Control.FanMode, Control.FanSpeed, Control.FanSource), controls(Section.Fan, gone))
        assertEquals(listOf(Control.ControllerStyle, Control.TriggerMode), controls(Section.Controller, gone))
        assertEquals(
            listOf(Control.ControllerStyle, Control.TriggerMode, Control.ControllerTest),
            controls(Section.Controller, Shown(setOf("com.rp.settings"))),
        )
        val last = MenuFocus(Section.Controller.ordinal, true, 1)
        assertEquals(Handled(last, Outcome.Silent), handle(Action.MoveDown, last, middle, gone))
        assertEquals(listOf(LegendItem.Back), legend(last, gone))
    }

    @Test
    fun theRowsOfTheDriverShowOnlyWhileAtrioDrivesTheHardware() {
        val off = Shown()
        val on = Shown(driver = true)
        assertFalse(Section.Mouse in sections(off))
        assertEquals(Section.entries.toList(), sections(on))
        assertTrue(Section.entries.flatMap { controls(it, off) }.none { it.driver })
        assertEquals(listOf(Control.Calibration), controls(Section.Sticks, off))
        assertFalse(Section.Sticks in sections(Shown(setOf("com.rp.factorytest"))))
        assertFalse(Control.EqualizerCurve in controls(Section.Sound, on))
        assertTrue(Control.EqualizerCurve in controls(Section.Sound, on.copy(ownCurve = true)))
    }

    @Test
    fun aMoveInTheMenuSkipsASectionThatDoesNotShow() {
        val off = Shown()
        fun move(action: Action, from: Section) = Section.entries[handle(action, MenuFocus(from.ordinal), middle, off).focus.entry]
        assertEquals(Section.Screen, move(Action.MoveDown, Section.Sticks))
        assertEquals(Section.Sticks, move(Action.MoveUp, Section.Screen))
        assertEquals(MenuFocus(Section.Screen.ordinal), skipHidden(MenuFocus(Section.Mouse.ordinal), MenuFocus(Section.Mouse.ordinal), off))
    }

    @Test
    fun confirmChangesASwitchAndOpensARow() {
        val switch = on(Section.Battery, Control.ChargeLimit)
        assertEquals(Handled(switch, Outcome.Confirmed, Run.Toggle(Control.ChargeLimit)), handle(Action.Confirm, switch, middle))
        val row = on(Section.Controller, Control.KeyMapping)
        assertEquals(Handled(row, Outcome.Confirmed, Run.Open(Control.KeyMapping)), handle(Action.Confirm, row, middle))
        val segment = on(Section.Fan, Control.FanMode)
        assertEquals(Handled(segment, Outcome.NotHandled), handle(Action.Confirm, segment, middle))
    }

    @Test
    fun backReturnsToTheMenuFromEachControl() {
        for (control in Control.entries) {
            val focus = on(control.section, control, everything)
            assertEquals(Handled(focus.copy(inContent = false), Outcome.Closed), handle(Action.Back, focus, middle, everything), control.name)
        }
    }

    @Test
    fun theOtherActionsKeepTheirDefault() {
        val focus = on(Section.Fan, Control.FanMode)
        for (action in listOf(Action.Options, Action.Secondary, Action.Home, Action.Settings, Action.Library)) {
            assertEquals(Handled(focus, Outcome.NotHandled), handle(action, focus, middle), action.name)
        }
    }

    @Test
    fun theLegendFollowsTheKindOfTheControl() {
        assertEquals(listOf(LegendItem.Select, LegendItem.Back), legend(MenuFocus(fan)))
        assertEquals(listOf(LegendItem.Change, LegendItem.Back), legend(on(Section.Lights, Control.LedsOn)))
        assertEquals(listOf(LegendItem.Open, LegendItem.Back), legend(on(Section.Fan, Control.SmartCurve)))
        for (control in listOf(Control.FanMode, Control.FanSpeed, Control.LedColour)) {
            assertEquals(listOf(LegendItem.Back), legend(on(control.section, control)), control.name)
        }
    }

    @Test
    fun eachRowHasItsVendorScreen() {
        val curve = vendorScreen(Control.SmartCurve)!!
        assertEquals("com.rp.settings", curve.packageName)
        assertEquals("com.ro.settings.activity.fan.FanTempControlCurveConfigActivity", curve.className)
        assertEquals("action_fan_temp_control_curve_config", curve.action)
        assertFalse(curve.throughRoot)

        val test = vendorScreen(Control.ControllerTest)!!
        assertEquals("com.rp.gameassistant", test.packageName)
        assertEquals("com.ro.gameassistant.activity.GamepadTestActivity", test.className)
        assertEquals("settings.atcion.start.gamepad.test", test.action)

        val mapping = vendorScreen(Control.KeyMapping)!!
        assertEquals("com.ro.settings.activity.MainSettingsActivity", mapping.className)
        assertNull(mapping.action)
        assertFalse(mapping.throughRoot)

        val other = vendorScreen(Control.ControllerSettings)!!
        assertTrue(other.throughRoot)
        assertEquals("am start -n com.rp.settings/com.ro.settings.activity.InputControlActivity", other.command)

        assertEquals(
            Control.entries.filter { it.kind == Kind.Row } - CurveKind.entries.map { it.control }.toSet(),
            Control.entries.filter { vendorScreen(it) != null },
        )
    }

    @Test
    fun aStartThroughTheHelperFailsOnAnExitCodeOrAnErrorLine() {
        assertTrue(startWorked(RootResult.Output(listOf("Starting: Intent { cmp=a/b }"), 0)))
        assertFalse(startWorked(RootResult.Output(listOf("Starting: Intent { cmp=a/b }"), 1)))
        assertFalse(startWorked(RootResult.Output(listOf("Starting: Intent", "Error type 3"), 0)))
        assertFalse(startWorked(RootResult.Output(listOf("Error: Activity class does not exist."), 0)))
        assertFalse(startWorked(RootResult.Failure(RootFailure.Busy)))
    }

    @Test
    fun theHeadShowsTheReadingsThatTheHubCanRead() {
        assertEquals("3900 rpm, CPU at 41°", headInfo("3900 rpm", "CPU at 41°"))
        assertEquals("CPU at 41°", headInfo(null, "CPU at 41°"))
        assertNull(headInfo(null, null))
    }

    @Test
    fun aValueThatTheHubCannotReadTakesNoStepAndGivesNoSound() {
        val focus = on(Section.Fan, Control.FanMode)
        val unreadable: (Control) -> ControlState = { ControlState(null, 4, readable = false) }
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveLeft, focus, unreadable))
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveRight, focus, unreadable))
    }

    @Test
    fun aSliderWithNoValueTakesNoStepAndGivesNoSound() {
        val focus = on(Section.Fan, Control.FanSpeed)
        val unreadable: (Control) -> ControlState = { ControlState(null, 20) }
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveLeft, focus, unreadable))
        assertEquals(Handled(focus, Outcome.Silent), handle(Action.MoveRight, focus, unreadable))
    }

    @Test
    fun aChangeOfASliderGivesTheMoveFeedbackAndEachOtherChangeTheConfirmFeedback() {
        for (control in Control.entries) {
            val expected = if (control.kind == Kind.Slider) Outcome.Moved else Outcome.Confirmed
            assertEquals(expected, changeOutcome(control), "$control")
        }
    }
}
