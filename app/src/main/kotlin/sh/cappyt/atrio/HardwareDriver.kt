package sh.cappyt.atrio

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.FanCurve
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSource
import sh.cappyt.atrio.driver.ChargeRules
import sh.cappyt.atrio.driver.FanMachine
import sh.cappyt.atrio.driver.FanOrder
import sh.cappyt.atrio.driver.FanRules
import sh.cappyt.atrio.driver.GyroConfig
import sh.cappyt.atrio.driver.HapticRules
import sh.cappyt.atrio.driver.InputKeys
import sh.cappyt.atrio.driver.LedRules
import sh.cappyt.atrio.driver.PanelRules
import sh.cappyt.atrio.driver.ProcessRules
import sh.cappyt.atrio.driver.VideoRules

/** The power state. [charging] is the state of the battery, not of the cable. */
data class Power(val screenOn: Boolean, val charging: Boolean, val level: Int, val shutdown: Boolean = false)

enum class SwapResult { Done, NoSpace, Failed }

/** What the owner must know: the swap file did not change. */
enum class DriverNotice { SwapNoSpace, SwapFailed, SwapBusy }

/** What the driver does to the console. A JVM test gives a fake. */
interface Hardware {
    val power: Flow<Power>

    /** True while the external display is connected. */
    val display: Flow<Boolean>

    /** A direct write to a node. False when it failed. */
    fun write(path: String, value: String): Boolean

    fun read(path: String): String?

    fun temperature(source: String): Double?

    /** Runs [command] as root after the ones before it. Null when the Root Helper did not run it, else its exit code. */
    suspend fun root(command: String): Int?

    /** Tells the watchdog that the fan has the state that the driver wrote. */
    fun confirmFan()

    /** Starts the watchdog when it does not run. */
    suspend fun ensureWatchdog()

    /** Turns the swap file on or off. Null when the Root Helper gave no answer. */
    suspend fun swap(on: Boolean): SwapResult?

    /** Keeps the processor awake for the last write before the console sleeps. */
    fun holdAwake()

    fun keepScreenOn(on: Boolean)
}

/** Gives the input settings to the Controller Driver. */
interface InputConnection {
    fun sendInput(keys: InputKeys): Boolean

    /** The sensor config that the Controller Driver stores, or null when it does not answer. */
    fun gyro(): GyroConfig?

    fun setGyro(config: GyroConfig): Boolean

    /** While [off], no app gets the sticks. The buttons still work. */
    fun turnSticks(off: Boolean): Boolean
}

/** A bind to the Controller Driver for the input settings. */
interface InputClient {
    val connection: StateFlow<InputConnection?>

    fun open()

    fun close()
}

/**
 * Applies the settings keys to the hardware in place of Handheld Settings. It works only between [attach] and [detach],
 * and only while [vendorInstalled] is false. Each function has a coroutine of its own, so a slow one never holds the fan.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HardwareDriver(
    private val hardware: Hardware,
    private val keys: VendorSource,
    private val vendorInstalled: StateFlow<Boolean?>,
    private val input: InputClient,
    private val scope: CoroutineScope,
    private val bootId: () -> String? = ClockLimits::bootId,
    private val log: (String) -> Unit,
) {
    private var job: Job? = null

    @Volatile
    private var notice: (DriverNotice) -> Unit = {}

    /** True while the external display is connected, also while the driver does not work. */
    val display: Flow<Boolean> get() = hardware.display

    /** The connection to the Controller Driver, null while the driver does not work. */
    val controller: StateFlow<InputConnection?> get() = input.connection

    /** Null while the driver does not work or the Controller Driver does not answer. */
    fun gyro(): GyroConfig? = input.connection.value?.gyro()

    fun setGyro(config: GyroConfig): Boolean = input.connection.value?.setGyro(config) ?: false

    @Synchronized
    fun attach(notice: (DriverNotice) -> Unit = {}) {
        this.notice = notice
        val old = job
        old?.cancel()
        job = scope.launch {
            old?.join()
            vendorInstalled.collectLatest { installed -> if (installed == false) drive() }
        }
    }

    @Synchronized
    fun detach() {
        notice = {}
        job?.cancel()
    }

    private suspend fun drive() {
        waitForVendorEnd()
        log("driver started")
        input.open()
        try {
            coroutineScope {
                part("fan") { fan() }
                part("watchdog") { watchdog() }
                part("charge") { charge() }
                part("separation") { separation() }
                part("leds") { leds() }
                part("haptics") { haptics() }
                part("input") { inputSettings() }
                part("sticks") { sticks() }
                part("audio") { audio() }
                part("video") { video() }
                part("display power") { displayPower() }
                part("ultra black") { ultraBlack() }
                part("process limit") { processLimit() }
                part("swap") { swap() }
                part("vendor mouse") { endVendorMouse() }
            }
        } finally {
            // Nobody drives the fan from here until the vendor app or the next attach does.
            fanTo(FanOrder(1, FanRules.SportDuty, null))
            hardware.keepScreenOn(false)
            input.close()
            log("driver stopped")
        }
    }

    /** One function of the driver. An exception starts it again: it must not end the fan loop or the process. */
    private fun CoroutineScope.part(name: String, block: suspend () -> Unit) = launch {
        while (true) {
            try {
                return@launch block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("$name failed: $e")
                delay(5.seconds)
            }
        }
    }

    /** Repeats [command] while the Root Helper does not run it. The caller is cancelled when a newer state comes. */
    private suspend fun rootUntilDone(command: String) {
        while (true) {
            val code = hardware.root(command)
            if (code != null) {
                if (code != 0) log("exit code $code: $command")
                return
            }
            delay(1.seconds)
        }
    }

    /** The process of the vendor app can outlive its package until the restart. A Root Helper that fails does not block. */
    private suspend fun waitForVendorEnd() {
        var failures = 0
        while (failures < 3) {
            when (hardware.root("pidof $HANDHELD_SETTINGS > /dev/null")) {
                0 -> failures = 0
                null -> failures++
                else -> return
            }
            delay(5.seconds)
        }
    }

    private suspend fun fan() {
        var machine: FanMachine? = null
        val stored = observe(VendorKeys.FanMode, VendorKeys.FanSpeed, VendorKeys.FanSource, VendorKeys.FanCurve, VendorKeys.ChargeFan)
        val power = hardware.power.map { it.copy(level = 0) }.distinctUntilChanged()
        combine(stored, power, ::Pair).collectLatest { (values, now) ->
            // A charge that runs when the driver starts is not a new one: the mode of the owner stays.
            val before = machine ?: FanMachine(charging = now.charging)
            val wakes = !before.screenOn && now.screenOn
            val next = before
                .withKeys(
                    values.int(VendorKeys.FanMode), values.int(VendorKeys.FanSpeed), values[VendorKeys.FanSource],
                    FanCurve.of(values[VendorKeys.FanCurve]),
                )
                .withCharging(now.charging && !now.shutdown)
                .copy(screenOn = now.screenOn && !now.shutdown, chargeSmart = values.int(VendorKeys.ChargeFan) != 0)
            machine = next
            if (wakes) delay(AfterScreenOn)
            while (true) {
                val order = next.order(hardware::temperature)
                if (order.nextTick == null) hardware.holdAwake()
                if (fanTo(order)) hardware.confirmFan() else log("fan write failed: $order")
                delay(order.nextTick ?: return@collectLatest)
            }
        }
    }

    private var lastFan: FanOrder? = null

    /** Writes the state, then the duty, and reads both back. */
    private fun fanTo(order: FanOrder): Boolean {
        hardware.write("$FAN/state", order.state.toString())
        hardware.write("$FAN/duty", order.duty.toString())
        val done = hardware.read("$FAN/state")?.trim() == order.state.toString() &&
            hardware.read("$FAN/duty")?.trim() == order.duty.toString()
        if (done && lastFan != order) log("fan applied: state=${order.state} duty=${order.duty}")
        lastFan = order.takeIf { done }
        return done
    }

    private suspend fun watchdog() {
        while (true) {
            hardware.ensureWatchdog()
            delay(60.seconds)
        }
    }

    private suspend fun charge() = observe(VendorKeys.ChargeLimit, VendorKeys.ChargePower).collectLatest {
        rootAll(ChargeRules.limit(it.int(VendorKeys.ChargeLimit), it.int(VendorKeys.ChargePower)))
    }

    /** The level is part of the state: the charger can set its node again, and each new level repairs it. */
    private suspend fun separation() {
        val power = hardware.power.map { it.copy(charging = false) }.distinctUntilChanged()
        combine(observe(VendorKeys.ChargeSeparation), power, ::Pair).collectLatest { (values, now) ->
            val key = values.int(VendorKeys.ChargeSeparation)
            if (now.shutdown) {
                if (key == 1) rootUntilDone("settings put system ${VendorKeys.ChargeSeparation} 0")
            } else {
                rootUntilDone(ChargeRules.separation(key, now.screenOn))
            }
        }
    }

    private suspend fun haptics() = observe(VendorKeys.HapticStrength).collectLatest {
        rootUntilDone(HapticRules.command(it.float(VendorKeys.HapticStrength)))
    }

    private suspend fun leds() {
        var lit = true
        combine(observe(VendorKeys.LedsOn, VendorKeys.LedColour, VendorKeys.LedBrightness), screen(), ::Pair)
            .collectLatest { (values, on) ->
                val wakes = on && !lit
                lit = on
                if (wakes) delay(AfterScreenOn)
                val writes = if (on) {
                    LedRules.writes(values[VendorKeys.LedsOn], values[VendorKeys.LedColour], values.float(VendorKeys.LedBrightness))
                } else {
                    LedRules.Dark
                }
                writes?.forEach { hardware.write(it.path, it.value) }
            }
    }

    private suspend fun inputSettings() {
        val stored = observe(
            VendorKeys.FlipButtonLayout, VendorKeys.NoCreateGamepadButtonLayout, VendorKeys.TriggerMode, VendorKeys.M1,
            VendorKeys.M2, VendorKeys.Back, VendorKeys.LeftDeadZone, VendorKeys.RightDeadZone, VendorKeys.L2DeadZone,
            VendorKeys.R2DeadZone,
        ).map {
            InputKeys(
                flip = it.int(VendorKeys.FlipButtonLayout),
                noGamepad = it.int(VendorKeys.NoCreateGamepadButtonLayout),
                triggerMode = it.int(VendorKeys.TriggerMode),
                m1 = it.int(VendorKeys.M1),
                m2 = it.int(VendorKeys.M2),
                back = it.int(VendorKeys.Back),
                leftDeadZone = it.float(VendorKeys.LeftDeadZone),
                rightDeadZone = it.float(VendorKeys.RightDeadZone),
                l2DeadZone = it.float(VendorKeys.L2DeadZone),
                r2DeadZone = it.float(VendorKeys.R2DeadZone),
            )
        }
        combine(stored, input.connection, ::Pair).collectLatest { (values, connection) ->
            if (connection == null) return@collectLatest
            repeat(4) {
                if (connection.sendInput(values)) return@collectLatest
                delay(500.milliseconds)
            }
            log("the controller driver refused the input settings")
        }
    }

    /** The end of the block gives the sticks back, also when the driver stops. */
    private suspend fun sticks() {
        val off = observe(VendorKeys.SticksOff).map { ClockLimits.read(it[VendorKeys.SticksOff], bootId()) == 1 }
        combine(off, input.connection, ::Pair).distinctUntilChanged().collectLatest { (off, connection) ->
            if (!off || connection == null) return@collectLatest
            try {
                while (!connection.turnSticks(off = true)) delay(1.seconds)
                awaitCancellation()
            } finally {
                connection.turnSticks(off = false)
            }
        }
    }

    private suspend fun audio() = observe(VendorKeys.TvAudio).collectLatest {
        rootUntilDone(VideoRules.audio(onDisplay = it.int(VendorKeys.TvAudio) != 0))
    }

    /** Again at each screen on: the panel starts anew. */
    private suspend fun ultraBlack() = combine(observe(VendorKeys.UltraBlack), screen(), ::Pair).collectLatest { (values, on) ->
        val command = PanelRules.ultraBlack(values.int(VendorKeys.UltraBlack))
        if (on && command != null) {
            delay(AfterScreenOn)
            rootUntilDone(command)
        }
    }

    private suspend fun processLimit() = observe(VendorKeys.ProcessLimit).collectLatest {
        ProcessRules.limit(it.int(VendorKeys.ProcessLimit))?.let { command -> rootUntilDone(command) }
    }

    private suspend fun video() {
        combine(observe(VendorKeys.CloseScreenOnVideo, VendorKeys.AwakeOnVideo), hardware.display.distinctUntilChanged(), ::Pair)
            .collectLatest { (values, connected) ->
                hardware.keepScreenOn(connected && values.int(VendorKeys.AwakeOnVideo) != 0)
                rootAll(VideoRules.commands(connected, values.int(VendorKeys.CloseScreenOnVideo)))
            }
    }

    private suspend fun displayPower() = screen().collectLatest { on ->
        if (on) delay(AfterScreenOn)
        rootUntilDone(VideoRules.power(on))
    }

    private suspend fun swap() {
        delay(10.seconds)
        // One after another: a removal must not start while the file is written. A key that is absent changes nothing.
        observe(VendorKeys.SwapMode).map { it.int(VendorKeys.SwapMode) }.distinctUntilChanged().conflate().collect { mode ->
            if (mode != 0 && mode != 1) return@collect
            val on = mode == 1
            val result = hardware.swap(on)
            if (result == null || result == SwapResult.Done) return@collect
            // The switch goes back to what the console does.
            rootUntilDone("settings put system ${VendorKeys.SwapMode} ${if (on) 0 else 1}")
            notice(
                when {
                    !on -> DriverNotice.SwapBusy
                    result == SwapResult.NoSpace -> DriverNotice.SwapNoSpace
                    else -> DriverNotice.SwapFailed
                },
            )
        }
    }

    /** The removed app can leave its mouse mode on, and then no screen could end it. */
    private suspend fun endVendorMouse() {
        if (keys.read(VendorKeys.MouseMode)?.trim() == "1") rootUntilDone("settings put system ${VendorKeys.MouseMode} 0")
    }

    private suspend fun rootAll(commands: List<String>) = commands.forEach { rootUntilDone(it) }

    private fun screen(): Flow<Boolean> = hardware.power.map { it.screenOn && !it.shutdown }.distinctUntilChanged()

    private fun observe(vararg names: String): Flow<Map<String, String?>> =
        combine(names.map { name -> keys.observe(name).map { name to it } }) { it.toMap() }.distinctUntilChanged()

    private fun Map<String, String?>.int(name: String): Int? = this[name]?.trim()?.toIntOrNull()

    private fun Map<String, String?>.float(name: String): Float? = this[name]?.trim()?.toFloatOrNull()

    companion object {
        const val FAN = "/sys/class/gpio5_pwm2"
        const val HANDHELD_SETTINGS = "com.rp.settings"
        private val AfterScreenOn: Duration = 500.milliseconds
    }
}
