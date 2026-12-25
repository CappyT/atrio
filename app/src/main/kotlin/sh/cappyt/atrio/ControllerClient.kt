package sh.cappyt.atrio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.driver.GyroConfig
import sh.cappyt.atrio.driver.InputKeys
import sh.cappyt.atrio.driver.InputRules
import sh.cappyt.atrio.driver.ParcelSource
import sh.cappyt.atrio.schemes.ParcelSink
import sh.cappyt.atrio.schemes.SchemeParcel

private const val TAG = "AtrioSchemes"
private const val DESCRIPTOR = "com.ro.mapping.sdk.IServerApi"
private const val LISTENER = "com.ro.mapping.sdk.listener.OnInputEventListener"
private const val ACTION = "com.ro.mapping.action.MAPPING_SERVICE"
private const val PACKAGE = "com.rp.mapping"
private const val GET_VERSION = 1
private const val ADD_LISTENER = 2
private const val REMOVE_LISTENER = 3
private const val SET_SCHEME = 4
private const val SET_FALLBACK = 6
private const val CLEAR_INPUTS = 7
private const val STICK_DEAD_ZONE = 12
private const val TRIGGER_DEAD_ZONE = 14
private const val GAMEPAD_NAME = 27
private const val GET_GYRO = 28
private const val SET_GYRO = 29
private const val ANALOG_TRIGGERS = 32
private const val DIGITAL_TRIGGERS = 33
private const val VERSION = 10

/** The two kinds of calls on one binder. */
interface ControllerConnection : SchemeConnection, InputConnection

/** The bind to the Controller Driver. The calls and the parcel are in `docs/device/touch-schemes.md`. */
class ControllerClient(context: Context, private val scope: CoroutineScope) : SchemeClient, InputClient {
    private val appContext = context.applicationContext
    private val state = MutableStateFlow<ControllerConnection?>(null)
    private var bound: Bound? = null

    override val connection: StateFlow<ControllerConnection?> = state

    @Synchronized
    override fun open() {
        if (bound == null) bind()
    }

    @Synchronized
    override fun close() {
        bound?.let(::unbind)
        bound = null
        state.value = null
    }

    private fun bind() {
        val next = Bound()
        bound = next
        val accepted = try {
            appContext.bindService(Intent(ACTION).setPackage(PACKAGE), next, Context.BIND_AUTO_CREATE)
        } catch (e: SecurityException) {
            Log.w(TAG, "the controller driver refused the bind", e)
            false
        }
        if (!accepted) scope.launch {
            delay(2.seconds)
            rebind(next)
        }
    }

    @Synchronized
    private fun rebind(old: Bound) {
        if (bound !== old) return
        state.value = null
        unbind(old)
        bind()
    }

    // Android asks for the unbind also after a bind that returned false.
    private fun unbind(old: Bound) {
        try {
            appContext.unbindService(old)
        } catch (_: IllegalArgumentException) {
        }
    }

    @Synchronized
    private fun publish(from: Bound, connection: ControllerConnection?) {
        if (bound === from) state.value = connection
    }

    private inner class Bound : ServiceConnection {
        @Volatile
        private var live: IBinder? = null

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            live = service
            scope.launch {
                val version = version(service)
                if (version != VERSION) {
                    Log.w(TAG, "the controller driver has the API version $version, not $VERSION: no scheme is sent")
                } else if (live === service) {
                    publish(this@Bound, Binding(service))
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            live = null
            publish(this, null)
        }

        override fun onBindingDied(name: ComponentName) {
            live = null
            rebind(this)
        }
    }

    private class Binding(private val binder: IBinder) : ControllerConnection {
        // Not one-way, as the vendor clients call it: the scheme that follows must find the inputs already up.
        override fun clearInputs(): Boolean = call("clear inputs") { data ->
            binder.transact(CLEAR_INPUTS, data, null, 0)
        } ?: false

        override fun send(target: SchemeTarget): Boolean = call("set scheme") { data ->
            data.writeInt(1)
            val header = target.header
            if (header == null) {
                SchemeParcel.write(target.scheme, target.packageName, Sink(data))
            } else {
                SchemeParcel.write(target.scheme, header, target.packageName, Sink(data))
            }
            withReply { reply -> binder.transact(SET_SCHEME, data, reply, 0).also { reply.readException() } }
        } ?: false

        /** The order of the vendor: the dead zones and the trigger mode, then the button map and the name of the gamepad. */
        override fun sendInput(keys: InputKeys): Boolean {
            val sticks = InputRules.stickDeadZones(keys)
            val triggers = InputRules.triggerDeadZones(keys)
            return listOf(0, 1).all { side -> set(STICK_DEAD_ZONE) { it.writeInt(side); it.writeFloat(sticks[side]) } } &&
                listOf(0, 1).all { side -> set(TRIGGER_DEAD_ZONE) { it.writeInt(side); it.writeFloat(triggers[side]) } } &&
                set(ANALOG_TRIGGERS) { it.writeInt(if (InputRules.analogTriggers(keys)) 1 else 0) } &&
                set(DIGITAL_TRIGGERS) { it.writeInt(if (InputRules.digitalTriggers(keys)) 1 else 0) } &&
                sendFallback(keys) &&
                set(GAMEPAD_NAME) { it.writeString(InputRules.gamepadName(keys)) }
        }

        override fun gyro(): GyroConfig? = call("get gyro") { data ->
            withReply { reply ->
                binder.transact(GET_GYRO, data, reply, 0)
                reply.readException()
                if (reply.readInt() == 0) null else GyroConfig.read(Source(reply))
            }
        }

        override fun setGyro(config: GyroConfig): Boolean = set(SET_GYRO) {
            it.writeInt(1)
            config.write(Sink(it))
        }

        override fun turnSticks(off: Boolean): Boolean = set(if (off) ADD_LISTENER else REMOVE_LISTENER) {
            it.writeStrongBinder(StickSink)
            if (off) it.writeStringArray(arrayOf("LEFT_JOYSTICK", "RIGHT_JOYSTICK"))
        }

        private fun sendFallback(keys: InputKeys): Boolean = call("set fallback") { data ->
            data.writeInt(1)
            SchemeParcel.write(InputRules.fallback(keys), InputRules.header(keys), null, Sink(data))
            binder.transact(SET_FALLBACK, data, null, IBinder.FLAG_ONEWAY)
        } ?: false

        private fun set(code: Int, write: (Parcel) -> Unit): Boolean = call("code $code") { data ->
            write(data)
            withReply { reply -> binder.transact(code, data, reply, 0).also { reply.readException() } }
        } ?: false
    }

    /** An input listener that takes each event, so the Controller Driver gives it to nobody else. */
    private object StickSink : Binder() {
        init {
            attachInterface(null, LISTENER)
        }

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != FIRST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags)
            reply?.writeNoException()
            reply?.writeInt(1)
            return true
        }
    }

    private class Source(private val parcel: Parcel) : ParcelSource {
        override fun string(): String? = parcel.readString()

        override fun int(): Int = parcel.readInt()

        override fun flag(): Boolean = parcel.readByte() != 0.toByte()
    }

    private class Sink(private val parcel: Parcel) : ParcelSink {
        override fun string(value: String?) = parcel.writeString(value)

        override fun int(value: Int) = parcel.writeInt(value)

        override fun long(value: Long) = parcel.writeLong(value)

        override fun float(value: Float) = parcel.writeFloat(value)

        override fun flag(value: Boolean) = parcel.writeByte(if (value) 1 else 0)
    }
}

private fun version(binder: IBinder): Int? = call("version") { data ->
    withReply { reply ->
        binder.transact(GET_VERSION, data, reply, 0)
        reply.readException()
        reply.readInt()
    }
}

/** A dead binder and an exception of the driver both give null. */
private inline fun <T> call(name: String, block: (Parcel) -> T): T? {
    val data = Parcel.obtain()
    return try {
        data.writeInterfaceToken(DESCRIPTOR)
        block(data)
    } catch (e: Exception) {
        Log.w(TAG, "the call $name failed", e)
        null
    } finally {
        data.recycle()
    }
}

private inline fun <T> withReply(block: (Parcel) -> T): T {
    val reply = Parcel.obtain()
    try {
        return block(reply)
    } finally {
        reply.recycle()
    }
}
