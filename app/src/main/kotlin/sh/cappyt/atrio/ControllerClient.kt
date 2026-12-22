package sh.cappyt.atrio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.schemes.ParcelSink
import sh.cappyt.atrio.schemes.SchemeParcel
import sh.cappyt.atrio.schemes.TouchScheme

private const val TAG = "AtrioSchemes"
private const val DESCRIPTOR = "com.ro.mapping.sdk.IServerApi"
private const val ACTION = "com.ro.mapping.action.MAPPING_SERVICE"
private const val PACKAGE = "com.rp.mapping"
private const val GET_VERSION = 1
private const val SET_SCHEME = 4
private const val CLEAR_INPUTS = 7
private const val VERSION = 10

/** The bind to the Controller Driver. The calls and the parcel are in `docs/device/touch-schemes.md`. */
class ControllerClient(context: Context, private val scope: CoroutineScope) : SchemeClient {
    private val appContext = context.applicationContext
    private val state = MutableStateFlow<SchemeConnection?>(null)
    private var bound: Bound? = null

    override val connection: StateFlow<SchemeConnection?> = state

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
    private fun publish(from: Bound, connection: SchemeConnection?) {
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

    private class Binding(private val binder: IBinder) : SchemeConnection {
        // Not one-way, as the vendor clients call it: the scheme that follows must find the inputs already up.
        override fun clearInputs(): Boolean = call("clear inputs") { data ->
            binder.transact(CLEAR_INPUTS, data, null, 0)
        } ?: false

        override fun send(scheme: TouchScheme, packageName: String?): Boolean = call("set scheme") { data ->
            data.writeInt(1)
            SchemeParcel.write(scheme, packageName, Sink(data))
            withReply { reply -> binder.transact(SET_SCHEME, data, reply, 0).also { reply.readException() } }
        } ?: false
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
