package sh.cappyt.atrio

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import sh.cappyt.atrio.device.readCpuTemperature
import sh.cappyt.atrio.driver.VideoRules
import sh.cappyt.atrio.driver.WatchdogCommands
import sh.cappyt.atrio.root.RootFolders
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.root.RootShell

internal const val DRIVER_TAG = "AtrioDriver"
private const val SWAP_FILE = "/data/swap.img"
private const val SWAP_MB = 4096
private const val SWAP_FREE_MB = 6144

/** The console itself, for [HardwareDriver]. */
class AndroidHardware(context: Context) : Hardware {
    private val app = context.applicationContext
    private val manager = app.getSystemService(PowerManager::class.java)
    private val shell = RootShell(folder = RootFolders.Driver)
    private val swapShell = RootShell(folder = RootFolders.Swap)
    private val rootQueue = Mutex()
    private val folder = File(app.filesDir, "watchdog")
    private val bootId by lazy { read("/proc/sys/kernel/random/boot_id")?.trim().orEmpty() }
    private val sleepLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "atrio:fan").apply { setReferenceCounted(false) }

    // The vendor uses this lock too. The game holds the window, so Atrio has no window flag to set.
    @Suppress("DEPRECATION")
    private val screenLock = manager.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "atrio:video").apply { setReferenceCounted(false) }

    override val power: Flow<Power> = callbackFlow {
        // The receiver and the first read run on the main thread, so no event falls between them.
        var now = Power(screenOn = true, charging = false, level = 0)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = when (intent.action) {
                    Intent.ACTION_SCREEN_ON -> now.copy(screenOn = true)
                    Intent.ACTION_SCREEN_OFF -> now.copy(screenOn = false)
                    Intent.ACTION_SHUTDOWN -> now.copy(shutdown = true)
                    else -> battery(intent, now)
                }
                trySend(now)
            }
        }
        val filter = IntentFilter().apply {
            listOf(Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_SHUTDOWN, Intent.ACTION_BATTERY_CHANGED).forEach(::addAction)
        }
        val main = Handler(Looper.getMainLooper())
        main.post {
            now = battery(ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED), now)
                .copy(screenOn = manager.isInteractive)
            trySend(now)
        }
        awaitClose {
            main.post {
                try {
                    app.unregisterReceiver(receiver)
                } catch (_: IllegalArgumentException) {
                }
            }
        }
    }.conflate().distinctUntilChanged()

    /** The events only say that a display changed. The node decides: a recording is a display of Atrio too. */
    override val display: Flow<Boolean> = callbackFlow {
        fun send() = trySend(VideoRules.connected(read(VideoRules.STATUS)))
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { send() }
            override fun onDisplayRemoved(displayId: Int) { send() }
            override fun onDisplayChanged(displayId: Int) = Unit
        }
        val displays = app.getSystemService(DisplayManager::class.java)
        displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        send()
        awaitClose { displays.unregisterDisplayListener(listener) }
    }.distinctUntilChanged()

    private fun battery(intent: Intent?, before: Power): Power {
        if (intent == null) return before
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return before.copy(charging = charging, level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, before.level))
    }

    override fun write(path: String, value: String): Boolean = writeNode(path, value)

    override fun read(path: String): String? = readNode(path)

    override fun temperature(source: String): Double? = readCpuTemperature(source = source)

    /** A caller that is cancelled leaves its call in flight, so the queue waits for the end of each call. */
    override suspend fun root(command: String): Int? = withContext(NonCancellable) {
        rootQueue.withLock { (shell.run(command, 5.seconds) as? RootResult.Output)?.exitCode }
    }

    override fun confirmFan() {
        try {
            folder.mkdirs()
            val next = File(folder, "heartbeat.new")
            next.writeText("${SystemClock.elapsedRealtime() / 1000} $bootId\n")
            next.renameTo(File(folder, "heartbeat"))
        } catch (e: IOException) {
            Log.w(DRIVER_TAG, "no heartbeat", e)
        }
    }

    override suspend fun ensureWatchdog() {
        val script = asset("watchdog.sh")
        val commands = WatchdogCommands(folder.path, WatchdogCommands.version(script))
        if (root(commands.check) == 0) return
        folder.mkdirs()
        File(folder, "watchdog.sh").writeText(script)
        Log.i(DRIVER_TAG, "watchdog start: ${root(commands.start)}")
    }

    override suspend fun swap(on: Boolean): SwapResult? {
        val file = File(folder, "swap.sh")
        folder.mkdirs()
        file.writeText(asset("swap.sh"))
        val command = if (on) "on $SWAP_FILE $SWAP_MB $SWAP_FREE_MB ${SWAP_MB * 1048576L}" else "off $SWAP_FILE"
        val result = swapShell.runScript("sh $file $command", 2.minutes)
        Log.i(DRIVER_TAG, "swap $on: $result")
        return when ((result as? RootResult.Output)?.lines?.lastOrNull()?.trim()) {
            "done" -> SwapResult.Done
            "no space" -> SwapResult.NoSpace
            "failed" -> SwapResult.Failed
            else -> null
        }
    }

    override fun holdAwake() = sleepLock.acquire(2_000)

    // The driver releases it when the display goes, and at its stop.
    @SuppressLint("WakelockTimeout")
    override fun keepScreenOn(on: Boolean) = if (on) screenLock.acquire() else screenLock.release()

    private fun asset(name: String): String = app.assets.open("driver/$name").bufferedReader().use { it.readText() }
}

internal fun readNode(path: String): String? = try {
    File(path).readText()
} catch (_: IOException) {
    null
}

internal fun writeNode(path: String, value: String): Boolean = try {
    // `File.writeText` would create a missing file in a writable folder.
    File(path).takeIf { it.exists() }?.writeText(value) != null
} catch (_: IOException) {
    false
}
