package sh.cappyt.atrio.root

import android.os.IBinder
import android.os.Parcel
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Measures the Root Helper on the device. It calls the binder directly and logs each value with the
 * tag [TAG]. Every command is read-only, or writes inside the private storage of Atrio.
 */
class RootHelperMeasureTest {
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "root-measure").apply { isDaemon = true } }

    /** Reply of one call: the bytes, or null when `createByteArray()` returns null. */
    private class Reply(val bytes: ByteArray?, val millis: Long) {
        val text: String? get() = bytes?.toString(Charsets.UTF_8)
    }

    private fun binder(): IBinder? {
        val serviceManager = Class.forName("android.os.ServiceManager")
        return serviceManager.getMethod("getService", String::class.java).invoke(null, "PServerBinder") as IBinder?
    }

    private fun call(binder: IBinder, command: String, flag: String): Reply {
        val task = Callable {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                val start = System.nanoTime()
                data.writeStringArray(arrayOf(command, flag))
                binder.transact(0, data, reply, 0)
                val bytes = reply.createByteArray()
                Reply(bytes, (System.nanoTime() - start) / 1_000_000)
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
        val future = executor.submit(task)
        try {
            return future.get(CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            throw AssertionError("binder call exceeded $CALL_TIMEOUT_MS ms: ${command.take(60)}", e)
        }
    }

    private fun show(s: String?): String = s?.replace("\n", "\\n")?.replace("\u001e", "\\x1e") ?: "<null array>"

    private fun log(message: String) {
        Log.i(TAG, message)
    }

    private fun run(binder: IBinder, label: String, command: String, flag: String = "1"): Reply {
        val r = call(binder, command, flag)
        log("$label | flag=$flag | len=${command.length} | cmd=${show(command)} | ms=${r.millis} | bytes=${r.bytes?.size} | out=${show(r.text)}")
        return r
    }

    @Test
    fun measure() {
        val binder = binder()
        assertNotNull("PServerBinder is not available", binder)
        binder!!

        // Identity and SELinux context.
        val id = run(binder, "id", "id")
        assertTrue("id does not report uid=0: ${id.text}", id.text.orEmpty().contains("uid=0"))
        run(binder, "id-z", "id -Z")
        run(binder, "getenforce", "getenforce")
        run(binder, "id-u", "id -u")

        // Shell form that the client of task 2.2 will send.
        run(binder, "wrap-ok", "{ id -u; } 2>&1; echo \"@@atrio:$?\"")
        run(binder, "wrap-fail", "{ ls /nonexistent-atrio; } 2>&1; echo \"@@atrio:$?\"")
        run(binder, "stderr-plain", "ls /nonexistent-atrio")
        run(binder, "subst", "echo \$(id -u) \$(id -u)")

        // Lines returned: the helper returns one line. These commands test how to join lines.
        run(binder, "lines-3", "echo l1;echo l2;echo l3")
        run(binder, "lines-printf", "printf 'a\\nb\\nc\\n'")
        run(binder, "lines-ls", "ls /system/bin")
        run(binder, "join-unquoted", "echo \$(printf 'a\\nb\\nc')")
        run(binder, "join-quoted", "echo \"\$(printf 'a\\nb\\nc')\"")
        run(binder, "join-0x1e-printf", "printf 'a\\036b\\036c\\n'")
        run(binder, "join-0x1e-subst", "x=\$(printf 'a\\nb\\nc'); echo \"\${x//\$'\\n'/\$'\\x1e'}\"")
        run(binder, "join-0x1e-sed-free", "x=\$(printf 'a\\nb\\nc'); s=\$(printf '\\036'); echo \"\${x//\$'\\n'/\$s}\"")
        run(binder, "wrap-v2-ok", "o=\$({ id -u; } 2>&1); c=\$?; echo \"\$c|\$o\"")
        run(binder, "wrap-v2-fail", "o=\$({ ls /nonexistent-atrio; } 2>&1); c=\$?; echo \"\$c|\$o\"")
        run(binder, "wrap-v2-multi", "o=\$({ printf 'a\\nb\\nc'; } 2>&1); c=\$?; s=\$(printf '\\036'); echo \"\$c|\${o//\$'\\n'/\$s}\"")
        run(binder, "wrap-v2-exit3", "o=\$({ (exit 3); } 2>&1); c=\$?; echo \"\$c|\$o\"")

        // Flags.
        run(binder, "flag1", "echo flagtest", "1")
        run(binder, "flag0", "echo flagtest", "0")
        run(binder, "flag-empty-out-1", "echo -n", "1")

        // Private storage of Atrio.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = context.filesDir
        val appFile = File(dir, "root-measure-app.txt")
        val rootFile = File(dir, "root-measure-root.txt")
        val readOnlyTarget = File(dir, "root-measure-flag0.txt")
        try {
            appFile.writeText("written-by-app\n")
            run(binder, "read-app-file", "cat ${appFile.path}")
            run(binder, "ls-private", "ls -l ${dir.path}")
            run(binder, "ls-private-z", "ls -Z ${dir.path}")
            run(binder, "write-root-file", "echo written-by-root > ${rootFile.path}")
            val seen = run(binder, "read-root-file", "cat ${rootFile.path}")
            log("root-file-from-app | exists=${rootFile.exists()} | canRead=${rootFile.canRead()} | text=${runCatching { show(rootFile.readText()) }.getOrElse { "error: $it" }}")
            run(binder, "ls-root-file", "ls -lZ ${rootFile.path}")
            assertEquals("written-by-root\n", seen.text)
            run(binder, "write-flag0", "echo written-with-flag0 > ${readOnlyTarget.path}", "0")
            run(binder, "read-flag0-file", "cat ${readOnlyTarget.path}")
            log("flag0-file-from-app | exists=${readOnlyTarget.exists()} | text=${runCatching { show(readOnlyTarget.readText()) }.getOrElse { "error: $it" }}")
        } finally {
            run(binder, "cleanup", "rm -f ${rootFile.path} ${readOnlyTarget.path}")
            appFile.delete()
        }

        // Longest command: an echo that grows until its end marker is missing.
        fun completes(length: Int): Boolean {
            val prefix = "echo "
            val pad = "a".repeat(length - prefix.length - 1)
            val reply = call(binder, prefix + pad + "Z", "1")
            return reply.text == pad + "Z\n"
        }
        val coarse = (20..1100 step 20).associateWith { completes(it) }
        log("longest-coarse | ${coarse.entries.joinToString(" ") { "${it.key}=${if (it.value) "ok" else "cut"}" }}")
        val firstCut = coarse.entries.firstOrNull { !it.value }?.key
        if (firstCut != null) {
            val cut: Int = firstCut
            var low = cut - 20 // completes
            var high = cut // cut
            while (high - low > 1) {
                val mid = (low + high) / 2
                if (completes(mid)) low = mid else high = mid
            }
            log("longest-bisect | longest complete=$low | first cut=$high")
            val scan = (low - 3..low + 8).joinToString(" ") { "$it=${if (completes(it)) "ok" else "cut"}" }
            log("longest-neighbours | $scan")
            // What a cut command returns: the shown end of the output tells where the helper stopped.
            val cutCommand = "echo " + "a".repeat(high + 39) + "Z"
            run(binder, "longest-cut-sample", cutCommand)
            // The same length again, as a file: the helper runs a short command that reads the file.
            val script = File(dir, "root-measure-script.sh")
            try {
                script.writeText("echo " + "b".repeat(2000) + "Z\n")
                val ran = run(binder, "script-file", "sh ${script.path}")
                log("script-file | complete=${ran.text == "b".repeat(2000) + "Z\n"} | bytes=${ran.bytes?.size}")
            } finally {
                script.delete()
            }
        }
        log("done")
    }

    /** Commands with a newline, an unquoted `#` and a backslash in the output. Read-only. */
    @Test
    fun measureNewlineAndBackslash() {
        val binder = binder()
        assertNotNull("PServerBinder is not available", binder)
        binder!!

        run(binder, "newline-plain", "echo a\necho b")
        run(binder, "newline-brace", "o=\$({\necho a\n} 2>&1); c=\$?; echo \"\$c|\$o\"")
        run(binder, "newline-brace-hash", "o=\$({\necho a #b\n} 2>&1); c=\$?; echo \"\$c|\$o\"")
        run(binder, "oneline-brace-hash", "o=\$({ echo a #b; } 2>&1); c=\$?; echo \"\$c|\$o\"")
        val echoed = run(binder, "echo-backslash", "echo 'a\\b' 'a\\\\b' 'a\\nb'")
        log("echo-backslash-hex | ${echoed.bytes?.joinToString(" ") { "%02x".format(it) }}")
        run(binder, "printf-backslash", "printf '%s\\n' 'a\\b' 'a\\\\b'")
        val wrapper = "o=\$({\nprintf '%s' 'a\\b\\\\c'\n} 2>&1); c=\$?; s=\$(printf '\\036'); printf '%s\\n' \"\$c|\${o//\$'\\n'/\$s}\""
        run(binder, "wrap-printf-multiline", wrapper)
        val oneLine = "o=\$({ printf '%s' 'a\\b\\\\c'; } 2>&1); c=\$?; s=\$(printf '\\036'); printf '%s\\n' \"\$c|\${o//\$'\\n'/\$s}\""
        run(binder, "wrap-printf-oneline", oneLine)
        log("wrap-lengths | multiline=${wrapper.length} | oneline=${oneLine.length}")
    }

    private companion object {
        const val TAG = "AtrioRootMeasure"
        const val CALL_TIMEOUT_MS = 5_000L
    }
}
