package sh.cappyt.atrio.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SliderHoldTest {
    @Test
    fun `with no move it gives the place of the device`() {
        val hold = SliderHold()
        assertEquals(7, hold.shown(device = 7, now = 0))
        assertEquals(9, hold.shown(device = 9, now = 10_000))
        assertEquals(0, hold.remaining(now = 0))
    }

    @Test
    fun `during a move and until 500 ms after the last move it gives the place of the move`() {
        val hold = SliderHold()
        hold.move(12, now = 1000)
        assertEquals(12, hold.shown(device = 7, now = 1000))
        hold.move(13, now = 1100)
        assertEquals(13, hold.shown(device = 7, now = 1100))
        assertEquals(13, hold.shown(device = 12, now = 1100 + SLIDER_HOLD_MILLIS - 1))
        assertEquals(1, hold.remaining(now = 1100 + SLIDER_HOLD_MILLIS - 1))
    }

    @Test
    fun `500 ms after the last move it gives the place of the device`() {
        val hold = SliderHold()
        hold.move(12, now = 1000)
        assertEquals(12, hold.shown(device = 12, now = 1000 + SLIDER_HOLD_MILLIS))
        assertEquals(15, hold.shown(device = 15, now = 1000 + SLIDER_HOLD_MILLIS + 1))
        assertEquals(0, hold.remaining(now = 1000 + SLIDER_HOLD_MILLIS))
    }

    @Test
    fun `after the hold it gives the place of the device that did not change`() {
        val hold = SliderHold()
        hold.move(12, now = 1000)
        assertEquals(7, hold.shown(device = 7, now = 1000 + SLIDER_HOLD_MILLIS))
    }

    @Test
    fun `a new move starts the 500 ms again`() {
        val hold = SliderHold()
        hold.move(12, now = 1000)
        hold.move(14, now = 1400)
        assertEquals(14, hold.shown(device = 7, now = 1000 + SLIDER_HOLD_MILLIS))
        assertEquals(14, hold.shown(device = 7, now = 1400 + SLIDER_HOLD_MILLIS - 1))
        assertEquals(7, hold.shown(device = 7, now = 1400 + SLIDER_HOLD_MILLIS))
    }

    @Test
    fun `the hold is 500 ms`() {
        assertEquals(500, SLIDER_HOLD_MILLIS)
    }

    @Test
    fun `a value that the Hub cannot read gives no place outside a move`() {
        val hold = SliderHold()
        assertNull(hold.shown(device = null, now = 0))
        hold.move(4, now = 1000)
        assertEquals(4, hold.shown(device = null, now = 1000))
        assertNull(hold.shown(device = null, now = 1000 + SLIDER_HOLD_MILLIS + 1))
    }

    @Test
    fun `the percent of a slider is null with no place`() {
        assertNull(sliderPercent(null, 20))
        assertEquals(0, sliderPercent(0, 20))
        assertEquals(60, sliderPercent(12, 20))
        assertEquals(7, sliderPercent(1, 15))
        assertEquals(0, sliderPercent(0, 0))
    }
}
