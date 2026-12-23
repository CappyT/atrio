package sh.cappyt.atrio.devicepage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.driver.GyroConfig
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

class CurveModelTest {
    private val fan = CurveState(CurveKind.Fan, CurveKind.Fan.default)
    private val sound = CurveState(CurveKind.Equalizer, CurveKind.Equalizer.default)

    private fun CurveState.press(vararg actions: Action) = actions.fold(this) { state, action -> checkNotNull(handleCurve(action, state).state) }

    @Test
    fun theFanCurveMovesItsPointAndTheOthersFollow() {
        val state = fan.press(Action.MoveRight, Action.MoveRight, Action.MoveUp)
        assertEquals(2, state.column)
        assertEquals(listOf(20, 20, 50, 70, 100), state.values)
        assertEquals(Outcome.Silent, handleCurve(Action.MoveLeft, fan).outcome)
        assertEquals(Outcome.Silent, handleCurve(Action.MoveDown, fan).outcome)
    }

    @Test
    fun aBandOfTheEqualizerMovesAloneAndStopsAtItsEnds() {
        val state = sound.copy(column = 9).press(*Array(12) { Action.MoveUp })
        assertEquals(List(9) { 0 } + 10, state.values)
        assertEquals(9, state.press(Action.MoveRight).column)
    }

    @Test
    fun aTouchPutsTheColumnAtTheFinger() {
        assertEquals(listOf(20, 20, 60, 70, 100), fan.touched(2, 0.61f, true).values)
        assertEquals(20, fan.touched(2, -1f, true).values[2])
        assertEquals(listOf(-10, 10, 0), listOf(0f, 1f, 0.5f).map { sound.touched(3, it, true).values[3] })
    }

    @Test
    fun aFingerThatPassesALowPlaceLeavesTheOtherPoints() {
        val low = fan.touched(3, 0f, true)
        assertEquals(listOf(20, 20, 20, 20, 100), low.values)
        assertEquals(listOf(20, 20, 45, 80, 100), low.touched(3, 0.8f, false).values)
        // The next gesture starts from the new curve.
        val next = low.touched(3, 0.8f, false).touched(2, 1f, true).touched(2, 0.5f, false)
        assertEquals(listOf(20, 20, 50, 80, 100), next.values)
    }

    @Test
    fun yRestoresTheDefaultAndBackCloses() {
        val changed = fan.press(Action.MoveUp)
        assertEquals(CurveHandled(fan, Outcome.Confirmed), handleCurve(Action.Secondary, changed))
        assertEquals(Outcome.Silent, handleCurve(Action.Secondary, fan).outcome)
        assertNull(handleCurve(Action.Back, fan).state)
        assertEquals(CurveHandled(fan, Outcome.Silent), handleCurve(Action.Library, fan))
    }

    @Test
    fun eachGyroRowReadsAndWritesItsOwnValue() {
        val config = GyroConfig(on = true, button = "L2", rightStick = true, sensitivity = 63, deadZone = 11, minX = 9, offsetY = 4)
        val rows = listOf(Control.GyroOn, Control.GyroButton, Control.GyroStick, Control.GyroSensitivity, Control.GyroDeadZone).map { checkNotNull(gyroField(it)) }
        assertEquals(listOf(1, GyroConfig.Buttons.indexOf("L2"), 1, 12, 2), rows.map { it.place(config) })
        val changed = rows.fold(config) { state, row -> row.set(state, 0) }
        assertEquals(GyroConfig(false, GyroConfig.Buttons[0], false, 5, 1, 9, 1, 0, 4), changed)
        assertNull(gyroField(Control.FanMode))
    }
}
