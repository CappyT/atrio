package sh.cappyt.atrio.root

import android.os.IBinder
import android.os.Parcel
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Measures the Root Helper facts that the Command Tiles of phase 2 need, and logs each result with the tag [TAG].
 * Every test runs only with the instrumentation argument `rootPhase2`. Each test removes the processes and the
 * files that it starts, and presses Home when it opens an activity.
 */
class RootHelperPhase2MeasureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val executor = Executors.newCachedThreadPool { r -> Thread(r, "root-p2").apply { isDaemon = true } }
    private val started = System.nanoTime()

    private fun log(message: String) {
        message.chunked(3500).forEach { Log.i(TAG, it) }
    }

    private fun require() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("rootPhase2"))
    }

    private fun now() = (System.nanoTime() - started) / 1_000_000

    /** One binder call as the Root Helper protocol says. Returns the reply text and the time of the call. */
    private fun call(command: String): Pair<String, Long> {
        val task = Callable {
            val serviceManager = Class.forName("android.os.ServiceManager")
            val binder = serviceManager.getMethod("getService", String::class.java).invoke(null, "PServerBinder") as IBinder
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                val t = System.nanoTime()
                data.writeStringArray(arrayOf(command, "1"))
                binder.transact(0, data, reply, 0)
                val bytes = reply.createByteArray()
                bytes?.toString(Charsets.UTF_8).orEmpty() to (System.nanoTime() - t) / 1_000_000
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
        return executor.submit(task).get(120, TimeUnit.SECONDS)
    }

    /** Runs [body] as a script file of the helper. Returns the output with the lines joined by " ## ". */
    private fun sh(body: String): String {
        val file = File(context.filesDir, "p2-script.sh")
        file.writeText(body + "\n")
        try {
            val command = "s=' ## '; o=\$(sh ${file.path} 2>&1); printf '%s\\n' \"\${o//\$'\\n'/\$s}\""
            return call(command).first.trimEnd('\n')
        } finally {
            file.delete()
        }
    }

    private fun timed(label: String, command: String): String {
        val (reply, ms) = call(command)
        log("$label | ms=$ms | cmd=${command.take(120)} | reply=${reply.replace("\n", "\\n")}")
        return reply
    }

    // ---- 11a. timeout -------------------------------------------------------------------------

    @Test
    fun timeoutBehaviour() {
        require()
        log("11a which: ${sh("which timeout setsid; ls -l /system/bin/timeout; timeout --help 2>&1 | head -3")}")
        timed("11a inline timeout 2 sleep 10", "timeout 2 sleep 10; echo rc=\$?")
        timed("11a inline timeout 2 sleep 1 (ends first)", "timeout 2 sleep 1; echo rc=\$?")
        timed("11a inline timeout -s KILL 2 sleep 10", "timeout -s KILL 2 sleep 10; echo rc=\$?")
        // A script that starts a child. The sleep value of each case is unique, so that the test finds its own
        // processes. A case that does not end by itself is stopped after 8 s: the test kills the survivors by PID.
        val sleepCase = "sleep %d\necho after\n"
        case("A timeout 2 sh <file>", "A", 9801, sleepCase) { "timeout 2 sh $it; echo rc=\$?" }
        case("B timeout -s KILL 2 sh <file>", "B", 9802, sleepCase) { "timeout -s KILL 2 sh $it; echo rc=\$?" }
        case("C timeout -k 1 2 sh <file>", "C", 9803, sleepCase) { "timeout -k 1 2 sh $it; echo rc=\$?" }
        case("D background child and wait, timeout -s KILL 2 sh <file>", "D", 9804, "sleep %d &\nwait\necho after\n") {
            "timeout -s KILL 2 sh $it; echo rc=\$?"
        }
        case("E timeout -s KILL 2 sh <file> > out 2>&1", "E", 9805, sleepCase) {
            "timeout -s KILL 2 sh $it > $it.out 2>&1; echo rc=\$?"
        }
        case("F setsid sh <file> > out 2>&1 &, then kill the group after 2 s", "F", 9806, sleepCase) {
            "setsid sh $it > $it.out 2>&1 & q=\$!; sleep 2; kill -9 -- -\$q; echo killed=\$?"
        }
        // Recipe of case F with the exit code and a watchdog in its own group.
        val recipe = File(context.filesDir, "p2-timeout-run.sh")
        recipe.writeText(
            "setsid sh \"\$1\" > \"\$1.out\" 2>&1 &\nq=\$!\n" +
                "setsid sh -c 'sleep \"\$1\"; kill -9 -- -\"\$2\"' x \"\$2\" \"\$q\" > /dev/null 2>&1 &\nw=\$!\n" +
                "wait \$q\nrc=\$?\nkill -9 -- -\$w 2>/dev/null\necho rc=\$rc \$(head -c 100 \"\$1.out\")\n",
        )
        case("G1 recipe, the command ends by itself with exit 3", "G1", 9807, "echo hi\nexit 3\n", "sleep 25") {
            "sh ${recipe.path} $it 25"
        }
        case("G2 recipe, the command passes the limit of 2 s", "G2", 9808, "sleep %d\necho after\n") {
            "sh ${recipe.path} $it 2"
        }
        recipe.delete()
        log("11a final leftovers: ${sh("ps -A -o PID,PPID,ARGS | grep -E 'sleep 98|p2-timeout-' | grep -v grep; rm -f ${context.filesDir.path}/p2-timeout-*")}")
    }

    private fun case(
        label: String,
        tag: String,
        sleepValue: Int,
        scriptFormat: String,
        extraPattern: String = "sleep $sleepValue",
        commandFor: (String) -> String,
    ) {
        val script = File(context.filesDir, "p2-timeout-$tag.sh")
        script.writeText(scriptFormat.format(sleepValue))
        val pattern = "p2-timeout-$tag.sh|sleep $sleepValue|$extraPattern"
        try {
            val t0 = now()
            val future = executor.submit(Callable { call(commandFor(script.path)) })
            val early = try {
                future.get(8, TimeUnit.SECONDS)
            } catch (e: java.util.concurrent.TimeoutException) {
                null
            }
            val rows = sh("ps -A -o PID,PPID,ARGS | grep -E '$pattern' | grep -v grep")
            log(
                "11a $label: call returned=${early != null} after ${now() - t0} ms, reply=${early?.first?.trim()}; " +
                    "processes of the case at that time: [$rows]",
            )
            for (row in rows.split(" ## ").filter { it.isNotBlank() }) {
                val pid = row.trim().split(Regex("\\s+")).firstOrNull()?.toIntOrNull() ?: continue
                sh("kill -9 $pid")
            }
            if (early == null) {
                val late = future.get(10, TimeUnit.SECONDS)
                log("11a $label: the call returned ${now() - t0} ms after its start, after the kill; reply=${late.first.trim()}")
            }
            log("11a $label: processes after the kill: [${sh("ps -A -o PID,PPID,ARGS | grep -E '$pattern' | grep -v grep")}]")
        } finally {
            script.delete()
            sh("rm -f ${script.path}.out")
        }
    }

    // ---- 11b. Parallel calls --------------------------------------------------------------------

    @Test
    fun parallelCalls() {
        require()
        val t0 = System.nanoTime()
        val slow = executor.submit(Callable {
            val start = (System.nanoTime() - t0) / 1_000_000
            val r = call("sleep 5; echo slow-done")
            "slow start=$start ms end=${(System.nanoTime() - t0) / 1_000_000} ms call=${r.second} ms reply=${r.first.trim()}"
        })
        Thread.sleep(500)
        val fast = executor.submit(Callable {
            val start = (System.nanoTime() - t0) / 1_000_000
            val r = call("echo fast-done")
            "fast start=$start ms end=${(System.nanoTime() - t0) / 1_000_000} ms call=${r.second} ms reply=${r.first.trim()}"
        })
        log("11b ${fast.get(60, TimeUnit.SECONDS)}")
        log("11b ${slow.get(60, TimeUnit.SECONDS)}")
        // A call from the same thread after the slow one returned.
        timed("11b after both", "echo after-both")
    }

    // ---- 11c. Script file of 2000 characters ------------------------------------------------------

    @Test
    fun longScript() {
        require()
        val script = File(context.filesDir, "p2-long.sh")
        val marker = File(context.filesDir, "p2-marker.txt")
        try {
            val tail = "echo long-script-ok > ${marker.path}\n"
            val body = "#".repeat(2000 - tail.length - 1) + "\n" + tail
            script.writeText(body)
            log("11c script length=${script.length()} chars, last statement: ${tail.trim()}")
            log("11c ls script as seen by the helper: ${sh("ls -lZ ${script.path}")}")
            val reply = timed("11c sh <file>", "sh ${script.path}; echo rc=\$?")
            log("11c marker as seen by the helper: ${sh("ls -lZ ${marker.path}; cat ${marker.path}")}")
            log("11c app can read the marker: ${runCatching { marker.readText().trim() }}")
            log("11c app can read the script: ${runCatching { script.readText().length }}")
            log("11c app deletes the marker that root owns, in the app directory: delete()=${marker.delete()} exists after=${marker.exists()}")
            log("11c reply was '$reply'")
            log("11c app deletes its script: delete()=${script.delete()} exists after=${script.exists()}")
        } finally {
            sh("rm -f ${script.path} ${marker.path}")
            log("11c leftovers: ${sh("ls ${context.filesDir.path}")}")
        }
    }

    // ---- 11d. am start of a screen that is not exported --------------------------------------------

    @Test
    fun startNotExportedActivity() {
        require()
        try {
            sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; input keyevent KEYCODE_SHIFT_LEFT")
            Thread.sleep(500)
            log("11d resumed before: ${resumed()}")
            val start = timed("11d am start", "am start -n com.rp.settings/com.ro.settings.activity.InputControlActivity")
            log("11d am start reply: $start")
            Thread.sleep(2000)
            log("11d resumed after 2 s: ${resumed()}")
            log("11d SHOT")
            Thread.sleep(3000)
        } finally {
            sh("input keyevent 3")
            Thread.sleep(1500)
            log("11d resumed after Home: ${resumed()}")
        }
    }

    private fun resumed() = sh("dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity:' | head -2")

    private companion object {
        const val TAG = "AtrioRootPhase2"
    }
}
