package sh.cappyt.atrio.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

/** A null field is a reading that the Hub cannot read, and a page hides it. */
data class DeviceState(
    val battery: Battery? = null,
    val fanMode: ModeValue? = null,
    val performanceMode: ModeValue? = null,
    val cpuTemperature: Double? = null,
    val fanSpeed: Int? = null,
    /** Watts, negative while the battery gives power. Format it with [powerText]. */
    val power: Double? = null,
    /** Frames per second of the whole screen, from the bar readings. */
    val frameRate: Int? = null,
    /** Percent of the CPU in use, from the bar readings. */
    val cpuLoad: Int? = null,
    /** GB of memory in use, from the bar readings. Format it with [memoryText]. */
    val memoryUsed: Double? = null,
)

/**
 * The four readings of phase 1 and, after [setFunctionReadings], the fan speed and the power. After
 * [setBarReadings], the frame rate, the CPU load, the memory in use, the temperature and the power each [barInterval].
 * Battery, fan mode and performance mode come from events, and the other values from a timer. All but the frame
 * rate and the CPU load are direct reads from the app process: those two come from one call of [readRoot]. Between
 * [stop] and the next [start] no read happens and [state] keeps its last value.
 */
class DeviceReadings(
    private val context: Context,
    private val vendor: VendorSettings = VendorSettings(context.contentResolver),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    readTemperature: () -> Double? = { readCpuTemperature() },
    interval: Duration = 3.seconds,
    readFan: () -> Int? = { readFanSpeed() },
    readPower: () -> Double? = { readBatteryPower() },
    barInterval: Duration = 1.seconds,
    readMemory: () -> Double? = { readMemoryUsed(context) },
    readRoot: suspend (command: String, limit: Duration) -> RootResult = { _, _ ->
        RootResult.Failure(RootFailure.NotAvailable)
    },
    clock: TimeSource = TimeSource.Monotonic,
) {
    private val current = MutableStateFlow(DeviceState())
    private val polled = PolledReadings(
        { transform -> current.update(transform) },
        readTemperature, interval, readFan, readPower, barInterval, readMemory, readRoot, clock,
    )
    private val loops = ReadingLoops(scope, polled) {
        launch { batteryChanges().collect { b -> current.update { it.copy(battery = b) } } }
        launch {
            vendor.observeInt(VendorKeys.FanMode).collect { v ->
                current.update { it.copy(fanMode = v?.let(VendorModes.Fan::of)) }
            }
        }
        launch {
            vendor.observeInt(VendorKeys.PerformanceMode).collect { v ->
                current.update { it.copy(performanceMode = v?.let(VendorModes.Performance::of)) }
            }
        }
    }

    val state: StateFlow<DeviceState> = current

    fun start() = loops.start(observe = true)

    /** Turns the fan speed and the power on or off. Off hides both values. */
    fun setFunctionReadings(on: Boolean) = polled.setFunctionReadings(on)

    /** Turns the readings of the bar on or off. Off hides the frame rate, the CPU load and the memory. */
    fun setBarReadings(on: Boolean) = polled.setBarReadings(on)

    fun stop() = loops.stop()

    /**
     * Runs the readings that [open] (the Overlay) and [barShown] ask for. The bar alone runs the bar readings: the
     * battery, the fan mode and the performance mode are read only while [open].
     */
    fun sync(open: Boolean, barShown: Boolean) = loops.sync(open, barShown)

    private fun batteryChanges(): Flow<Battery?> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(parse(intent))
            }
        }
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) trySend(parse(sticky))
        awaitClose { context.unregisterReceiver(receiver) }
    }

    private fun parse(intent: Intent): Battery? = battery(
        intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
        intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
        intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING,
    )
}

/** The two loops of [DeviceReadings]: the timers of [polled], and the event sources that [observers] launches. */
internal class ReadingLoops(
    private val scope: CoroutineScope,
    private val polled: PolledReadings,
    private val observers: suspend CoroutineScope.() -> Unit,
) {
    private var running: Job? = null
    private var observing: Job? = null

    @Synchronized
    fun start(observe: Boolean) {
        if (running == null) running = scope.launch { polled.run() }
        if (observe) {
            if (observing == null) observing = scope.launch(block = observers)
        } else {
            observing?.cancel()
            observing = null
        }
    }

    @Synchronized
    fun stop() {
        running?.cancel()
        running = null
        observing?.cancel()
        observing = null
    }

    fun sync(open: Boolean, barShown: Boolean) {
        val on = open || barShown
        if (on) start(observe = open) else stop()
        polled.setBarReadings(on)
        polled.setFunctionReadings(open)
    }
}

/** The readings that a timer drives. [update] applies a change to the [DeviceState]. */
internal class PolledReadings(
    private val update: ((DeviceState) -> DeviceState) -> Unit,
    private val readTemperature: () -> Double?,
    private val interval: Duration,
    private val readFan: () -> Int?,
    private val readPower: () -> Double?,
    private val barInterval: Duration,
    private val readMemory: () -> Double?,
    private val readRoot: suspend (command: String, limit: Duration) -> RootResult,
    private val clock: TimeSource,
) {
    private val functionReadings = MutableStateFlow(false)
    private val barReadings = MutableStateFlow(false)

    fun setFunctionReadings(on: Boolean) {
        functionReadings.value = on
    }

    fun setBarReadings(on: Boolean) {
        barReadings.value = on
    }

    suspend fun run() = coroutineScope {
        launch {
            while (true) {
                // A read that fails gives null, which hides the value.
                val temperature = readTemperature()
                update { it.copy(cpuTemperature = temperature) }
                delay(interval)
            }
        }
        launch {
            functionReadings.collectLatest { on ->
                if (!on) {
                    update { it.copy(fanSpeed = null, power = if (barReadings.value) it.power else null) }
                    return@collectLatest
                }
                while (true) {
                    val fan = readFan()
                    val power = readPower()
                    update { it.copy(fanSpeed = fan, power = power) }
                    delay(interval)
                }
            }
        }
        launch {
            barReadings.collectLatest { on ->
                if (!on) {
                    update {
                        it.copy(
                            frameRate = null,
                            cpuLoad = null,
                            memoryUsed = null,
                            power = if (functionReadings.value) it.power else null,
                        )
                    }
                    return@collectLatest
                }
                val sampler = BarSampler(clock)
                while (true) {
                    val calledAt = sampler.now()
                    val root = sampler.sample(readRoot(BAR_COMMAND, BAR_LIMIT), calledAt)
                    val memory = readMemory()
                    val temperature = readTemperature()
                    val power = readPower()
                    update {
                        it.copy(
                            frameRate = root.frameRate,
                            cpuLoad = root.cpuLoad,
                            memoryUsed = memory,
                            cpuTemperature = temperature,
                            power = power,
                        )
                    }
                    delay(barInterval)
                }
            }
        }
    }
}
