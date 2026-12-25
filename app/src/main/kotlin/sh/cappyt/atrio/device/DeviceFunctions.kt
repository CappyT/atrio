package sh.cappyt.atrio.device

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.root.RootResult

enum class WriteResult { Done, Failed }

/**
 * The control of one Device Function. [state] is the value that the device holds, and null when the Hub
 * cannot read it. A write never changes [state] by itself: the state follows a read of the device.
 */
class FunctionControl<T : Any> internal constructor(
    val function: DeviceFunction<T>,
    private val root: suspend (String, Duration) -> RootResult,
    private val vendor: VendorSource,
    private val scope: CoroutineScope,
    private val failures: MutableSharedFlow<String>,
) {
    private val current = MutableStateFlow<T?>(null)
    private val lock = Any()
    private var running = false
    private var inFlight: T? = null
    private var waiting: T? = null

    val state: StateFlow<T?> = current

    /** The value that the owner asked for last and the device does not hold yet, or null. */
    val pending: T? get() = synchronized(lock) { waiting ?: inFlight }

    fun refresh() {
        current.value = function.read(vendor::read)
    }

    internal suspend fun follow() {
        vendor.observe(function.readKey).collect { refresh() }
    }

    /**
     * Runs the command, reads the setting again, and tells if the device holds [value]. The time limit is 5 s.
     * [state] shows the value that the read gives, also after a failure.
     */
    suspend fun write(value: T): WriteResult {
        val result = root(function.command(value), WriteLimit)
        refresh()
        val read = current.value
        val done = result is RootResult.Output && result.exitCode == 0 &&
            function.expectedOutput(value)?.let { expected ->
                result.lines.map(String::trim).filter(String::isNotEmpty) == listOf(expected)
            } != false &&
            read != null && function.matches(value, read)
        return if (done) WriteResult.Done else WriteResult.Failed
    }

    /**
     * Asks for [value]. One write runs at a time, and one value waits: a new value replaces the value that
     * waits. The write runs in the scope of the class, so it goes on after the surface closes. A failure goes
     * to the shared flow of [DeviceFunctions.failedWrites].
     */
    fun set(value: T) {
        function.command(value)
        val start = synchronized(lock) {
            if (running) {
                waiting = value
                false
            } else {
                running = true
                inFlight = value
                true
            }
        }
        if (start) scope.launch { drain(value) }
    }

    /**
     * Moves one place from the value that waits, or from [state] when none waits. [direction] is -1 or 1. A
     * table or a slider stops at its ends. From a value that is not in the table, a step selects the first value.
     * When the Hub cannot read a value and none waits, a step does nothing.
     */
    fun step(direction: Int) {
        val values = function.values
        if (values.isEmpty()) return
        val from = pending ?: current.value ?: return
        val index = function.indexOf(from)
        val target = if (index == null) 0 else (index + direction).coerceIn(0, values.lastIndex)
        if (index != target) set(values[target])
    }

    private suspend fun drain(first: T) {
        try {
            var next = first
            while (true) {
                if (write(next) == WriteResult.Failed) failures.tryEmit(function.name)
                val following = synchronized(lock) {
                    val value = waiting
                    waiting = null
                    inFlight = value
                    if (value == null) running = false
                    value
                } ?: return
                next = following
            }
        } catch (e: Throwable) {
            synchronized(lock) {
                running = false
                inFlight = null
                waiting = null
            }
            throw e
        }
    }

    private companion object {
        val WriteLimit = 5.seconds
    }
}

/**
 * Every Device Function of this phase. [root] runs a command as root with a time limit, as `RootShell.run` does.
 * [highestRate] gives the highest refresh rate of the display. Nothing is written until the owner asks.
 */
class DeviceFunctions(
    private val root: suspend (String, Duration) -> RootResult,
    private val vendor: VendorSource,
    highestRate: () -> Float,
    private val scope: CoroutineScope,
    bootId: () -> String? = ClockLimits::bootId,
) {
    private val failures = MutableSharedFlow<String>(extraBufferCapacity = 16)
    private var following: Job? = null

    /** The [DeviceFunction.name] of each write that did not reach the device. */
    val failedWrites: SharedFlow<String> = failures

    private fun <T : Any> control(function: DeviceFunction<T>) = FunctionControl(function, root, vendor, scope, failures)

    val performanceMode = control(DeviceFunctionTable.PerformanceMode)
    val cpuLimit = control(DeviceFunctionTable.cpuLimit(bootId))
    val gpuLimit = control(DeviceFunctionTable.gpuLimit(bootId))
    val fanMode = control(DeviceFunctionTable.FanMode)
    val fanSpeed = control(DeviceFunctionTable.FanSpeed)
    val fanSource = control(DeviceFunctionTable.FanSource)
    val ledsOn = control(DeviceFunctionTable.LedsOn)
    val ledColour = control(DeviceFunctionTable.LedColour)
    val ledBrightness = control(DeviceFunctionTable.LedBrightness)
    val chargeLimit = control(DeviceFunctionTable.ChargeLimit)
    val chargeSeparation = control(DeviceFunctionTable.ChargeSeparation)
    val refreshRate = control(DeviceFunctionTable.refreshRate(highestRate))
    val controllerStyle = control(DeviceFunctionTable.ControllerStyle)
    val triggerMode = control(DeviceFunctionTable.TriggerMode)
    val screenBrightness = control(DeviceFunctionTable.ScreenBrightness)

    val fanCurve = control(DeviceFunctionTable.FanShares)
    val buttonM1 = control(DeviceFunctionTable.button(ExtraButton.M1))
    val buttonM2 = control(DeviceFunctionTable.button(ExtraButton.M2))
    val buttonBack = control(DeviceFunctionTable.button(ExtraButton.Back))
    val leftStickZone = control(DeviceFunctionTable.LeftStickZone)
    val rightStickZone = control(DeviceFunctionTable.RightStickZone)
    val l2Zone = control(DeviceFunctionTable.L2Zone)
    val r2Zone = control(DeviceFunctionTable.R2Zone)
    val mouse = control(DeviceFunctionTable.mouse(bootId))
    val mouseSpeed = control(DeviceFunctionTable.MouseSpeed)
    val mouseScroll = control(DeviceFunctionTable.MouseScroll)
    val mouseStick = control(DeviceFunctionTable.MouseStick)
    val slowCharge = control(DeviceFunctionTable.SlowCharge)
    val keepAwake = control(DeviceFunctionTable.keepAwake(bootId))
    val forceLandscape = control(DeviceFunctionTable.ForceLandscape)
    val networkSpeed = control(DeviceFunctionTable.NetworkSpeed)
    val vibration = control(DeviceFunctionTable.Vibration)
    val equalizer = control(DeviceFunctionTable.Equalizer)
    val equalizerPreset = control(DeviceFunctionTable.EqualizerPreset)
    val equalizerCurve = control(DeviceFunctionTable.EqualizerCurve)
    val swapFile = control(DeviceFunctionTable.SwapFile)
    val tvLandscape = control(DeviceFunctionTable.TvLandscape)
    val tvScreenOff = control(DeviceFunctionTable.TvScreenOff)
    val tvAwake = control(DeviceFunctionTable.TvAwake)
    val tvAudio = control(DeviceFunctionTable.TvAudio)
    val tvMode = control(DeviceFunctionTable.TvOutput)
    val ultraBlack = control(DeviceFunctionTable.UltraBlack)
    val hideHomeBar = control(DeviceFunctionTable.HideHomeBar)
    val chargeFan = control(DeviceFunctionTable.ChargeFan)
    val processLimit = control(DeviceFunctionTable.ProcessLimit)
    val bootMusic = control(DeviceFunctionTable.BootMusic)
    val sticksOff = control(DeviceFunctionTable.sticksOff(bootId))

    private val controls: List<FunctionControl<*>> = listOf(
        performanceMode, cpuLimit, gpuLimit, fanMode, fanSpeed, fanSource, ledsOn, ledColour, ledBrightness, chargeLimit,
        chargeSeparation, refreshRate, controllerStyle, triggerMode, screenBrightness, fanCurve, buttonM1, buttonM2, buttonBack,
        leftStickZone, rightStickZone, l2Zone, r2Zone, mouse, mouseSpeed, mouseScroll, mouseStick, slowCharge, keepAwake,
        forceLandscape, networkSpeed, vibration, equalizer, equalizerPreset, equalizerCurve, swapFile,
        tvLandscape, tvScreenOff, tvAwake, tvAudio, tvMode, ultraBlack, hideHomeBar, chargeFan, processLimit, bootMusic, sticksOff,
    )

    /** Reads each function once and follows the settings until [stop]. A write that waits does not depend on it. */
    @Synchronized
    fun start() {
        if (following != null) return
        controls.forEach { it.refresh() }
        following = scope.launch { controls.forEach { launch { it.follow() } } }
    }

    @Synchronized
    fun stop() {
        following?.cancel()
        following = null
    }
}
