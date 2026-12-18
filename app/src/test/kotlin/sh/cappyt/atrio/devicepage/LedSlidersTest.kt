package sh.cappyt.atrio.devicepage

import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.device.StickColour
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome

class LedSlidersTest {
    private fun focusOn(control: Control) =
        MenuFocus(Section.Lights.ordinal, true, controls(Section.Lights).indexOf(control))

    private fun press(control: Control, action: Action, place: Int?, last: Int) =
        handle(action, focusOn(control), { ControlState(place, last, readable = place != null) })

    @Test
    fun theTwoSlidersSitBetweenTheColourRowAndTheBrightness() {
        assertEquals(
            listOf(Control.LedsOn, Control.LedColour, Control.LedHue, Control.LedSaturation, Control.LedBrightness),
            controls(Section.Lights),
        )
    }

    @Test
    fun theHueSliderStopsAtEachEnd() {
        val last = StickColour.HuePlaces - 1
        assertEquals(Outcome.Silent, press(Control.LedHue, Action.MoveLeft, 0, last).outcome)
        assertEquals(null, press(Control.LedHue, Action.MoveLeft, 0, last).run)
        assertEquals(Outcome.Silent, press(Control.LedHue, Action.MoveRight, last, last).outcome)
        assertEquals(Run.Step(Control.LedHue, 1), press(Control.LedHue, Action.MoveRight, 0, last).run)
        assertEquals(Run.Step(Control.LedHue, -1), press(Control.LedHue, Action.MoveLeft, last, last).run)
    }

    @Test
    fun theSaturationSliderStopsAtEachEnd() {
        val last = StickColour.SaturationPlaces - 1
        assertEquals(null, press(Control.LedSaturation, Action.MoveLeft, 0, last).run)
        assertEquals(null, press(Control.LedSaturation, Action.MoveRight, last, last).run)
        assertEquals(Run.Step(Control.LedSaturation, -1), press(Control.LedSaturation, Action.MoveLeft, last, last).run)
        assertEquals(Outcome.Moved, press(Control.LedSaturation, Action.MoveRight, 0, last).outcome)
    }

    @Test
    fun aColourThatTheHubCannotReadTakesNoStep() {
        assertEquals(null, press(Control.LedHue, Action.MoveRight, null, 35).run)
    }

    @Test
    fun walkingTheHueFromAGreyOneCallAtATimeGivesTheNextPlacesAtFullSaturation() {
        var colour = "ffffff"
        val seen = mutableListOf<Int>()
        repeat(3) {
            val place = StickColour.huePlace(colour)
            colour = StickColour.withHue(colour, place + 1)
            seen += StickColour.huePlace(colour)
        }
        assertEquals(listOf(1, 2, 3), seen)
        assertEquals(20, StickColour.saturationPlace(colour))
    }

    @Test
    fun aHeldLeftOnTheSaturationDownToZeroAndThenRightGivesTheHueOfBefore() {
        var colour = StickColour.colour(24, 20)
        var last = 0
        fun saturate(place: Int) {
            last = StickColour.lastHue(colour, last)
            colour = StickColour.withSaturation(colour, place, last)
        }
        repeat(20) { saturate(StickColour.saturationPlace(colour) - 1) }
        assertEquals("ffffff", colour)
        saturate(StickColour.saturationPlace(colour) + 1)
        assertEquals(24, StickColour.huePlace(colour))
    }

    @Test
    fun aGreyGivesHuePlaceZeroWhenNoHueWasKept() {
        assertEquals(0, StickColour.huePlace("ffffff", 0))
        assertEquals(0, StickColour.lastHue("ffffff", 0))
    }
}
