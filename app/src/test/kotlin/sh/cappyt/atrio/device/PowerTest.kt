package sh.cappyt.atrio.device

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class PowerTest {
    private val english = Locale.US
    private val italian = Locale.ITALY

    @Test
    fun aDrawHasNoSign() {
        assertEquals("6.2 W", powerText(-6.2, english))
        assertEquals("6.2 W", powerText(-6.24, english))
    }

    @Test
    fun aChargeHasPlus() {
        assertEquals("+6.2 W", powerText(6.2, english))
        assertEquals("+12.0 W", powerText(11.96, english))
    }

    @Test
    fun aNumberThatRoundsToZeroHasNoSign() {
        assertEquals("0.0 W", powerText(0.04, english))
        assertEquals("0.0 W", powerText(-0.04, english))
        assertEquals("0.0 W", powerText(0.0, english))
    }

    @Test
    fun aTieRoundsAwayFromZeroOnBothSigns() {
        assertEquals("+0.1 W", powerText(0.05, english))
        assertEquals("0.1 W", powerText(-0.05, english))
    }

    @Test
    fun italianUsesTheDecimalComma() {
        assertEquals("6,2 W", powerText(-6.2, italian))
        assertEquals("+6,2 W", powerText(6.2, italian))
        assertEquals("0,0 W", powerText(0.01, italian))
    }
}
