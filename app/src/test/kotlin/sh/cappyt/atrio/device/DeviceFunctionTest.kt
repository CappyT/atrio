package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeviceFunctionTest {
    private val set = "settings put system"

    private fun reader(vararg pairs: Pair<String, String>): (String) -> String? = pairs.toMap()::get

    private val none = reader()

    private fun <T : Any> DeviceFunction<T>.readOf(key: String, text: String?): T? =
        read(if (text == null) none else reader(key to text))

    // Commands

    @Test
    fun performanceModeWritesTheSettingAndTheProperty() {
        val expected = "$set performance_mode 2 && setprop persist.vendor.debug.mode 2 && getprop persist.vendor.debug.mode"
        assertEquals(expected, DeviceFunctionTable.PerformanceMode.command(2))
        assertEquals("2", DeviceFunctionTable.PerformanceMode.expectedOutput(2))
    }

    @Test
    fun theTvModeWritesItsPropertiesAndTheKeyLast() {
        val t = DeviceFunctionTable.TvOutput
        assertEquals(
            "setprop persist.vendor.dp.hdisplay 1920 && setprop persist.vendor.dp.vdisplay 1080 && setprop persist.vendor.dp.fps 240 && " +
                "setprop persist.panel.rds.orientation 0 && setprop persist.vendor.dp.select 1 && $set atrio_tv_mode 7",
            t.command(7),
        )
        assertTrue("setprop persist.panel.rds.orientation 270 && setprop persist.vendor.dp.select 1" in t.command(1))
        assertEquals("setprop persist.panel.rds.orientation 0 && setprop persist.vendor.dp.select 0 && $set atrio_tv_mode 0", t.command(0))
        assertEquals(0, t.read(none))
    }

    @Test
    fun theSwitchesOfTheTvAreOnUntilTheOwnerTurnsThemOff() {
        val t = DeviceFunctionTable
        for (function in listOf(t.TvLandscape, t.TvScreenOff, t.TvAwake, t.TvAudio, t.ChargeFan)) assertEquals(true, function.read(none), function.name)
        for (function in listOf(t.UltraBlack, t.HideHomeBar, t.BootMusic)) assertEquals(false, function.read(none), function.name)
        assertEquals(false, t.TvLandscape.readOf("force_landscape_when_output_video", "0"))
        assertEquals("settings put global hide_nav_bar 1", t.HideHomeBar.command(true))
        assertEquals(true, t.HideHomeBar.readOf("global:hide_nav_bar", "1"))
        assertEquals(-1, t.ProcessLimit.read(none))
        assertEquals("$set process_limit -1", t.ProcessLimit.command(-1))
    }

    @Test
    fun eachValueOfTheTableHasItsCommand() {
        val t = DeviceFunctionTable
        assertEquals(listOf(0, 1, 4, 5, 6).map { "$set fan_mode $it" }, listOf(0, 1, 4, 5, 6).map(t.FanMode::command))
        assertEquals("$set fan_speed 50", t.FanSpeed.command(50))
        assertEquals("$set fan_thermal_management_area GPU", t.FanSource.command("GPU"))
        assertEquals("$set fan_thermal_management_area CPU", t.FanSource.command("CPU"))
        assertEquals("$set joystick_light_enabled 1,1", t.LedsOn.command(true))
        assertEquals("$set joystick_light_enabled 0,0", t.LedsOn.command(false))
        assertEquals("$set joystick_led_light_picker_color '#ff00ff00,#ff00ff00'", t.LedColour.command("00ff00"))
        assertEquals("$set led_light_brightness_percent 0.35", t.LedBrightness.command(0.35))
        assertEquals("$set led_light_brightness_percent 1.00", t.LedBrightness.command(1.0))
        assertEquals("$set percent_80_charge_limit 1", t.ChargeLimit.command(true))
        assertEquals("$set percent_80_charge_limit 0", t.ChargeLimit.command(false))
        assertEquals("$set is_charging_separation 1", t.ChargeSeparation.command(true))
        assertEquals("$set is_charging_separation 0", t.ChargeSeparation.command(false))
        assertEquals((0..2).map { "$set trigger_input_mode $it" }, (0..2).map(t.TriggerMode::command))
        assertEquals("$set screen_brightness 255", t.ScreenBrightness.command(255))
    }

    @Test
    fun refreshRateWritesBothKeysWithOneValue() {
        val rate = DeviceFunctionTable.refreshRate { 120.00001f }
        assertEquals(listOf(60, 120), rate.values)
        assertEquals("$set min_refresh_rate 60.0 && $set peak_refresh_rate 60.0", rate.command(60))
        assertEquals("$set min_refresh_rate 120.00001 && $set peak_refresh_rate 120.00001", rate.command(120))
    }

    @Test
    fun controllerStyleWritesThreeKeys() {
        val style = DeviceFunctionTable.ControllerStyle
        val flip = "$set flip_button_layout"
        val none = "$set no_create_gamepad_button_layout 0"
        assertEquals("$set temp_abxy_layout_mode 0 && ${flip} 1 && $none", style.command(0))
        assertEquals("$set temp_abxy_layout_mode 1 && ${flip} 0 && $none", style.command(1))
    }

    @Test
    fun everyCommandFitsInOneInlineCall() {
        val t = DeviceFunctionTable
        val all = listOf(
            t.PerformanceMode.command(2), t.ControllerStyle.command(0), t.LedColour.command("ff008c"),
            t.refreshRate { 120.00001f }.command(120),
        )
        for (command in all) assertTrue(command.length <= 180, "$command has ${command.length} bytes")
    }

    @Test
    fun aValueOutsideTheTableIsNeverSent() {
        assertFailsWith<IllegalArgumentException> { DeviceFunctionTable.FanMode.command(2) }
        assertFailsWith<IllegalArgumentException> { DeviceFunctionTable.FanSource.command("CPU; reboot") }
        assertFailsWith<IllegalArgumentException> { DeviceFunctionTable.LedColour.command("12345g") }
        assertFailsWith<IllegalArgumentException> { DeviceFunctionTable.ScreenBrightness.command(0) }
        assertFailsWith<IllegalArgumentException> { DeviceFunctionTable.ScreenBrightness.command(256) }
    }

    // Read rules

    @Test
    fun aSettingThatIsNotSetReadsAsItsDefault() {
        val t = DeviceFunctionTable
        assertEquals(1, t.FanMode.readOf("fan_mode", null))
        assertEquals(0, t.FanSpeed.readOf("fan_speed", null))
        assertEquals("CPU", t.FanSource.readOf("fan_thermal_management_area", null))
        assertEquals(2, t.TriggerMode.readOf("trigger_input_mode", null))
    }

    @Test
    fun aSettingThatIsNotSetAndHasNoDefaultReadsAsNull() {
        val t = DeviceFunctionTable
        assertNull(t.PerformanceMode.readOf("performance_mode", null))
        assertNull(t.LedsOn.readOf("joystick_light_enabled", null))
        assertNull(t.LedColour.readOf("joystick_led_light_picker_color", null))
        assertNull(t.LedBrightness.readOf("led_light_brightness_percent", null))
        assertNull(t.ChargeLimit.readOf("percent_80_charge_limit", null))
        assertNull(t.ChargeSeparation.readOf("is_charging_separation", null))
        assertNull(t.refreshRate { 120f }.readOf("peak_refresh_rate", null))
        assertNull(t.ControllerStyle.readOf("temp_abxy_layout_mode", null))
        assertNull(t.ScreenBrightness.readOf("screen_brightness", null))
    }

    @Test
    fun refreshRateRoundsTheHighRate() {
        val rate = DeviceFunctionTable.refreshRate { 120.00001f }
        assertEquals(120, rate.readOf("peak_refresh_rate", "120.00001"))
        assertEquals(60, rate.readOf("peak_refresh_rate", "60.0"))
        assertEquals(90, rate.readOf("peak_refresh_rate", "90.0"))
    }

    @Test
    fun ledColourIsTheLastSixDigitsOfTheFirstColour() {
        val colour = DeviceFunctionTable.LedColour
        val key = "joystick_led_light_picker_color"
        assertEquals("ff6700", colour.readOf(key, "#ffff6700,#ff0000ff"))
        assertEquals("ff6700", colour.readOf(key, "#FFFF6700,#FFFF6700"))
        assertEquals("ff6700", colour.readOf(key, "#ff6700,#ff6700"))
        assertEquals("ff6700", colour.readOf(key, "ff6700"))
        assertNull(colour.readOf(key, "red"))
        assertEquals("123456", colour.readOf(key, "#ff123456,#ff123456"))
    }

    @Test
    fun ledBrightnessReadsADecimalNumber() {
        val brightness = DeviceFunctionTable.LedBrightness
        assertEquals(0.35, brightness.readOf("led_light_brightness_percent", "0.35"))
        assertEquals(1.0, brightness.readOf("led_light_brightness_percent", "1"))
        assertNull(brightness.readOf("led_light_brightness_percent", "0,35"))
        assertTrue(brightness.matches(0.35, 0.3501))
        assertTrue(!brightness.matches(0.35, 0.36))
    }

    @Test
    fun ledsAreOnWhenTheTextHoldsAOne() {
        val leds = DeviceFunctionTable.LedsOn
        assertEquals(true, leds.readOf("joystick_light_enabled", "1,1"))
        assertEquals(true, leds.readOf("joystick_light_enabled", "0,1"))
        assertEquals(false, leds.readOf("joystick_light_enabled", "0,0"))
    }

    @Test
    fun aRawDutyOver100IsAPercent() {
        val speed = DeviceFunctionTable.FanSpeed
        assertEquals(50, speed.readOf("fan_speed", "50"))
        assertEquals(100, speed.readOf("fan_speed", "100"))
        assertEquals(0, speed.readOf("fan_speed", "25000"))
        assertEquals(50, speed.readOf("fan_speed", "37500"))
        assertEquals(100, speed.readOf("fan_speed", "50000"))
        assertEquals(100, speed.readOf("fan_speed", "60000"))
        assertEquals(0, speed.readOf("fan_speed", "101"))
    }

    @Test
    fun aValueOutsideTheTableKeepsItsText() {
        val t = DeviceFunctionTable
        assertEquals(7, t.FanMode.readOf("fan_mode", "7"))
        assertNull(t.FanMode.indexOf(7))
        assertEquals("NPU", t.FanSource.readOf("fan_thermal_management_area", "NPU"))
        assertNull(t.FanSource.indexOf("NPU"))
        assertNull(t.ChargeLimit.readOf("percent_80_charge_limit", "2"))
        assertNull(t.FanMode.readOf("fan_mode", "x"))
    }

    // Sliders

    @Test
    fun brightnessSliderPlacesWriteOneTo255() {
        val values = DeviceFunctionTable.ScreenBrightness.values
        assertEquals(21, values.size)
        assertEquals(1, values.first())
        assertEquals(255, values.last())
        assertEquals(128, values[10])
        assertEquals(65, values[5])
        assertEquals(values.sorted(), values)
        assertEquals(values.distinct(), values)
    }

    @Test
    fun aReadOfZeroShowsPlaceZero() {
        val brightness = DeviceFunctionTable.ScreenBrightness
        assertEquals(0, brightness.indexOf(0))
        assertEquals(0, brightness.indexOf(1))
        assertEquals(20, brightness.indexOf(255))
        assertEquals(12, brightness.indexOf(148))
    }

    @Test
    fun otherSlidersHave21Places() {
        assertEquals((0..20).map { it * 5 }, DeviceFunctionTable.FanSpeed.values)
        assertEquals(21, DeviceFunctionTable.LedBrightness.values.size)
        assertEquals(0.0, DeviceFunctionTable.LedBrightness.values.first())
        assertEquals(1.0, DeviceFunctionTable.LedBrightness.values.last())
        assertEquals(7, DeviceFunctionTable.FanSpeed.indexOf(37))
    }
}
