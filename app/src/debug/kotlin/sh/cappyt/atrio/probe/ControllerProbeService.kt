package sh.cappyt.atrio.probe

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.database.sqlite.SQLiteDatabase
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import java.io.File

/**
 * Probe of the Controller Driver listener for the input id `HOME`. It runs in its own process, so a script ends it with
 * the action `STOP`, which kills the process and so unregisters the listener at the driver. The build has no AIDL: the
 * calls are `Binder.transact` on the interface `com.ro.mapping.sdk.IServerApi` of `com.rp.mapping`.
 *
 * Actions: `REGISTER` binds the driver and registers the listener. `UNREGISTER` unregisters it. `STOP` unregisters it
 * and kills the process. `INJECT` sends one press or release of the extra `code` (a Linux key code, default 102) with the
 * extra `value` (1 or 0) through the driver call `injectEvents`. The listener consumes only while the bit 2 of
 * `Settings.Global` `atrio_probe_consume` is set. `ROOT` runs the string extra `cmd` through the Root Helper as a script
 * file and logs the first line of the reply. `SQL` runs the statements of the extra `b64` (Base64 text, one statement per
 * line) on the database file `cache/<path>` of Atrio with the platform `SQLiteDatabase`, opened read-write only with the
 * extra `write` true. It writes the result to `cache/<out>`. The column `package_name` shows as `<pkg-N>`, except for the
 * stand-in game. `NODE` reads the file of the extra `path` from the app process, and with the extra `value` it writes that
 * value first. `EQ` puts an `Equalizer` on the output mix (session 0) and logs its bands. The extra `gains` sets the bands
 * in millibel, separated by commas, and `off` releases the effect.
 */
class ControllerProbeService : Service() {
    private var driver: IBinder? = null
    private var pending: (() -> Unit)? = null

    private val listener = object : Binder() {
        init {
            attachInterface(null, LISTENER)
        }

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != ON_INPUT_EVENT) return super.onTransact(code, data, reply, flags)
            val arrival = SystemClock.uptimeMillis()
            val started = System.nanoTime()
            data.enforceInterface(LISTENER)
            var line = "listener null event"
            var consume = false
            if (data.readInt() != 0) {
                val id = data.readString()
                val value1 = data.readInt()
                val value2 = data.readInt()
                val fd = data.readInt()
                val type = data.readInt()
                val eventCode = data.readInt()
                val value = data.readInt()
                consume = id == HOME && ProbeKeys.consumes(contentResolver, ProbeKeys.LISTENER)
                line = "listener id=$id value1=$value1 value2=$value2 fd=$fd type=$type code=$eventCode value=$value " +
                    "arrival=$arrival consume=$consume callingPid=${getCallingPid()} callingUid=${getCallingUid()}"
            }
            val answerUs = (System.nanoTime() - started) / 1000
            reply?.writeNoException()
            reply?.writeInt(if (consume) 1 else 0)
            Log.i(ProbeKeys.TAG, "$line answerUs=$answerUs")
            return true
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            REGISTER -> withDriver { register() }
            UNREGISTER -> withDriver { unregister() }
            INJECT -> {
                val code = intent.getIntExtra("code", KEY_HOME)
                val value = intent.getIntExtra("value", 1)
                withDriver { inject(code, value) }
            }
            SCHEME -> withDriver { scheme() }
            ZONES -> withDriver { zones() }
            NODE -> node(intent.getStringExtra("path") ?: "", intent.getStringExtra("value"))
            EQ -> equalizer(intent.getStringExtra("gains") ?: "")
            ROOT -> root(intent.getStringExtra("cmd") ?: "")
            SQL -> sql(intent)
            STOP -> {
                if (driver != null) unregister()
                Log.i(ProbeKeys.TAG, "controller probe stops")
                Process.killProcess(Process.myPid())
            }
        }
        return START_NOT_STICKY
    }

    private fun withDriver(action: () -> Unit) {
        if (driver != null) return action()
        pending = action
        val intent = Intent(DRIVER_ACTION).setPackage(DRIVER_PACKAGE)
        val bound = bindService(intent, connection, Context.BIND_AUTO_CREATE)
        Log.i(ProbeKeys.TAG, "bind driver result=$bound")
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            driver = service
            Log.i(ProbeKeys.TAG, "driver connected descriptor=${service.interfaceDescriptor}")
            pending?.invoke()
            pending = null
        }

        override fun onServiceDisconnected(name: ComponentName) {
            driver = null
            Log.i(ProbeKeys.TAG, "driver disconnected")
        }
    }

    /** One call on the driver. It returns the first int of the reply, or null when the call fails or has no reply. */
    private fun call(code: Int, name: String, write: (Parcel) -> Unit): Int? {
        val binder = checkNotNull(driver)
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DRIVER)
            write(data)
            val started = System.nanoTime()
            binder.transact(code, data, reply, 0)
            val us = (System.nanoTime() - started) / 1000
            if (reply.dataSize() == 0) {
                Log.i(ProbeKeys.TAG, "driver call $code ($name) done in $us us, empty reply")
                return null
            }
            reply.readException()
            val result = if (reply.dataAvail() >= 4) reply.readInt() else null
            Log.i(ProbeKeys.TAG, "driver call $code ($name) returns $result in $us us")
            result
        } catch (e: Exception) {
            Log.e(ProbeKeys.TAG, "driver call $code ($name) failed", e)
            null
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun register() {
        call(GET_VERSION, "version") {}
        call(ADD_LISTENER, "add listener") {
            it.writeStrongBinder(listener)
            it.writeStringArray(arrayOf(HOME))
        }
    }

    private fun unregister() {
        call(REMOVE_LISTENER, "remove listener") { it.writeStrongBinder(listener) }
    }

    private fun inject(code: Int, value: Int) {
        Log.i(ProbeKeys.TAG, "inject code=$code value=$value at ${SystemClock.uptimeMillis()}")
        call(INJECT_EVENTS, "inject events") { it.writeTypedList(listOf(InjectedEvent(code, value))) }
    }

    private var effect: Equalizer? = null

    private fun equalizer(gains: String) {
        if (gains == "off") {
            effect?.release()
            effect = null
            Log.i(ProbeKeys.TAG, "eq released")
            return
        }
        try {
            val eq = effect ?: Equalizer(0, 0).also { effect = it }
            gains.split(',').mapNotNull { it.trim().toShortOrNull() }.forEachIndexed { band, level ->
                if (band < eq.numberOfBands) eq.setBandLevel(band.toShort(), level)
            }
            val on = eq.setEnabled(true)
            val bands = (0 until eq.numberOfBands).joinToString(" ") {
                "${eq.getCenterFreq(it.toShort()) / 1000}Hz=${eq.getBandLevel(it.toShort())}"
            }
            val effects = AudioEffect.queryEffects().filter { it.type == AudioEffect.EFFECT_TYPE_EQUALIZER }.map { it.name + "/" + it.implementor }
            Log.i(ProbeKeys.TAG, "eq enabled=${eq.enabled} set=$on control=${eq.hasControl()} range=${eq.bandLevelRange.toList()} bands=[$bands] presets=${eq.numberOfPresets} impl=$effects")
        } catch (e: RuntimeException) {
            Log.e(ProbeKeys.TAG, "eq failed: $e")
        }
    }

    private fun node(path: String, value: String?) {
        val written = value?.let { runCatching { File(path).writeText(it) }.fold({ "ok" }, { e -> e.toString() }) }
        val read = runCatching { File(path).readText().trim() }.getOrElse { it.toString() }
        Log.i(ProbeKeys.TAG, "node $path write=$written read=$read")
    }

    /** Logs the dead zones that the driver holds: left and right stick, then L2 and R2. */
    private fun zones() {
        val values = listOf(GET_STICK_ZONE to 0, GET_STICK_ZONE to 1, GET_TRIGGER_ZONE to 0, GET_TRIGGER_ZONE to 1).map { (code, side) ->
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(DRIVER)
                data.writeInt(side)
                checkNotNull(driver).transact(code, data, reply, 0)
                reply.readException()
                reply.readFloat()
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
        Log.i(ProbeKeys.TAG, "zones $values")
    }

    /** Logs the scheme that the driver holds: its id, its app and each stick and key. */
    private fun scheme() {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(DRIVER)
            checkNotNull(driver).transact(GET_SCHEME, data, reply, 0)
            reply.readException()
            if (reply.readInt() == 0) {
                Log.i(ProbeKeys.TAG, "scheme null")
                return
            }
            val id = reply.readString()
            repeat(2) { repeat(reply.readInt().coerceAtLeast(0)) { reply.readValue(null); reply.readValue(null) } }
            repeat(2) { reply.readByte() }
            reply.readInt()
            reply.readFloat()
            reply.readInt()
            repeat(2) { reply.readLong() }
            val version = reply.readInt()
            Log.i(ProbeKeys.TAG, "scheme id=$id version=$version package=${reply.readString()}")
            repeat(reply.readInt().coerceAtLeast(0)) {
                reply.readInt()
                val head = element(reply)
                val rest = "speed=${reply.readInt()} duration=${reply.readInt()} mouse=${reply.readInt()} rx=${reply.readByte()} " +
                    "ry=${reply.readByte()} swipe=${reply.readInt()} min=${reply.readFloat()} follow=${reply.readByte()}"
                Log.i(ProbeKeys.TAG, "scheme stick $head $rest")
            }
            repeat(reply.readInt().coerceAtLeast(0)) {
                reply.readInt()
                val head = element(reply)
                val rest = "target=${reply.readInt()} speed=${reply.readInt()} width=${reply.readInt()} duration=${reply.readInt()} " +
                    "comb=${reply.readInt()} flags=${List(4) { reply.readByte() }} min=${reply.readFloat()} " +
                    "macro=${reply.readString()} cancel=${reply.readString()}"
                Log.i(ProbeKeys.TAG, "scheme key $head $rest")
            }
            Log.i(ProbeKeys.TAG, "scheme end macros=${reply.readInt()} mice=${reply.readInt()} left=${reply.dataAvail()}")
        } catch (e: Exception) {
            Log.e(ProbeKeys.TAG, "scheme read failed", e)
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun element(reply: Parcel): String {
        val name = reply.readString()
        val type = reply.readInt()
        val centre = reply.readInt()
        return "name=$name type=$type at=${centre / 10000},${centre % 10000} radius=${reply.readInt()} " +
            "sensitivity=${reply.readInt()} hidden=${reply.readByte()}"
    }

    private fun root(command: String) {
        val script = java.io.File(filesDir, "probe-root.sh")
        script.writeText(command + "\n")
        val serviceManager = Class.forName("android.os.ServiceManager")
        val helper = serviceManager.getMethod("getService", String::class.java).invoke(null, "PServerBinder") as IBinder?
        if (helper == null) {
            Log.e(ProbeKeys.TAG, "root helper not found")
            return
        }
        val d = Parcel.obtain()
        val r = Parcel.obtain()
        try {
            d.writeStringArray(arrayOf("sh ${script.absolutePath}", "1"))
            val started = System.nanoTime()
            helper.transact(0, d, r, 0)
            val reply = r.createByteArray()
            Log.i(ProbeKeys.TAG, "root reply in ${(System.nanoTime() - started) / 1_000_000} ms: ${String(reply ?: ByteArray(0)).trim()}")
        } catch (e: Exception) {
            Log.e(ProbeKeys.TAG, "root call failed", e)
        } finally {
            d.recycle()
            r.recycle()
            script.delete()
        }
    }

    private fun sql(intent: Intent) {
        val path = File(cacheDir, intent.getStringExtra("path") ?: "gaconfigs.db")
        val out = File(cacheDir, intent.getStringExtra("out") ?: "sql.out")
        val write = intent.getBooleanExtra("write", false)
        val statements = String(Base64.decode(intent.getStringExtra("b64") ?: "", Base64.DEFAULT)).lines().filter { it.isNotBlank() }
        val text = StringBuilder()
        val started = System.nanoTime()
        try {
            val mode = if (write) SQLiteDatabase.OPEN_READWRITE else SQLiteDatabase.OPEN_READONLY
            SQLiteDatabase.openDatabase(path.path, null, mode).use { db ->
                for (statement in statements) {
                    text.append("# ").append(statement).append('\n')
                    val head = statement.trimStart().uppercase()
                    if (head.startsWith("SELECT") || head.startsWith("PRAGMA")) {
                        db.rawQuery(statement, null).use { cursor ->
                            text.append(cursor.columnNames.joinToString("\t")).append('\n')
                            var rows = 0
                            while (cursor.moveToNext()) {
                                rows++
                                text.append((0 until cursor.columnCount).joinToString("\t") { i ->
                                    val value = if (cursor.isNull(i)) "NULL" else cursor.getString(i)
                                    if (cursor.getColumnName(i) == "package_name" && value != STAND_IN) "<pkg-$rows>" else value
                                }).append('\n')
                            }
                            text.append("rows=").append(rows).append('\n')
                        }
                    } else {
                        db.execSQL(statement)
                        text.append("ok\n")
                    }
                }
            }
        } catch (e: Exception) {
            text.append("error: ").append(e).append('\n')
        }
        text.append("ms=").append((System.nanoTime() - started) / 1_000_000).append('\n')
        out.writeText(text.toString())
        Log.i(ProbeKeys.TAG, "sql done, result in ${out.name}")
    }

    /** The parcel layout of `com.ro.mapping.base.protocol.InputEvent`, with only `code` and `value` set. */
    private class InjectedEvent(private val code: Int, private val value: Int) : android.os.Parcelable {
        override fun describeContents() = 0

        override fun writeToParcel(dest: Parcel, flags: Int) {
            dest.writeString("")
            dest.writeInt(0)
            dest.writeInt(0)
            dest.writeInt(0)
            dest.writeInt(0)
            dest.writeInt(code)
            dest.writeInt(value)
        }
    }

    private companion object {
        const val DRIVER = "com.ro.mapping.sdk.IServerApi"
        const val LISTENER = "com.ro.mapping.sdk.listener.OnInputEventListener"
        const val DRIVER_ACTION = "com.ro.mapping.action.MAPPING_SERVICE"
        const val DRIVER_PACKAGE = "com.rp.mapping"
        const val GET_VERSION = 1
        const val ADD_LISTENER = 2
        const val REMOVE_LISTENER = 3
        const val GET_SCHEME = 5
        const val GET_STICK_ZONE = 13
        const val GET_TRIGGER_ZONE = 15
        const val INJECT_EVENTS = 8
        const val ON_INPUT_EVENT = 1
        const val HOME = "HOME"
        const val KEY_HOME = 102
        const val REGISTER = "sh.cappyt.atrio.probe.REGISTER"
        const val UNREGISTER = "sh.cappyt.atrio.probe.UNREGISTER"
        const val INJECT = "sh.cappyt.atrio.probe.INJECT"
        const val SCHEME = "sh.cappyt.atrio.probe.SCHEME"
        const val ZONES = "sh.cappyt.atrio.probe.ZONES"
        const val NODE = "sh.cappyt.atrio.probe.NODE"
        const val EQ = "sh.cappyt.atrio.probe.EQ"
        const val ROOT = "sh.cappyt.atrio.probe.ROOT"
        const val SQL = "sh.cappyt.atrio.probe.SQL"
        const val STAND_IN = "sh.cappyt.atrio.test"
        const val STOP = "sh.cappyt.atrio.probe.STOP"
    }
}
