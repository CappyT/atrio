package sh.cappyt.atrio

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import sh.cappyt.atrio.driver.MouseScheme
import sh.cappyt.atrio.driver.MouseSettings
import sh.cappyt.atrio.profiles.ProfileFront
import sh.cappyt.atrio.schemes.SchemeHeader
import sh.cappyt.atrio.schemes.SchemeJson
import sh.cappyt.atrio.schemes.TouchScheme
import sh.cappyt.atrio.store.HubStore

/** One live binder of the Controller Driver. Both calls return false when the driver did not take them. */
interface SchemeConnection {
    fun clearInputs(): Boolean

    fun send(target: SchemeTarget): Boolean
}

/** The bind to the Controller Driver. [connection] is null while there is no binder. */
interface SchemeClient {
    val connection: StateFlow<SchemeConnection?>

    fun open()

    fun close()
}

/**
 * What decides the scheme. [front] is null before the service knows the app in front. [mouseMode] is the mouse mode of the
 * vendor, and [mouse] the one of Atrio, null while it is off.
 */
data class SchemeInput(
    val front: ProfileFront?,
    val overlayPresent: Boolean,
    val unlocked: Boolean,
    val mouseMode: Boolean,
    val schemes: Map<String, String>,
    val mouse: MouseSettings? = null,
)

/** A scheme and its app. The empty scheme has no app, and the mouse scheme has a [header] of its own. */
data class SchemeTarget(val packageName: String?, val scheme: TouchScheme, val header: SchemeHeader? = null) {
    companion object {
        val Empty = SchemeTarget(null, TouchScheme.Empty)
    }
}

internal const val FACTORY_TEST = "com.rp.factorytest"

/** The scheme for [input], or null while the vendor mouse mode owns the Controller Driver. */
fun schemeFor(input: SchemeInput): SchemeTarget? {
    if (input.mouseMode) return null
    if (input.overlayPresent || !input.unlocked) return SchemeTarget.Empty
    val name = (input.front as? ProfileFront.App)?.packageName ?: return SchemeTarget.Empty
    // The calibration needs the plain sticks.
    if (name == FACTORY_TEST) return SchemeTarget.Empty
    if (input.mouse != null) return SchemeTarget(null, MouseScheme.scheme(input.mouse), MouseScheme.Header)
    val scheme = input.schemes[name]?.let(SchemeJson::scheme)?.takeIf { it.on && it.elements.isNotEmpty() }
    return if (scheme == null) SchemeTarget.Empty else SchemeTarget(name, scheme)
}

/**
 * Gives the scheme of the app in front to the Controller Driver. It owns the scheme only while the service is attached
 * and Game Assistant is not on: [gameAssistant] is true, false, or null for not installed. Every call runs on one
 * queue in [scope], and each run reads the newest state. [readMouseMode] reads the vendor mouse mode for a release, which
 * can run with no service attached.
 */
class SchemeDriver(
    private val store: HubStore,
    private val client: SchemeClient,
    private val gameAssistant: StateFlow<Boolean?>,
    private val scope: CoroutineScope,
    private val readMouseMode: () -> Boolean,
    private val handOverLimit: Duration = 5.seconds,
    private val failedText: () -> String,
) {
    private sealed interface Request {
        data object Sync : Request
        class HandOver(val done: CompletableDeferred<Unit>) : Request
        data object ReleaseAtStart : Request
    }

    private val queue = Channel<Request>(Channel.UNLIMITED)
    private var collecting: Job? = null
    private var session: Any? = null

    @Volatile
    private var say: (String) -> Unit = {}

    @Volatile
    private var attached = false

    @Volatile
    private var handingOver = false

    @Volatile
    private var input: SchemeInput? = null

    // Only the queue reads and writes these.
    private var held = false
    private var sentOn: SchemeConnection? = null
    private var sent: SchemeTarget? = null
    private var mouseSeen = false

    // True from the send of a mouse scheme until another scheme arrived.
    private var mouseMayStay = false

    init {
        scope.launch {
            for (request in queue) {
                try {
                    take(request)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A request that fails must not end the queue: the next one sends again.
                    sent = null
                } finally {
                    if (request is Request.HandOver) request.done.complete(Unit)
                }
            }
        }
        scope.launch { gameAssistant.collect { queue.trySend(Request.Sync) } }
        scope.launch { client.connection.collect { queue.trySend(Request.Sync) } }
    }

    /** The service calls it at connect. A second call replaces the first. */
    @Synchronized
    fun attach(
        front: Flow<ProfileFront?>,
        overlayPresent: Flow<Boolean>,
        unlocked: Flow<Boolean>,
        mouseMode: Flow<Boolean>,
        mouse: Flow<MouseSettings?>,
        say: (String) -> Unit,
    ) {
        collecting?.cancel()
        val mine = Any()
        session = mine
        input = null
        attached = true
        this.say = say
        val schemes = store.state.map { it.schemes }
        collecting = scope.launch {
            val state = combine(front, overlayPresent, unlocked, mouseMode, schemes) { app, overlay, open, vendor, stored ->
                SchemeInput(app, overlay, open, vendor, stored)
            }
            combine(state, mouse) { input, settings -> input.copy(mouse = settings) }.distinctUntilChanged().collect {
                synchronized(this@SchemeDriver) {
                    if (session === mine) {
                        input = it
                        queue.trySend(Request.Sync)
                    }
                }
            }
        }
    }

    /** The service calls it at stop. The driver leaves the empty scheme behind. */
    @Synchronized
    fun detach() {
        collecting?.cancel()
        collecting = null
        session = null
        attached = false
        say = {}
        queue.trySend(Request.Sync)
    }

    /**
     * Leaves the empty scheme and sends nothing until [takeBack]. It returns after the last call to the driver, or after
     * [handOverLimit]: a driver that hangs must not keep Game Assistant off.
     */
    suspend fun handOver() {
        handingOver = true
        val done = CompletableDeferred<Unit>()
        queue.trySend(Request.HandOver(done))
        withTimeoutOrNull(handOverLimit) { done.await() }
    }

    fun takeBack() {
        handingOver = false
        queue.trySend(Request.Sync)
    }

    /** The start of the Hub calls it: a service that died can have left a scheme that turns the buttons into touches. */
    fun releaseAtStart() {
        queue.trySend(Request.ReleaseAtStart)
    }

    private val owns: Boolean get() = attached && !handingOver && gameAssistant.value != true

    private suspend fun take(request: Request) {
        when (request) {
            Request.Sync -> if (owns) sync() else if (held) release()
            is Request.HandOver -> if (held) release()
            Request.ReleaseAtStart -> if (!attached && !handingOver && gameAssistant.value != true) {
                hold()
                release()
            }
        }
    }

    private fun hold() {
        if (held) return
        held = true
        client.open()
    }

    private suspend fun sync() {
        hold()
        val first = input ?: return
        if (first.mouseMode) {
            mouseSeen = true
            return
        }
        if (mouseSeen) {
            // Handheld Settings sends its empty scheme when the mouse mode ends.
            delay(AfterMouseMode)
            mouseSeen = false
            sent = null
        }
        var tries = 0
        while (owns) {
            val connection = client.connection.value ?: return
            val target = input?.let(::schemeFor) ?: return
            if (connection === sentOn && target == sent) return
            sent = null
            if (target.header != null) mouseMayStay = true
            if (connection.clearInputs() && connection.send(target)) {
                mouseMayStay = target.header != null
                sentOn = connection
                sent = target
                return
            }
            if (tries++ == RETRIES) {
                say(failedText())
                return
            }
            delay(RetryAfter)
        }
    }

    /**
     * Game Assistant sends its own scheme when it is on, and the vendor mouse mode belongs to Handheld Settings. A mouse
     * scheme of Atrio must not stay: Game Assistant replaces it only at the next change of the app in front.
     */
    private suspend fun release() {
        if ((gameAssistant.value != true || mouseMayStay) && !readMouseMode()) {
            for (attempt in 0..RETRIES) {
                if (attempt > 0) delay(RetryAfter)
                val connection = withTimeoutOrNull(ConnectLimit) { client.connection.first { it != null } } ?: break
                if (connection.clearInputs() && connection.send(SchemeTarget.Empty)) {
                    mouseMayStay = false
                    break
                }
            }
        }
        client.close()
        held = false
        sentOn = null
        sent = null
    }

    private companion object {
        const val RETRIES = 3
        val RetryAfter: Duration = 500.milliseconds
        val AfterMouseMode: Duration = 500.milliseconds
        val ConnectLimit: Duration = 2.seconds
    }
}
