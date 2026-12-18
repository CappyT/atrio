package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadingParsersTest {
    @Test
    fun fanSpeedIsTheNumberOfTheNode() {
        assertEquals(3900, parseFanSpeed("3900\n"))
        assertEquals(0, parseFanSpeed("0"))
    }

    @Test
    fun fanSpeedIsNullForTextThatIsNotASpeed() {
        assertNull(parseFanSpeed(null))
        assertNull(parseFanSpeed(""))
        assertNull(parseFanSpeed("Invalid argument"))
        assertNull(parseFanSpeed("-1"))
        assertNull(parseFanSpeed("39.5"))
    }

    @Test
    fun powerIsCurrentTimesVoltage() {
        assertEquals(0.982, batteryPower("238775\n", "4115000\n")!!, 1e-3)
        assertEquals(1.0, batteryPower("1000000", "1000000")!!, 1e-9)
        assertEquals(-1.0, batteryPower("-1000000", "1000000")!!, 1e-9)
        assertEquals(-1.008179, batteryPower("-245001", "4115000")!!, 1e-6)
    }

    @Test
    fun powerIsNullWhenACurrentOrAVoltageIsMissing() {
        assertNull(batteryPower(null, "4115000"))
        assertNull(batteryPower("100", null))
        assertNull(batteryPower("x", "4115000"))
        assertNull(batteryPower("100", "0"))
        assertNull(batteryPower("100", "-4"))
    }
}
