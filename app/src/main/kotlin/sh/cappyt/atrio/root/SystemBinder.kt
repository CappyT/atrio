package sh.cappyt.atrio.root

import android.os.IBinder
import android.os.Parcel
import java.lang.reflect.Method
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The binder call of the client: the command and the flag go in, the bytes of the first stdout line come out. */
typealias BinderCall = suspend (command: String, flag: String) -> ByteArray?

private const val SERVICE = "PServerBinder"

private val getService: Method by lazy {
    Class.forName("android.os.ServiceManager").getMethod("getService", String::class.java)
}

/** The binder call of the firmware. It looks the service up on each call, so a restarted helper works. */
fun systemBinder(dispatcher: CoroutineDispatcher = Dispatchers.IO): BinderCall = { command, flag ->
    withContext(dispatcher) { transact(command, flag) }
}

private fun transact(command: String, flag: String): ByteArray? {
    val binder = getService.invoke(null, SERVICE) as IBinder? ?: error("$SERVICE is not registered")
    val data = Parcel.obtain()
    val reply = Parcel.obtain()
    try {
        data.writeStringArray(arrayOf(command, flag))
        binder.transact(0, data, reply, 0)
        return reply.createByteArray()
    } finally {
        data.recycle()
        reply.recycle()
    }
}
