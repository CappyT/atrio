package sh.cappyt.atrio.driver

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.schemes.TouchScheme

class NodeRulesTest {
    private val battery = "/sys/class/qcom-battery"

    @Test
    fun theChargeLimitKeepsTheOrderOfTheVendor() {
        assertEquals(
            listOf("echo 1 > $battery/limit_capacity_charge", "echo 0 > $battery/force_5v", "echo 1 > $battery/soh_protect"),
            ChargeRules.limit(1, null),
        )
        assertEquals(
            listOf("echo 0 > $battery/limit_capacity_charge", "echo 0 > $battery/soh_protect", "echo 1 > $battery/force_5v"),
            ChargeRules.limit(null, 1),
        )
        assertEquals(emptyList(), ChargeRules.limit(7, 7))
    }

    @Test
    fun theSeparationCutsOnlyWithTheScreenOn() {
        assertEquals("echo 0 > $battery/usb_charge_now", ChargeRules.separation(1, screenOn = true))
        for (command in listOf(ChargeRules.separation(1, false), ChargeRules.separation(0, true), ChargeRules.separation(null, true))) {
            assertEquals("echo 1 > $battery/usb_charge_now", command)
        }
    }

    @Test
    fun theLedsGetTheirSwitchAndTheScaledColour() {
        val writes = LedRules.writes("1,0", "#ff7f40ff,#ff0000", 0.5f)!!
        assertEquals(listOf("1", "0", "1-63:32:127", "1-127:0:0"), writes.map { it.value })
        assertEquals(
            listOf("sn3112l/led/enable", "sn3112r/led/enable", "sn3112l/led/brightness", "sn3112r/led/brightness"),
            writes.map { it.path.removePrefix("/sys/class/") },
        )
        assertEquals(listOf("0", "0", "1-21:112:108", "1-21:112:108"), LedRules.writes(null, null, null)!!.map { it.value })
        assertEquals("1-255:0:0", LedRules.writes("1,1", "#ff0000,#ff0000", 9f)!!.last().value)
    }

    @Test
    fun aLedTextThatDoesNotParseWritesNothing() {
        assertNull(LedRules.writes("1", null, null))
        assertNull(LedRules.writes("1,2", null, null))
        assertNull(LedRules.writes("1,1", "#ff0000", null))
        assertNull(LedRules.writes("1,1", "red,blue", null))
        assertNull(LedRules.writes("1,1", null, Float.NaN))
    }

    @Test
    fun theHapticStrengthTakesTheNearestStep() {
        val expected = mapOf(0.2f to 700, 0.6f to 1000, 0.9f to 1300, 1f to 1600, 0f to 700, 0.7f to 1000, null to 1000, 5f to 1600)
        for ((strength, value) in expected) assertEquals("echo $value > /d/haptics/user_vmax_mv", HapticRules.command(strength))
    }

    @Test
    fun theInternalScreenGoesOffOnlyWithADisplayAndTheKey() {
        val panel = "/sys/class/gpio5_pwm2/en_backlight"
        val light = "/sys/class/backlight/panel0-backlight/bl_power"
        assertEquals(listOf("echo 1 > $light", "echo 0 > $panel"), VideoRules.commands(true, null).take(2))
        assertFalse(VideoRules.commands(true, 0).any { light in it || panel in it })
        for (key in listOf(null, 0, 1)) assertEquals(listOf("echo 1 > $panel", "echo 0 > $light"), VideoRules.commands(false, key).take(2))
        assertEquals("settings put global lid_behavior 0", VideoRules.commands(true, 1).last())
        assertEquals("settings put global lid_behavior 1", VideoRules.commands(false, 1).last())
    }

    @Test
    fun onlyTheWordConnectedIsADisplay() {
        assertTrue(VideoRules.connected("connected\n"))
        for (text in listOf("disconnected", "", null)) assertFalse(VideoRules.connected(text))
    }

    /** The list of `StandardGamepadConfig` of the vendor, as `name=code@centre`. */
    @Test
    fun theFallbackIsTheButtonMapOfTheVendor() {
        val expected = "LEFT_JOYSTICK=0@15008000 RIGHT_JOYSTICK=0@85008000 UP=19@15003500 DOWN=20@15005500 LEFT=21@9004500 " +
            "RIGHT=22@21004500 L1=102@9001350 L2=104@15001350 L3=106@21001350 R1=103@79001350 R2=105@85001350 R3=107@91001350 " +
            "SELECT=109@44008750 START=108@56008750 HOME=3@44007200 M1=98@92504000 M2=101@92504000 BACK=4@56007200"
        fun text(scheme: TouchScheme) = scheme.elements.joinToString(" ") { "${it.name}=${it.targetCode}@${it.touchCenter}" }
        val fallback = InputRules.fallback(InputKeys())
        assertEquals(expected, text(fallback))
        assertTrue(fallback.elements.all { it.hidden && it.radius == if (it.isStick) 1500 else 850 })
        assertEquals(listOf(2001, 2002) + List(16) { 2001 }, fallback.elements.map { it.type })
        assertTrue("M1=0@92504000 M2=96@92504000 BACK=97@" in text(InputRules.fallback(InputKeys(m1 = 0, m2 = 96, back = 97))))
    }

    @Test
    fun theInputKeysHaveTheDefaultsOfTheVendor() {
        val none = InputKeys()
        assertEquals("Retroid Pocket Controller", InputRules.gamepadName(none))
        assertEquals("X-Box Controller", InputRules.gamepadName(InputKeys(flip = 1)))
        assertEquals("None Controller", InputRules.gamepadName(InputKeys(flip = 1, noGamepad = 1)))
        assertEquals("gamepad" to "flipped_gamepad", InputRules.header(none).id to InputRules.header(InputKeys(flip = 1)).id)
        fun triggers(mode: Int?) = InputKeys(triggerMode = mode).let { InputRules.analogTriggers(it) to InputRules.digitalTriggers(it) }
        assertEquals(listOf(true to true, true to false, false to true, true to true), listOf(null, 0, 1, 2).map(::triggers))
        assertEquals(listOf(0.05f, 0.05f), InputRules.stickDeadZones(none))
        assertEquals(listOf(0.15f, 0.3f), InputRules.triggerDeadZones(InputKeys(l2DeadZone = 4f, r2DeadZone = 0.3f)))
    }

    @Test
    fun theDisplayTurnsTheScreenUnlessTheOwnerSaysNo() {
        assertTrue(VideoRules.landscape(forced = null, onVideo = null, connected = true))
        assertFalse(VideoRules.landscape(forced = null, onVideo = 0, connected = true))
        assertFalse(VideoRules.landscape(forced = 0, onVideo = 1, connected = false))
        assertTrue(VideoRules.landscape(forced = 1, onVideo = 0, connected = false))
    }
}
