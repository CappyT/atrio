package sh.cappyt.atrio.schemes

import kotlin.test.Test
import kotlin.test.assertEquals

/** The expected lists follow `writeToParcel` of the vendor classes, field by field. */
class SchemeParcelTest {
    private class Recorded : ParcelSink {
        val values = mutableListOf<Any?>()
        override fun string(value: String?) { values += value }
        override fun int(value: Int) { values += value }
        override fun long(value: Long) { values += value }
        override fun float(value: Float) { values += value }
        override fun flag(value: Boolean) { values += value }
    }

    private fun written(scheme: TouchScheme, packageName: String?) = Recorded().also { SchemeParcel.write(scheme, packageName, it) }.values

    private fun head(id: String, packageName: String?) = listOf(id, 0, 0, false, false, 0, 1f, 0, 0L, 0L, 1, packageName)

    @Test
    fun theEmptySchemeHasTheVendorIdAndFourEmptyLists() =
        assertEquals(head("empty", null) + listOf<Any?>(0, 0, 0, 0), written(TouchScheme.Empty, null))

    @Test
    fun aHeaderOfItsOwnReplacesTheOneOfAnApp() {
        val header = SchemeHeader("gamepad", builtIn = true, readOnly = true, time = 1, version = 0)
        val written = Recorded().also { SchemeParcel.write(TouchScheme.Empty, header, null, it) }.values
        assertEquals(listOf<Any?>("gamepad", 0, 0, true, true, 0, 1f, 0, 1L, 1L, 0, null, 0, 0, 0, 0), written)
    }

    @Test
    fun aStickComesBeforeAKeyAndEachHasItsOwnFields() {
        val key = SchemeElement(
            isStick = false, name = "A", type = 4003, x = 9182, y = 8388, radius = 3, sensitivity = 500050, hidden = true,
            targetCode = 11, speed = 12, width = 13, duration = 14, combType = 15, exclusiveJoystick = true, reverseX = false,
            reverseY = true, followIndicator = false, minRadius = 0.5f, macroName = "m", macroCancellationKey = null,
        )
        val stick = SchemeElement(
            isStick = true, name = "LEFT_JOYSTICK", type = 5001, x = 1281, y = 7666, radius = 1500, speed = 21, duration = 22,
            mouseMode = 23, reverseX = true, swipeUpOut = 1, swipeUpScale = 50, swipeUpPercentage = 80, minRadius = 0.25f,
            followIndicator = true,
        )
        val expected = head("atrio:com.example", "com.example") + listOf<Any?>(
            1, 1, "LEFT_JOYSTICK", 5001, 12817666, 1500, 1000100, false, 21, 22, 23, true, false, 1050080, 0.25f, true,
            1, 1, "A", 4003, 91828388, 3, 500050, true, 11, 12, 13, 14, 15, true, false, true, false, 0.5f, "m", null,
            0, 0,
        )
        assertEquals(expected, written(TouchScheme(listOf(key, stick)), "com.example"))
    }
}
