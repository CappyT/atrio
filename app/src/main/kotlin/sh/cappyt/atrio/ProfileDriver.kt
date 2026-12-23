package sh.cappyt.atrio

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.FunctionControl
import sh.cappyt.atrio.device.WriteResult
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEvent
import sh.cappyt.atrio.profiles.ProfileFront
import sh.cappyt.atrio.profiles.ProfileValue
import sh.cappyt.atrio.profiles.step
import sh.cappyt.atrio.store.HubStore

private const val SPEED_STEP = 5
private const val SPEED_MAX = 100

/**
 * Applies the profile of the app in front and gives the values of before back. Each event runs on one queue in
 * [scope], so two applies never overlap. [text] gives the text of a string resource for a failed write. [bootId] names this
 * start of the console: the clock limits of before end with it.
 */
class ProfileDriver(
    private val store: HubStore,
    private val functions: DeviceFunctions,
    private val scope: CoroutineScope,
    private val text: (Int) -> String,
    private val afterPerformance: Duration = 300.milliseconds,
    private val bootId: () -> String? = ClockLimits::bootId,
) {
    private val queue = Channel<Request>(Channel.UNLIMITED)
    private val frontState = MutableStateFlow<ProfileFront?>(null)
    private var collecting: Job? = null
    private var say: (String) -> Unit = {}

    @Volatile
    private var attached = false

    /** The last front that the service gave, or null before the first one. */
    val front: StateFlow<ProfileFront?> = frontState

    // The front and the live flag of the last `Front` event that the queue took. Only the queue reads and writes them.
    private var queuedFront: ProfileFront? = null
    private var queuedLive = false

    init {
        scope.launch {
            for (request in queue) {
                try {
                    take(request)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // An event that fails must not end the queue: the next event reads the device again.
                }
            }
        }
    }

    /** The service gives its `Front` events at connect. A second call replaces the first. */
    @Synchronized
    fun attach(fronts: Flow<ProfileEvent.Front>, say: (String) -> Unit) {
        collecting?.cancel()
        this.say = say
        attached = true
        collecting = scope.launch {
            fronts.collect {
                synchronized(this@ProfileDriver) {
                    if (attached) {
                        frontState.value = it.front
                        queue.trySend(Request.Event(it))
                    }
                }
            }
        }
    }

    /** The service calls it at stop. The values of before return after the apply that runs. */
    @Synchronized
    fun detach() {
        collecting?.cancel()
        collecting = null
        attached = false
        frontState.value = null
        queue.trySend(Request.Event(ProfileEvent.Stop))
    }

    /**
     * The editor calls it after it stored or removed the profile of [packageName]. With no service attached it does
     * nothing. The queue builds the event, so a save never races a change of the front.
     */
    fun edited(packageName: String) {
        if (!attached) return
        queue.trySend(Request.Edit(packageName))
    }

    private sealed interface Request {
        data class Event(val event: ProfileEvent) : Request
        data class Edit(val packageName: String) : Request
    }

    private suspend fun take(request: Request) {
        val event = when (request) {
            is Request.Event -> request.event.also(::remember)
            is Request.Edit -> ProfileEvent.Edited(request.packageName, queuedFront ?: return, queuedLive)
        }
        run(event)
    }

    private fun remember(event: ProfileEvent) {
        when (event) {
            is ProfileEvent.Front -> {
                queuedFront = event.front
                queuedLive = event.returnLive
            }
            ProfileEvent.Stop -> queuedFront = null
            is ProfileEvent.Edited -> Unit
        }
    }

    private suspend fun run(event: ProfileEvent) {
        val current = store.state.value
        val profiles = current.profiles.mapNotNull { (name, text) -> ProfileCodec.profile(text)?.let { name to it } }.toMap()
        val state = current.profileState?.let { ProfileCodec.state(it, profiles, bootId()) }
        val step = step(state, event, profiles, readDevice())
        store.updateNow { it.copy(profileState = step.next?.let { next -> ProfileCodec.text(next, bootId()) }) }
        val target = step.target.filter { (value, number) -> number in control(value).function.values }
        for (value in ProfileValue.writeOrder) {
            val wanted = target[value] ?: continue
            val control = control(value)
            if (readOne(value, control) == wanted) continue
            write(control, wanted)
            if (value == ProfileValue.Performance) delay(afterPerformance)
        }
    }

    private fun readDevice(): Map<ProfileValue, Int> = buildMap {
        for (value in ProfileValue.entries) readOne(value, control(value))?.let { put(value, it) }
    }

    /** Reads the device again. A value that the function does not take is null, but a fan speed snaps to its step. */
    private fun readOne(value: ProfileValue, control: FunctionControl<Int>): Int? {
        control.refresh()
        val read = control.state.value ?: return null
        val number = if (value == ProfileValue.FanSpeed) snapSpeed(read) else read
        return number.takeIf { it in control.function.values }
    }

    private fun snapSpeed(speed: Int): Int = ((speed + SPEED_STEP / 2) / SPEED_STEP * SPEED_STEP).coerceIn(0, SPEED_MAX)

    private suspend fun write(control: FunctionControl<Int>, wanted: Int) {
        val failed = try {
            control.write(wanted) == WriteResult.Failed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            true
        }
        if (failed) failedWriteText(control.function.name)?.let { say(text(it)) }
    }

    private fun control(value: ProfileValue): FunctionControl<Int> = when (value) {
        ProfileValue.Performance -> functions.performanceMode
        ProfileValue.FanMode -> functions.fanMode
        ProfileValue.FanSpeed -> functions.fanSpeed
        ProfileValue.RefreshRate -> functions.refreshRate
        ProfileValue.ControllerStyle -> functions.controllerStyle
        ProfileValue.TriggerMode -> functions.triggerMode
        ProfileValue.CpuLimit -> functions.cpuLimit
        ProfileValue.GpuLimit -> functions.gpuLimit
    }
}

/**
 * Builds the `Front` events of the service. Every call runs on the main thread, so the front and the live flag that
 * one event holds never race. [isLive] reads the live flag, [endLive] clears it, [emit] gives the event to the driver.
 */
class FrontEvents(
    private val isLive: () -> Boolean,
    private val endLive: () -> Unit,
    private val emit: (ProfileEvent.Front) -> Unit,
) {
    private var last: ProfileFront? = null

    /** A second activity of the same app is no event, and neither is [Front.Nothing]. */
    fun onFront(front: Front) {
        val next = when (front) {
            Front.Nothing -> return
            Front.Hub -> ProfileFront.Hub
            is Front.App -> ProfileFront.App(front.packageName)
        }
        if (next == last) return
        last = next
        emit(ProfileEvent.Front(next, isLive()))
        if (next is ProfileFront.App) endLive()
    }

    /** The front that the read at attach gave. It counts only while no window event came first. */
    fun onInitial(front: Front) {
        if (last == null) onFront(front)
    }

    /** The live flag that turns false while the Hub is in front releases the profile. */
    fun onLive(live: Boolean) {
        if (!live && last == ProfileFront.Hub) emit(ProfileEvent.Front(ProfileFront.Hub, false))
    }
}
