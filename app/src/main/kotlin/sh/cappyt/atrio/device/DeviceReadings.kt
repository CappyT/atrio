package sh.cappyt.atrio.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A null field is a reading that the Hub cannot read, and a page hides it. */
data class DeviceState(
    val battery: Battery? = null,
    val fanMode: ModeValue? = null,
    val performanceMode: ModeValue? = null,
    val cpuTemperature: Double? = null,
    val fanSpeed: Int? = null,
    /** Watts, negative while the battery gives power. Format it with [powerText]. */
    val power: Double? = null,
)

/**
 * The four readings of phase 1 and, after [setFunctionReadings], the fan speed and the power. Battery, fan
 * mode and performance mode come from events, and the other values from a timer. All are direct reads from
 * the app process, so no Root Helper command runs. Between [stop] and the next [start] no read happens and
 * [state] keeps its last value.
 */
class DeviceReadings(
    private val context: Context,
    private val vendor: VendorSettings = VendorSettings(context.contentResolver),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val readTemperature: () -> Double? = { readCpuTemperature() },
    private val interval: Duration = 3.seconds,
    private val readFan: () -> Int? = { readFanSpeed() },
    private val readPower: () -> Double? = { readBatteryPower() },
) {
    private val current = MutableStateFlow(DeviceState())
    private val functionReadings = MutableStateFlow(false)
    private var running: Job? = null

    val state: StateFlow<DeviceState> = current

    @Synchronized
    fun start() {
        if (running != null) return
        running = scope.launch {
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
            launch {
                while (true) {
                    // A read that fails gives null, which hides the value.
                    val temperature = readTemperature()
                    current.update { it.copy(cpuTemperature = temperature) }
                    delay(interval)
                }
            }
            launch {
                functionReadings.collectLatest { on ->
                    if (!on) {
                        current.update { it.copy(fanSpeed = null, power = null) }
                        return@collectLatest
                    }
                    while (true) {
                        val fan = readFan()
                        val power = readPower()
                        current.update { it.copy(fanSpeed = fan, power = power) }
                        delay(interval)
                    }
                }
            }
        }
    }

    /** Turns the fan speed and the power on or off. Off hides both values. */
    fun setFunctionReadings(on: Boolean) {
        functionReadings.value = on
    }

    @Synchronized
    fun stop() {
        running?.cancel()
        running = null
    }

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
