package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals

class FanCurveTest {
    @Test
    fun aValidTextComesBackAndAnotherOneGivesTheDefault() {
        assertEquals(listOf(25, 30, 60, 75, 90), FanCurve.of("25,30,60,75,90").shares)
        assertEquals("20,20,45,70,100", FanCurve.Default.text)
        for (text in listOf(null, "", "20,20,45,70", "20,20,45,70,100,100", "15,20,45,70,100", "20,20,45,70,105", "20,50,45,70,100", "20,20,45,65,65", "20,22,45,70,100", "a,b,c,d,e")) {
            assertEquals(FanCurve.Default, FanCurve.of(text), "for $text")
        }
    }

    @Test
    fun theOtherPointsFollowSoTheCurveNeverFalls() {
        assertEquals(listOf(20, 20, 75, 75, 100), FanCurve.Default.moved(2, 6).shares)
        assertEquals(listOf(20, 20, 20, 70, 100), FanCurve.Default.moved(2, -9).shares)
        assertEquals(listOf(20, 20, 45, 70, 70), FanCurve.Default.moved(4, -20).shares)
        assertEquals(listOf(100, 100, 100, 100, 100), FanCurve.Default.moved(0, 40).shares)
        assertEquals(listOf(20, 20, 30, 30, 100), FanCurve.Default.moved(2, 3).moved(3, -8).shares)
    }
}
