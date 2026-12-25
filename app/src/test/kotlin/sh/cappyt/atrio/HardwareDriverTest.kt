package sh.cappyt.atrio

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.device.VendorSource
import sh.cappyt.atrio.driver.GyroConfig
import sh.cappyt.atrio.driver.InputKeys

@OptIn(ExperimentalCoroutinesApi::class)
class HardwareDriverTest {
    private val state = "${HardwareDriver.FAN}/state"
    private val duty = "${HardwareDriver.FAN}/duty"

    private class FakeKeys : VendorSource {
        val values = MutableStateFlow(mapOf<String, String>())
        override fun read(key: String): String? = values.value[key]
        override fun observe(key: String): Flow<String?> = values.map { it[key] }
        fun set(key: String, value: String) { values.value += key to value }
    }

    private class FakeHardware : Hardware {
        override val power = MutableStateFlow(Power(screenOn = true, charging = false, level = 50))
        override val display = MutableStateFlow(false)
        val nodes = mutableMapOf<String, String>()
        val writes = mutableListOf<String>()
        val commands = mutableListOf<String>()
        var broken = false
        var degrees: Double? = 55.0
        var confirmed = 0
        var vendorRuns = false
        var rootWorks = true
        var swapEnds: CompletableDeferred<Unit>? = null
        var swapFails = false
        var swaps = 0
        var watchdogs = 0
        var screenHeld = false

        override fun write(path: String, value: String): Boolean {
            writes += "$path=$value"
            if (broken) return false
            nodes[path] = value
            return true
        }

        override fun read(path: String) = nodes[path]?.plus("\n")
        override fun temperature(source: String) = degrees

        override suspend fun root(command: String): Int? {
            if (!rootWorks) return null
            if (command.startsWith("pidof")) return if (vendorRuns) 0 else 1
            commands += command
            return 0
        }

        override fun confirmFan() { confirmed++ }
        override suspend fun ensureWatchdog() { watchdogs++ }
        var swapResult: SwapResult? = SwapResult.Done
        val swapCalls = mutableListOf<Boolean>()

        override suspend fun swap(on: Boolean): SwapResult? {
            swaps++
            swapCalls += on
            if (swapFails) throw IOException("no space")
            swapEnds?.await()
            return swapResult
        }
        override fun holdAwake() = Unit
        override fun keepScreenOn(on: Boolean) { screenHeld = on }
    }

    private class FakeInput : InputClient {
        val sent = mutableListOf<InputKeys>()
        var refuse = 0
        var sticksOff: Boolean? = null
        var opened = false
        val config = GyroConfig(sensitivity = 70)
        val live = object : InputConnection {
            override fun sendInput(keys: InputKeys): Boolean = if (refuse > 0) { refuse--; false } else { sent += keys; true }
            override fun gyro(): GyroConfig? = config
            override fun setGyro(config: GyroConfig): Boolean = true
            override fun turnSticks(off: Boolean): Boolean { sticksOff = off; return true }
        }
        override val connection = MutableStateFlow<InputConnection?>(null)
        override fun open() { opened = true; connection.value = live }
        override fun close() { opened = false; connection.value = null }
    }

    private inner class Rig(scope: TestScope, installed: Boolean?) {
        val hardware = FakeHardware()
        val keys = FakeKeys()
        val input = FakeInput()
        val installed = MutableStateFlow(installed)
        val driver = HardwareDriver(hardware, keys, this.installed, input, scope.backgroundScope, bootId = { "boot" }) {}

        val notices = mutableListOf<DriverNotice>()

        fun fan() = hardware.nodes[state] to hardware.nodes[duty]
        fun nothing() = hardware.writes.isEmpty() && hardware.commands.isEmpty() && hardware.watchdogs == 0 && !input.opened
    }

    private fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    private fun TestScope.rig(installed: Boolean? = false, prepare: Rig.() -> Unit = {}) = Rig(this, installed).also {
        it.prepare()
        it.driver.attach { notice -> it.notices += notice }
        runCurrent()
    }

    @Test
    fun nothingIsWrittenWhileTheVendorAppIsInstalledOrNotKnown() = runTest {
        for (installed in listOf(true, null)) {
            val rig = rig(installed)
            rig.keys.set("fan_mode", "5")
            pass(120_000)
            assertTrue(rig.nothing(), "for $installed")
        }
    }

    @Test
    fun theSticksAreOffOnlyInTheStartOfTheKeyAndComeBack() = runTest {
        val rig = rig { keys.set("atrio_sticks_off", "1 older") }
        assertEquals(null, rig.input.sticksOff)
        rig.keys.set("atrio_sticks_off", "1 boot")
        runCurrent()
        assertEquals(true, rig.input.sticksOff)
        rig.keys.set("atrio_sticks_off", "0 boot")
        runCurrent()
        assertEquals(false, rig.input.sticksOff)
    }

    @Test
    fun theVendorAppThatReturnsGivesTheSticksBack() = runTest {
        val rig = rig { keys.set("atrio_sticks_off", "1 boot") }
        assertEquals(true, rig.input.sticksOff)
        rig.installed.value = true
        runCurrent()
        assertEquals(false, rig.input.sticksOff)
    }

    @Test
    fun theSoundGoesToTheDisplayUntilTheOwnerTurnsItOff() = runTest {
        val rig = rig()
        val node = "/sys/devices/platform/soc/soc:extcon-demo/state"
        assertTrue("echo 0 > $node" in rig.hardware.commands)
        rig.keys.set("atrio_tv_audio", "0")
        runCurrent()
        assertEquals("echo 1 > $node", rig.hardware.commands.last())
    }

    @Test
    fun ultraBlackIsWrittenAgainAtEachScreenOn() = runTest {
        val rig = rig()
        fun writes() = rig.hardware.commands.count { it.endsWith("/enhance_color") }
        pass(1_000)
        assertEquals(0, writes())
        rig.keys.set("atrio_ultra_black", "1")
        pass(1_000)
        assertEquals(1, writes())
        rig.hardware.power.value = Power(screenOn = false, charging = false, level = 50)
        pass(1_000)
        rig.hardware.power.value = Power(screenOn = true, charging = false, level = 50)
        pass(1_000)
        assertEquals(2, writes())
    }

    @Test
    fun theProcessLimitChangesNothingUntilTheOwnerSetsIt() = runTest {
        val rig = rig()
        fun last() = rig.hardware.commands.lastOrNull { "max_cached_processes" in it }
        assertEquals(null, last())
        rig.keys.set("process_limit", "2")
        runCurrent()
        assertEquals("device_config put activity_manager max_cached_processes 2", last())
        rig.keys.set("process_limit", "-1")
        runCurrent()
        assertEquals("device_config delete activity_manager max_cached_processes", last())
    }

    @Test
    fun theDriverWaitsForTheEndOfTheVendorProcess() = runTest {
        val rig = rig { hardware.vendorRuns = true }
        pass(60_000)
        assertTrue(rig.nothing())
        rig.hardware.vendorRuns = false
        pass(5_000)
        assertEquals("1" to "12000", rig.fan())
    }

    @Test
    fun aRootHelperThatFailsDoesNotKeepTheFanWithoutADriver() = runTest {
        val rig = rig { hardware.rootWorks = false }
        pass(15_000)
        assertEquals("1" to "12000", rig.fan())
    }

    @Test
    fun theVendorAppThatReturnsStopsTheDriverWithTheFanOn() = runTest {
        val rig = rig { keys.set("fan_mode", "0") }
        assertEquals("0" to "0", rig.fan())
        rig.installed.value = true
        runCurrent()
        assertEquals("1" to "25000", rig.fan())
        assertFalse(rig.input.opened)
        rig.hardware.writes.clear()
        rig.keys.set("fan_mode", "1")
        pass(60_000)
        assertEquals(emptyList(), rig.hardware.writes)
        rig.installed.value = false
        runCurrent()
        assertEquals("1" to "12000", rig.fan())
    }

    @Test
    fun theStateGoesBeforeTheDutyAndSmartFollowsTheTemperature() = runTest {
        val rig = rig { keys.set("fan_mode", "4") }
        assertEquals(listOf("$state=1", "$duty=16000"), rig.hardware.writes.filter { "gpio5" in it })
        rig.hardware.degrees = 65.0
        pass(4_000)
        assertEquals("1" to "22500", rig.fan())
        rig.keys.set("fan_mode", "5")
        runCurrent()
        assertEquals("1" to "25000", rig.fan())
    }

    @Test
    fun aFailedWriteGivesNoHeartbeatAndTheNextTickRepairsIt() = runTest {
        val rig = rig { hardware.broken = true }
        pass(30_000)
        assertEquals(0, rig.hardware.confirmed)
        rig.hardware.broken = false
        pass(10_000)
        assertEquals("1" to "12000", rig.fan())
        assertTrue(rig.hardware.confirmed > 0)
    }

    @Test
    fun offConfirmsTheFanToo() = runTest {
        val rig = rig { keys.set("fan_mode", "0") }
        val before = rig.hardware.confirmed
        pass(30_000)
        assertTrue(rig.hardware.confirmed >= before + 3)
    }

    @Test
    fun theScreenOffStopsTheFanAndCancelsThePendingStart() = runTest {
        val rig = rig()
        val on = rig.hardware.power.value
        rig.hardware.power.value = on.copy(screenOn = false)
        runCurrent()
        assertEquals("0" to "0", rig.fan())
        rig.hardware.power.value = on
        pass(400)
        assertEquals("0" to "0", rig.fan())
        rig.hardware.power.value = on.copy(screenOn = false)
        pass(5_000)
        assertEquals("0" to "0", rig.fan())
        rig.hardware.power.value = on
        pass(500)
        assertEquals("1" to "12000", rig.fan())
    }

    @Test
    fun aChargeMakesTheFanSmartAndLeavesTheKey() = runTest {
        val rig = rig()
        rig.hardware.power.value = Power(screenOn = true, charging = true, level = 50)
        runCurrent()
        assertEquals("1" to "16000", rig.fan())
        rig.hardware.power.value = Power(screenOn = true, charging = false, level = 50)
        runCurrent()
        assertEquals("1" to "12000", rig.fan())
        assertFalse(rig.hardware.commands.any { "fan_mode" in it })
    }

    @Test
    fun aChargeThatRunsAtTheStartOfTheDriverLeavesTheModeOfTheOwner() = runTest {
        val rig = rig {
            keys.set("fan_mode", "0")
            hardware.power.value = Power(screenOn = true, charging = true, level = 50)
        }
        assertEquals("0" to "0", rig.fan())
        rig.hardware.power.value = Power(screenOn = true, charging = true, level = 51)
        pass(20_000)
        assertEquals("0" to "0", rig.fan())
        rig.driver.detach()
        runCurrent()
        rig.driver.attach()
        runCurrent()
        assertEquals("0" to "0", rig.fan())
    }

    @Test
    fun aSwapJobThatHangsHoldsNothing() = runTest {
        val rig = rig {
            keys.set("virtual_memory_mode", "1")
            keys.set("fan_mode", "4")
            hardware.swapEnds = CompletableDeferred()
        }
        pass(9_000)
        assertEquals(0, rig.hardware.swaps)
        pass(1_000)
        assertEquals(1, rig.hardware.swaps)
        rig.hardware.degrees = 85.0
        rig.keys.set("vibrate_strength_value", "1.0")
        pass(4_000)
        assertEquals("1" to "35000", rig.fan())
        assertTrue(rig.hardware.commands.any { "1600" in it })
    }

    @Test
    fun anExceptionInOnePartLeavesTheOthersAlive() = runTest {
        val rig = rig {
            keys.set("virtual_memory_mode", "1")
            keys.set("fan_mode", "4")
            hardware.swapFails = true
        }
        pass(10_000)
        assertEquals(1, rig.hardware.swaps)
        rig.hardware.degrees = 85.0
        pass(4_000)
        assertEquals("1" to "35000", rig.fan())
        rig.hardware.swapFails = false
        pass(20_000)
        assertEquals(2, rig.hardware.swaps)
    }

    @Test
    fun aRootWriteThatFailedArrivesWhenTheHelperWorksAgain() = runTest {
        val rig = rig {
            keys.set("percent_80_charge_limit", "1")
            hardware.rootWorks = false
        }
        pass(20_000)
        assertEquals(emptyList(), rig.hardware.commands)
        rig.hardware.rootWorks = true
        pass(3_000)
        assertTrue(rig.hardware.commands.any { it.startsWith("echo 1 >") && "limit_capacity_charge" in it })
        assertTrue(rig.hardware.commands.any { "bl_power" in it })
    }

    @Test
    fun aNewerValueEndsTheRepeatOfTheOldOne() = runTest {
        val rig = rig { keys.set("percent_80_charge_limit", "1") }
        rig.hardware.commands.clear()
        rig.hardware.rootWorks = false
        rig.keys.set("percent_80_charge_limit", "0")
        pass(3_000)
        rig.keys.set("percent_80_charge_limit", "1")
        pass(3_000)
        rig.hardware.rootWorks = true
        pass(3_000)
        val limits = rig.hardware.commands.filter { "limit_capacity_charge" in it }
        assertEquals(1, limits.size)
        assertTrue(limits[0].startsWith("echo 1"))
    }

    @Test
    fun theSwapFileFollowsTheKeyAndAnAbsentKeyChangesNothing() = runTest {
        val rig = rig()
        pass(20_000)
        assertEquals(emptyList(), rig.hardware.swapCalls)
        rig.keys.set("virtual_memory_mode", "1")
        runCurrent()
        rig.keys.set("virtual_memory_mode", "0")
        runCurrent()
        assertEquals(listOf(true, false), rig.hardware.swapCalls)
        assertEquals(emptyList(), rig.notices)
    }

    private fun TestScope.swapThatFails(key: String, result: SwapResult?) = rig {
        keys.set("virtual_memory_mode", key)
        hardware.swapResult = result
    }.also { pass(10_000) }

    @Test
    fun aSwapFileThatDoesNotChangePutsTheSwitchBackAndSaysSo() = runTest {
        fun check(key: String, result: SwapResult, notice: DriverNotice, back: String) {
            val rig = swapThatFails(key, result)
            assertEquals(listOf(notice), rig.notices)
            assertTrue("settings put system virtual_memory_mode $back" in rig.hardware.commands)
        }
        check("1", SwapResult.NoSpace, DriverNotice.SwapNoSpace, "0")
        check("1", SwapResult.Failed, DriverNotice.SwapFailed, "0")
        check("0", SwapResult.Failed, DriverNotice.SwapBusy, "1")
    }

    @Test
    fun noAnswerOfTheRootHelperLeavesTheSwapSwitch() = runTest {
        val rig = swapThatFails("0", null)
        assertEquals(emptyList(), rig.notices)
        assertFalse(rig.hardware.commands.any { "virtual_memory_mode" in it })
    }

    @Test
    fun theOwnCurveAppliesAtOnce() = runTest {
        val rig = rig { keys.set("fan_mode", "4") }
        rig.keys.set("atrio_fan_curve", "20,60,80,100,100")
        runCurrent()
        assertEquals("1" to "35000", rig.fan())
    }

    @Test
    fun theVendorMouseModeEndsAndTheGyroAnswersOnlyWhileTheDriverWorks() = runTest {
        val rig = rig { keys.set("global_gamepad_to_mouse_mode", "1") }
        assertTrue("settings put system global_gamepad_to_mouse_mode 0" in rig.hardware.commands)
        assertEquals(70, rig.driver.gyro()?.sensitivity)
        rig.installed.value = true
        runCurrent()
        assertEquals(null, rig.driver.gyro())
        assertFalse(rig.driver.setGyro(GyroConfig()))
    }

    @Test
    fun theSeparationFollowsTheScreenAndTheShutdownResetsIt() = runTest {
        val rig = rig { keys.set("is_charging_separation", "1") }
        fun last() = rig.hardware.commands.last { "usb_charge_now" in it || "is_charging" in it }
        assertTrue(last().startsWith("echo 0"))
        rig.hardware.power.value = rig.hardware.power.value.copy(screenOn = false)
        runCurrent()
        assertTrue(last().startsWith("echo 1"))
        rig.hardware.power.value = rig.hardware.power.value.copy(screenOn = true, shutdown = true)
        runCurrent()
        assertEquals("settings put system is_charging_separation 0", last())
        assertEquals("0" to "0", rig.fan())
    }

    @Test
    fun theLedsFollowTheScreen() = runTest {
        val rig = rig { keys.set("joystick_light_enabled", "1,1") }
        val left = "/sys/class/sn3112l/led/enable"
        assertEquals("1", rig.hardware.nodes[left])
        rig.hardware.power.value = rig.hardware.power.value.copy(screenOn = false)
        runCurrent()
        assertEquals("0", rig.hardware.nodes[left])
        rig.hardware.power.value = rig.hardware.power.value.copy(screenOn = true)
        pass(500)
        assertEquals("1", rig.hardware.nodes[left])
    }

    @Test
    fun theInputSettingsGoAtEachConnectAndEachChange() = runTest {
        val rig = rig { input.refuse = 2 }
        pass(1_000)
        assertEquals(1, rig.input.sent.size)
        rig.keys.set("remap_custom_to_m1_value", "96")
        runCurrent()
        assertEquals(96, rig.input.sent.last().m1)
        rig.input.connection.value = null
        runCurrent()
        rig.input.connection.value = rig.input.live
        runCurrent()
        assertEquals(3, rig.input.sent.size)
    }

    @Test
    fun theDisplayTurnsTheInternalScreenOffAndOnAgain() = runTest {
        val rig = rig()
        val panel = "/sys/class/gpio5_pwm2/en_backlight"
        fun last() = rig.hardware.commands.last { panel in it }
        assertEquals("echo 1 > $panel", last())
        rig.hardware.display.value = true
        runCurrent()
        assertEquals("echo 0 > $panel", last())
        assertTrue(rig.hardware.screenHeld)
        rig.hardware.display.value = false
        runCurrent()
        assertEquals("echo 1 > $panel", last())
        assertFalse(rig.hardware.screenHeld)
    }

    @Test
    fun theWatchdogIsCheckedEachMinuteAndTheStopLeavesTheFanOn() = runTest {
        val rig = rig { keys.set("fan_mode", "0") }
        pass(120_000)
        assertEquals(3, rig.hardware.watchdogs)
        rig.driver.detach()
        runCurrent()
        assertEquals("1" to "25000", rig.fan())
        rig.driver.attach()
        runCurrent()
        assertEquals("0" to "0", rig.fan())
    }
}
