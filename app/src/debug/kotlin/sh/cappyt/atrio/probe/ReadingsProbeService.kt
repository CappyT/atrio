package sh.cappyt.atrio.probe

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import android.util.Base64
import android.util.Log
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Probe of the readings and of the Root Helper for task 1.3. It runs in its own process, so a restart of the main process
 * of Atrio leaves it alive. The service is protected with `DUMP`, so only the shell and root start it. Each action logs
 * lines with the tag `Atrio13`.
 *
 * Actions, started with `am startservice -n <this class> -a sh.cappyt.atrio.probe.<ACTION>`:
 * - `ROOT`: runs the command of the extra `b64` (base64 text) through the Root Helper `reps` times (default 1) and logs
 *   each reply and its time. The extra `wrap` (default 1) sends the command inside the wrapper of the client `RootShell`.
 * - `READ_APP`: reads `/proc/stat` and runs `service call SurfaceFlinger 1013` from this app process.
 * - `RATE`: `n` reads (default 5), one call each `interval` ms (default 1000), of `head -n 1 /proc/stat; service call
 *   SurfaceFlinger 1013`. It logs the frame rate and the CPU load from each pair of reads.
 * - `PAR`: three clients as three threads. With `mode=sleep` two threads run `sleep 3` while the third reads each second.
 *   With `mode=read` the three threads read each second.
 *
 * Every line holds the extra `id`, so a script finds the end of an action: the line `done <id>`.
 */
class ReadingsProbeService : Service() {
    private val sequence = AtomicInteger()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action?.substringAfterLast('.') ?: return START_NOT_STICKY
        val id = intent.getStringExtra("id") ?: "x"
        thread(name = "probe-$action") {
            try {
                when (action) {
                    "ROOT" -> rootAction(id, intent)
                    "READ_APP" -> readApp(id)
                    "RATE" -> rate(id, intent.getIntExtra("n", 5), intent.getIntExtra("interval", 1000))
                    "PAR" -> parallel(id, intent.getStringExtra("mode") ?: "sleep")
                    else -> log("unknown action $action")
                }
            } catch (e: Exception) {
                Log.e(TAG, "action $action failed", e)
            }
            log("done $id")
        }
        return START_NOT_STICKY
    }

    private fun rootAction(id: String, intent: Intent) {
        val command = String(Base64.decode(intent.getStringExtra("b64") ?: "", Base64.DEFAULT))
        val wrap = intent.getIntExtra("wrap", 1) == 1
        repeat(intent.getIntExtra("reps", 1)) { n ->
            val reply = rootCall(command, wrap)
            log("root id=$id n=$n ms=${reply.millis} reply=${reply.text.replace('\u001e', '|')}")
        }
    }

    private fun readApp(id: String) {
        try {
            val text = File("/proc/stat").bufferedReader().use { it.readLine() }
            log("app id=$id java /proc/stat read: $text")
        } catch (e: Exception) {
            log("app id=$id java /proc/stat read failed: ${e::class.java.simpleName}: ${e.message}")
        }
        for (command in listOf(arrayOf("head", "-n", "1", "/proc/stat"), arrayOf("service", "call", "SurfaceFlinger", "1013"))) {
            try {
                val started = System.nanoTime()
                val process = ProcessBuilder(*command).redirectErrorStream(true).start()
                val out = process.inputStream.bufferedReader().readText().trim().replace('\n', '|')
                val code = process.waitFor()
                log("app id=$id exec ${command.joinToString(" ")} exit=$code ms=${(System.nanoTime() - started) / 1_000_000} out=$out")
            } catch (e: Exception) {
                log("app id=$id exec ${command.joinToString(" ")} failed: ${e::class.java.simpleName}: ${e.message}")
            }
        }
    }

    private fun rate(id: String, n: Int, interval: Int) {
        var previous: Sample? = null
        repeat(n) { i ->
            val started = System.nanoTime()
            val reply = rootCall(READ_COMMAND, true)
            val sample = parse(reply.text, System.nanoTime())
            val before = previous
            val rateText = if (sample == null || before == null) {
                "none"
            } else {
                val seconds = (sample.nanos - before.nanos) / 1e9
                val cpu = 100.0 * (1 - (sample.idle - before.idle).toDouble() / (sample.total - before.total))
                "rate=%.1f cpu=%.1f dt=%.3f".format(java.util.Locale.ROOT, (sample.counter - before.counter) / seconds, cpu, seconds)
            }
            log("rate id=$id i=$i ms=${reply.millis} counter=${sample?.counter} $rateText raw=${reply.text.replace('\u001e', '|').take(160)}")
            previous = sample
            val left = interval - (System.nanoTime() - started) / 1_000_000
            if (left > 0) Thread.sleep(left)
        }
    }

    private fun parallel(id: String, mode: String) {
        val origin = System.nanoTime()
        fun at() = (System.nanoTime() - origin) / 1_000_000
        val threads = (1..3).map { client ->
            thread(name = "client-$client") {
                val sleeper = mode == "sleep" && client != 1
                if (sleeper) {
                    val reply = rootCall("sleep 3; echo client$client", true)
                    log("par id=$id client=$client sleep start=0 end=${at()} ms=${reply.millis} reply=${reply.text}")
                } else {
                    repeat(4) { i ->
                        val started = at()
                        val reply = rootCall(READ_COMMAND, true)
                        log("par id=$id client=$client read i=$i start=$started end=${at()} ms=${reply.millis} ok=${parse(reply.text, 0) != null}")
                        Thread.sleep(1000)
                    }
                }
            }
        }
        threads.forEach { it.join() }
        log("par id=$id total=${at()} ms")
    }

    private class Reply(val text: String, val millis: Long)

    private class Sample(val counter: Long, val idle: Long, val total: Long, val nanos: Long)

    /** The reply is `<exit code>|<stat line><0x1E><service call output>`. The counter is the first word of the parcel. */
    private fun parse(text: String, nanos: Long): Sample? {
        val parts = text.split('\u001e')
        val stat = parts.firstOrNull()?.substringAfter('|')?.trim() ?: return null
        val fields = stat.split(Regex("\\s+"))
        if (fields.firstOrNull() != "cpu" || fields.size < 6) return null
        val numbers = fields.drop(1).mapNotNull { it.toLongOrNull() }
        val counter = Regex("Parcel\\(([0-9a-fA-F]{8})").find(parts.drop(1).joinToString(" "))?.groupValues?.get(1)?.toLongOrNull(16)
            ?: return null
        return Sample(counter, numbers[3] + numbers[4], numbers.sum(), nanos)
    }

    /** One call on the Root Helper, as the client does: a script file with the command, run as `sh <file>`. */
    private fun rootCall(command: String, wrap: Boolean): Reply {
        val script = File(filesDir, "probe13-${sequence.incrementAndGet()}-${Process.myTid()}.sh")
        script.writeText(
            if (wrap) {
                "o=$({\n$command\n} 2>&1); c=$?; s=$(printf '\\036'); printf '%s\\n' \"\$c|\${o//\$'\\n'/\$s}\"\n"
            } else {
                "$command\n"
            },
        )
        val serviceManager = Class.forName("android.os.ServiceManager")
        val helper = serviceManager.getMethod("getService", String::class.java).invoke(null, "PServerBinder") as IBinder?
            ?: return Reply("no helper", 0)
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeStringArray(arrayOf("sh ${script.absolutePath}", "1"))
            val started = System.nanoTime()
            helper.transact(0, data, reply, 0)
            val bytes = reply.createByteArray()
            Reply(String(bytes ?: ByteArray(0)).trim(), (System.nanoTime() - started) / 1_000_000)
        } catch (e: Exception) {
            Reply("failed ${e::class.java.simpleName}: ${e.message}", 0)
        } finally {
            data.recycle()
            reply.recycle()
            script.delete()
        }
    }

    private fun log(text: String) = Log.i(TAG, text)

    private companion object {
        const val TAG = "Atrio13"
        const val READ_COMMAND = "head -n 1 /proc/stat; service call SurfaceFlinger 1013"
    }
}
