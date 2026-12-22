package sh.cappyt.atrio.schemes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SchemeJsonTest {
    private val full = TouchScheme(
        elements = listOf(
            SchemeElement.stick(SchemeInputs.LeftStick).copy(
                x = 1281, y = 7666, mouseMode = 7, swipeUpOut = 1, swipeUpScale = 50, swipeUpPercentage = 80, minRadius = 0.25f,
            ),
            SchemeElement.tap("A").copy(x = 9182, y = 8388, macroName = "m", macroCancellationKey = "B", targetCode = 96),
            SchemeElement.swipe("B").copy(type = SchemeTypes.SwipeLeft, x = 0, y = 9999, reverseX = true),
            SchemeElement(isStick = false, name = "R1", type = 5003, radius = 2000, sensitivity = 560057, exclusiveJoystick = true),
        ),
        on = false,
    )

    @Test
    fun everyValueSurvivesTheRoundTrip() = assertEquals(full, SchemeJson.scheme(SchemeJson.text(full)))

    @Test
    fun anAbsentFieldTakesTheDefaultOfTheVendor() {
        val scheme = SchemeJson.scheme("""{"keyConfigs":[{"name":"A","type":4001}]}""")!!
        assertEquals(TouchScheme(listOf(SchemeElement.tap("A").copy(x = 0, y = 0)), on = true), scheme)
    }

    @Test
    fun aVendorFileGivesItsPackageItsTitleAndItsPlaces() {
        val text = "\uFEFF" + """{"id":"1","titles":{"default":"Arena"},"packageName":"com.example","joystickConfigs":[
            {"name":"LEFT_JOYSTICK","type":5001,"touchCenter":12817666,"touchRadius":2101,"sensitivity":1000100}],
            "keyConfigs":[{"name":"A","type":4001,"touchCenter":91828388,"macroName":null,"macroCancellationKey":null}],"macroConfigs":[]}"""
        val file = SchemeJson.vendorFile(text)!!
        assertEquals("com.example", file.packageName)
        assertEquals("Arena", file.title)
        val (stick, tap) = file.scheme.elements
        assertEquals(listOf(1281, 7666, 2101), listOf(stick.x, stick.y, stick.radius))
        assertEquals(listOf(9182, 8388), listOf(tap.x, tap.y))
        assertNull(tap.macroName)
        assertNull(tap.macroCancellationKey)
        assertTrue(file.scheme.on)
    }

    @Test
    fun aBrokenTextGivesNoSchemeAndABrokenElementIsDropped() {
        assertNull(SchemeJson.scheme("{"))
        assertNull(SchemeJson.scheme("[]"))
        val scheme = SchemeJson.scheme("""{"keyConfigs":[{"type":4001},{"name":"B"},{"name":"X","type":4001,"touchCenter":-5},7]}""")!!
        assertEquals(listOf("X"), scheme.elements.map { it.name })
        assertEquals(0 to 0, scheme.elements[0].x to scheme.elements[0].y)
    }

    @Test
    fun thePlaceStaysOnTheScreen() {
        val element = SchemeElement.tap("A")
        assertEquals(9999 to 0, element.at(12000, -3).let { it.x to it.y })
        assertEquals(9999, SchemeJson.scheme("""{"keyConfigs":[{"name":"A","type":4001,"touchCenter":2000000000}]}""")!!.elements[0].x)
    }

    @Test
    fun theKindFollowsTheTypeAndTheList() {
        fun kind(isStick: Boolean, type: Int) = SchemeElement(isStick, "A", type).kind
        assertEquals(ElementKind.Tap, kind(false, 4003))
        assertEquals(ElementKind.Swipe, kind(false, 4014))
        assertEquals(ElementKind.Other, kind(false, 5001))
        assertEquals(ElementKind.Stick, kind(true, 5001))
        assertEquals(ElementKind.Stick, kind(true, 5005))
        assertEquals(ElementKind.Other, kind(true, 5006))
    }
}
