package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class StickColourTest {
    private val set = DeviceFunctionTable.LedColours

    @Test
    fun eachColourOfTheVendorSetSurvivesTheRoundTrip() {
        for (colour in set) assertEquals(colour, StickColour.fromHsv(StickColour.toHsv(colour)), colour)
    }

    @Test
    fun theColourOfTheOwnerSurvivesTheRoundTrip() {
        assertEquals("e051bc", StickColour.fromHsv(StickColour.toHsv("e051bc")))
        val hsv = StickColour.toHsv("e051bc")
        assertEquals(315.1, hsv.hue, 0.1)
        assertEquals(0.638, hsv.saturation, 0.001)
        assertEquals(0.878, hsv.value, 0.001)
    }

    @Test
    fun whiteBlackAndAGreyHaveNoHue() {
        for (colour in listOf("ffffff", "000000", "808080", "333333")) {
            val hsv = StickColour.toHsv(colour)
            assertEquals(0.0, hsv.saturation, colour)
            assertEquals(colour, StickColour.fromHsv(hsv))
            assertEquals(0, StickColour.huePlace(colour))
            assertEquals(0, StickColour.saturationPlace(colour))
        }
        assertEquals(1.0, StickColour.toHsv("ffffff").value)
        assertEquals(0.0, StickColour.toHsv("000000").value)
    }

    @Test
    fun theVendorColoursHaveTheirHues() {
        val hues = mapOf("ff0000" to 0, "ffff00" to 6, "00ff00" to 12, "0000ff" to 24, "ff008c" to 33, "ff6700" to 2)
        for ((colour, place) in hues) assertEquals(place, StickColour.huePlace(colour), colour)
        for (colour in set - "ffffff") assertEquals(20, StickColour.saturationPlace(colour), colour)
    }

    @Test
    fun theSlidersShowTheNearestPlacesForTheColourOfTheOwner() {
        assertEquals(32, StickColour.huePlace("e051bc"))
        assertEquals(13, StickColour.saturationPlace("e051bc"))
    }

    @Test
    fun aHueNearThreeHundredSixtyIsPlaceZero() {
        assertEquals(0, StickColour.huePlace("ff0003"))
    }

    @Test
    fun aMoveOfTheHueFromWhiteGivesTheFullSaturation() {
        for (place in listOf(0, 5, 35)) {
            val colour = StickColour.withHue("ffffff", place)
            assertEquals(place, StickColour.huePlace(colour))
            assertEquals(20, StickColour.saturationPlace(colour))
            assertEquals(1.0, StickColour.toHsv(colour).value)
        }
    }

    @Test
    fun aMoveOfTheHueKeepsTheSaturationPlace() {
        val colour = StickColour.withHue("e051bc", 20)
        assertEquals(20, StickColour.huePlace(colour))
        assertEquals(13, StickColour.saturationPlace(colour))
    }

    @Test
    fun aMoveOfTheSaturationKeepsTheHueAndGivesAPalerColour() {
        val pale = StickColour.withSaturation("ff0000", 10)
        assertEquals(0, StickColour.huePlace(pale))
        assertEquals(10, StickColour.saturationPlace(pale))
        val before = StickColour.toHsv("ff0000").saturation
        assertTrue(StickColour.toHsv(pale).saturation < before)
        val bluish = StickColour.withSaturation("0000ff", 15)
        assertEquals(24, StickColour.huePlace(bluish))
        assertEquals(15, StickColour.saturationPlace(bluish))
    }

    @Test
    fun theEndPlacesGiveTheFullColourAndWhite() {
        assertEquals("ff0000", StickColour.colour(0, 20))
        assertEquals("ffffff", StickColour.colour(7, 0))
        assertEquals(StickColour.colour(0, 20), StickColour.colour(0, 20))
        assertFailsWith<IllegalArgumentException> { StickColour.colour(36, 0) }
        assertFailsWith<IllegalArgumentException> { StickColour.colour(0, 21) }
        assertFailsWith<IllegalArgumentException> { StickColour.colour(-1, 0) }
    }

    @Test
    fun theTracksStartAndEndAtTheRightColours() {
        val hue = StickColour.hueTrack()
        assertEquals(7, hue.size)
        assertEquals("ff0000", hue.first())
        assertEquals(StickColour.colour(0, 20), hue.first())
        assertEquals(StickColour.colour(35, 20), hue.last())
        assertNotEquals(hue.first(), hue.last())
        assertEquals(listOf("ffffff", "0000ff"), StickColour.saturationTrack("8080ff"))
    }

    @Test
    fun aFallOfTheSaturationToZeroAndARiseGiveTheHuePlaceOfBefore() {
        val blue = StickColour.colour(24, 20)
        var last = StickColour.lastHue(blue, 0)
        val white = StickColour.withSaturation(blue, 0, last)
        assertEquals("ffffff", white)
        last = StickColour.lastHue(white, last)
        val risen = StickColour.withSaturation(white, 1, last)
        assertEquals(24, StickColour.huePlace(risen))
        assertEquals(1, StickColour.saturationPlace(risen))
    }

    @Test
    fun theHueOfAGreyIsTheLastHuePlaceAndZeroByDefault() {
        assertEquals(24, StickColour.huePlace("ffffff", 24))
        assertEquals(0, StickColour.huePlace("ffffff"))
        assertEquals(24, StickColour.lastHue("ffffff", 24))
        assertEquals(32, StickColour.lastHue("e051bc", 24))
        assertEquals(24, StickColour.lastHue("808080", 24))
    }

    @Test
    fun theSaturationTrackOfAGreyUsesTheLastHuePlace() {
        assertEquals(listOf("ffffff", "0000ff"), StickColour.saturationTrack("ffffff", 24))
        assertEquals(listOf("ffffff", "ff0000"), StickColour.saturationTrack("ffffff"))
    }

    @Test
    fun aMoveOfTheHueFromAGreyStillGivesTheFullSaturation() {
        val colour = StickColour.withHue("ffffff", 12)
        assertEquals(12, StickColour.huePlace(colour))
        assertEquals(StickColour.SaturationPlaces - 1, StickColour.saturationPlace(colour))
    }

    @Test
    fun everyPlaceGivesSixLowerCaseHexDigits() {
        for (h in 0 until StickColour.HuePlaces) for (s in 0 until StickColour.SaturationPlaces) {
            assertTrue(StickColour.isColour(StickColour.colour(h, s)), "$h $s")
        }
    }

    @Test
    fun aTextThatIsNotSixHexDigitsNeverReachesTheCommand() {
        val function = DeviceFunctionTable.LedColour
        for (text in listOf("", "12345", "1234567", "12345g", "FFFFFF", "#ffffff", "ffffff'; reboot; '", " ffffff", "ffffff\n")) {
            assertFalse(StickColour.isColour(text), text)
            assertFailsWith<IllegalArgumentException>(text) { function.command(text) }
        }
    }

    @Test
    fun theCommandTextOfAColourFromAHueAndASaturation() {
        val set = "settings put system joystick_led_light_picker_color"
        assertEquals("$set '#ffff0000,#ffff0000'", DeviceFunctionTable.LedColour.command(StickColour.colour(0, 20)))
        assertEquals("$set '#ffffffff,#ffffffff'", DeviceFunctionTable.LedColour.command(StickColour.colour(3, 0)))
        val owner = StickColour.colour(32, 13)
        assertEquals("$set '#ff$owner,#ff$owner'", DeviceFunctionTable.LedColour.command(owner))
    }

    @Test
    fun aColourOfTheVendorSetStillHasItsCommand() {
        for (colour in set) assertTrue(DeviceFunctionTable.LedColour.command(colour).contains("'#ff$colour,#ff$colour'"))
    }
}
