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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A null field is a reading that the Hub cannot read, and a page hides it. */
data class DeviceState(
    val battery: Battery? = null,
    val fanMode: ModeValue? = null,
    val performanceMode: ModeValue? = null,
    val cpuTemperature: Double? = null,
)

/**
 * The four readings. Battery, fan mode and performance mode come from events, and the temperature from a
 * timer. All four are direct reads from the app process, so no Root Helper command runs. Between [stop]
 * and the next [start] no read happens and [state] keeps its last value.
 */
class DeviceReadings(
    private val context: Context,
    private val vendor: VendorSettings = VendorSettings(context.contentResolver),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val readTemperature: () -> Double? = { readCpuTemperature() },
    private val clock: TimeSource = TimeSource.Monotonic,
    private val interval: Duration = 3.seconds,
) {
    private val current = MutableStateFlow(DeviceState())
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
                val temperature = TimerValue<Double>(clock)
                while (true) {
                    temperature.record(readTemperature())
                    current.update { it.copy(cpuTemperature = temperature.current()) }
                    delay(interval)
                }
            }
        }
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
