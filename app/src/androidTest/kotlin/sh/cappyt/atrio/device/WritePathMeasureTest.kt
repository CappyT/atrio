package sh.cappyt.atrio.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.provider.Settings
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Measures how the Hub writes each Device Function and reads each reading. It logs each result with the tag [TAG].
 *
 * Every test runs only with the instrumentation argument `writePaths`, so the normal test suite never writes.
 * Each test restores the first values in a `finally` block and fails when a restore does not hold.
 * Run one test at a time, inside a script that holds the device lock (`tools/with-device`).
 */
class WritePathMeasureTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val resolver = context.contentResolver
    private val pkg = context.packageName
    private val executor = Executors.newCachedThreadPool { r -> Thread(r, "wp-measure").apply { isDaemon = true } }
    private val started = System.nanoTime()

    private fun log(message: String) {
        message.chunked(3500).forEach { Log.i(TAG, it) }
    }

    private fun requireWrite() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("writePaths"))
    }

    private fun sinceStart() = (System.nanoTime() - started) / 1_000_000

    // ---- Root Helper -------------------------------------------------------------------------

    private fun rootRaw(command: String): Pair<String, Long> {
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
        return executor.submit(task).get(60, TimeUnit.SECONDS)
    }

    /** Runs [body] as a script file of the helper. Returns stdout and stderr with the lines joined by " ## ". */
    private fun sh(body: String): String {
        val file = File(context.filesDir, "wp-script.sh")
        file.writeText(body + "\n")
        try {
            val command = "s=' ## '; o=\$(sh ${file.path} 2>&1); printf '%s\\n' \"\${o//\$'\\n'/\$s}\""
            return rootRaw(command).first.trimEnd('\n')
        } finally {
            file.delete()
        }
    }

    /** Wakes the screen and resets the screen timeout. The key event of the shell counts as user activity. */
    private fun wake() {
        sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; input keyevent KEYCODE_SHIFT_LEFT")
        Thread.sleep(800)
    }

    // ---- Settings ---------------------------------------------------------------------------

    private fun get(key: String): String? = Settings.System.getString(resolver, key)

    private fun put(key: String, value: String): String = sh("settings put system $key '$value'")

    /** Puts [first] back through the helper. A null [first] deletes the key. Fails when the key differs. */
    private fun restore(key: String, first: String?) {
        if (first == null) sh("settings delete system $key") else sh("settings put system $key '$first'")
        val now = get(key)
        log("restore $key first=$first now=$now")
        if (now != first) throw AssertionError("RESTORE FAILED $key first=$first now=$now")
    }

    private fun restoreAppop(first: String) {
        sh("appops set $pkg WRITE_SETTINGS $first")
        val now = sh("appops get $pkg WRITE_SETTINGS")
        log("restore appop WRITE_SETTINGS first=$first now=$now")
        if (!now.startsWith("WRITE_SETTINGS: $first")) throw AssertionError("RESTORE FAILED appop first=$first now=$now")
    }

    private fun appopState() = sh("appops get $pkg WRITE_SETTINGS").substringBefore(";")

    private inner class Watch(vararg keys: String) {
        private val events = CopyOnWriteArrayList<Pair<Long, String>>()
        private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                events += System.nanoTime() to "uri=$uri selfChange=$selfChange"
            }
        }

        init {
            for (key in keys) resolver.registerContentObserver(Settings.System.getUriFor(key), false, observer)
        }

        fun clear() = events.clear()

        fun close() = resolver.unregisterContentObserver(observer)

        fun describe(t0: Long) =
            events.joinToString("; ") { "${(it.first - t0) / 1_000_000} ms ${it.second}" }.ifEmpty { "none" }
    }

    /**
     * Runs [write], waits 1 s, logs the result, the observer events and [probe]. When [probe] is set, it runs
     * again 5 s after the write. Returns the value of [key] after 1 s.
     */
    private fun attempt(label: String, watch: Watch, key: String, probe: (() -> String)?, write: () -> Any?): String? {
        watch.clear()
        val t0 = System.nanoTime()
        val outcome = try {
            "returned ${write()}"
        } catch (e: Throwable) {
            "threw ${e.javaClass.name}: ${e.message}"
        }
        val callMs = (System.nanoTime() - t0) / 1_000_000
        Thread.sleep(1000)
        val value = get(key)
        log("$label: $outcome, call=$callMs ms, $key now=$value, observer=[${watch.describe(t0)}], at 1 s: ${probe?.invoke()}")
        if (probe != null) {
            Thread.sleep(maxOf(0L, 5000 - (System.nanoTime() - t0) / 1_000_000))
            log("$label: at 5 s: ${probe()}")
        }
        return value
    }

    private fun read(path: String): String =
        try {
            File(path).readText().trim()
        } catch (e: Throwable) {
            "<${e.javaClass.simpleName}: ${e.message}>"
        }

    /** Reads nodes with a root shell, for nodes that the app cannot read. */
    private fun rootRead(vararg paths: String) =
        sh(paths.joinToString("; ") { "echo ${it.substringAfterLast('/')}=\$(cat $it 2>&1)" })

    private fun fanNodes() = "duty=${read(FAN_DUTY)} state=${read(FAN_STATE)} speed=${read(FAN_SPEED)}"

    // ---- 1. Fan mode write paths ---------------------------------------------------------------

    @Test
    fun fanModeWritePaths() {
        requireWrite()
        wake()
        val first = get("fan_mode")
        val appopFirst = appopState()
        log("1 first: fan_mode=$first appop=$appopFirst ${fanNodes()}")
        val watch = Watch("fan_mode")
        try {
            attempt("1a app putInt, no permission", watch, "fan_mode", ::fanNodes) {
                Settings.System.putInt(resolver, "fan_mode", 5)
            }
            restore("fan_mode", first)

            log("1b appop set: ${sh("appops set $pkg WRITE_SETTINGS allow; appops get $pkg WRITE_SETTINGS")}")
            attempt("1b app putInt, appop allow", watch, "fan_mode", ::fanNodes) {
                Settings.System.putInt(resolver, "fan_mode", 5)
            }
            restore("fan_mode", first)
            Thread.sleep(2000)
            log("1b after restore: ${fanNodes()}")

            attempt("1c helper settings put", watch, "fan_mode", ::fanNodes) {
                rootRaw("settings put system fan_mode 5")
            }
            restore("fan_mode", first)
            Thread.sleep(2000)
            log("1c after restore: ${fanNodes()}")
        } finally {
            watch.close()
            restore("fan_mode", first)
            restoreAppop(appopFirst.substringAfter(": "))
        }
    }

    // ---- 2. Brightness --------------------------------------------------------------------------

    private fun screenSnapshot() = sh(
        "dumpsys display | grep -E 'Display Brightness=|mBrightnessReason=' | head -2; " +
            "echo backlight=\$(cat /sys/class/backlight/panel0-backlight/brightness); " +
            "dumpsys power | grep -E 'mWakefulness=' | head -1; " +
            "dumpsys display | grep -oE ', state [A-Z]+, committedState [A-Z]+' | head -1",
    )

    @Test
    fun brightness() {
        requireWrite()
        wake()
        val first = get("screen_brightness")
        val firstMode = get("screen_brightness_mode")
        val appopFirst = appopState()
        log("2 first: screen_brightness=$first mode=$firstMode appop=$appopFirst")
        log("2 snapshot first: ${screenSnapshot()}")
        try {
            log("2 appop set: ${sh("appops set $pkg WRITE_SETTINGS allow; appops get $pkg WRITE_SETTINGS")}")
            for (value in listOf(255, 100, 50, 20, 10, 5, 2, 1, 0)) {
                wake()
                val t0 = System.nanoTime()
                val outcome = try {
                    "returned ${Settings.System.putInt(resolver, "screen_brightness", value)}"
                } catch (e: Throwable) {
                    "threw ${e.javaClass.name}: ${e.message}"
                }
                val ms = (System.nanoTime() - t0) / 1_000_000
                Thread.sleep(1500)
                log("2 putInt $value: $outcome call=$ms ms, setting now=${get("screen_brightness")}, at 1.5 s: ${screenSnapshot()}")
            }
            // Does the mode matter: automatic mode, then a brightness write.
            log("2 mode 1: ${runCatching { Settings.System.putInt(resolver, "screen_brightness_mode", 1) }}")
            Thread.sleep(2000)
            log("2 mode 1 snapshot: ${screenSnapshot()}")
            log("2 mode 1, putInt 30: ${runCatching { Settings.System.putInt(resolver, "screen_brightness", 30) }}")
            Thread.sleep(2000)
            log("2 mode 1, after putInt 30: setting=${get("screen_brightness")} ${screenSnapshot()}")
        } finally {
            runCatching { Settings.System.putInt(resolver, "screen_brightness_mode", firstMode!!.toInt()) }
            runCatching { Settings.System.putInt(resolver, "screen_brightness", first!!.toInt()) }
            Thread.sleep(1500)
            log("2 restored snapshot: ${screenSnapshot()}")
            restore("screen_brightness_mode", firstMode)
            restore("screen_brightness", first)
            restoreAppop(appopFirst.substringAfter(": "))
        }
    }

    // ---- 3. Performance mode --------------------------------------------------------------------

    private fun prop() = sh("getprop persist.vendor.debug.mode")

    @Test
    fun performanceMode() {
        requireWrite()
        wake()
        val firstPerf = get("performance_mode")
        val firstFan = get("fan_mode")
        val firstProp = prop()
        log("3 first: performance_mode=$firstPerf fan_mode=$firstFan persist.vendor.debug.mode=$firstProp")
        val watch = Watch("performance_mode", "fan_mode")
        try {
            val t0 = System.nanoTime()
            val out = rootRaw("settings put system performance_mode 0")
            log("3 helper settings put performance_mode 0: reply='${out.first}' call=${out.second} ms")
            var last = ""
            while ((System.nanoTime() - t0) / 1_000_000 < 7000) {
                val state = "performance_mode=${get("performance_mode")} fan_mode=${get("fan_mode")} prop=${prop()}"
                if (state != last) {
                    log("3 +${(System.nanoTime() - t0) / 1_000_000} ms $state")
                    last = state
                }
                Thread.sleep(50)
            }
            log("3 observer events: ${watch.describe(t0)}")

            val t1 = System.nanoTime()
            val set = sh("setprop persist.vendor.debug.mode 2; echo rc=\$?; getprop persist.vendor.debug.mode")
            log("3 setprop 2 through the helper: $set (${(System.nanoTime() - t1) / 1_000_000} ms)")
            Thread.sleep(1000)
            log("3 after 1 s: prop=${prop()} performance_mode=${get("performance_mode")} fan_mode=${get("fan_mode")}")
        } finally {
            watch.close()
            put("performance_mode", firstPerf!!)
            Thread.sleep(2500)
            log("3 after performance_mode restore: performance_mode=${get("performance_mode")} prop=${prop()} fan_mode=${get("fan_mode")}")
            sh("setprop persist.vendor.debug.mode ${firstProp.trim()}")
            put("fan_mode", firstFan!!)
            Thread.sleep(1000)
            log("3 restored: performance_mode=${get("performance_mode")} prop=${prop()} fan_mode=${get("fan_mode")}")
            assertEquals("persist.vendor.debug.mode", firstProp.trim(), prop().trim())
            restore("performance_mode", firstPerf)
            restore("fan_mode", firstFan)
        }
    }

    // ---- 4. Fan Custom and temperature source ---------------------------------------------------

    @Test
    fun fanCustom() {
        requireWrite()
        wake()
        val firstMode = get("fan_mode")
        val firstSpeed = get("fan_speed")
        val firstArea = get("fan_thermal_management_area")
        log("4 first: fan_mode=$firstMode fan_speed=$firstSpeed area=$firstArea ${fanNodes()}")
        try {
            put("fan_mode", "6")
            for (speed in listOf(0, 50, 100)) {
                put("fan_speed", speed.toString())
                Thread.sleep(1000)
                log("4 fan_mode=6 fan_speed=$speed at 1 s: ${fanNodes()}")
                Thread.sleep(2000)
                log("4 fan_mode=6 fan_speed=$speed at 3 s: ${fanNodes()}")
            }
            put("fan_thermal_management_area", "GPU")
            log("4 area written GPU, read back=${get("fan_thermal_management_area")} (settings get: ${sh("settings get system fan_thermal_management_area")})")
        } finally {
            restore("fan_mode", firstMode)
            restore("fan_speed", firstSpeed)
            restore("fan_thermal_management_area", firstArea)
            Thread.sleep(1500)
            log("4 restored: ${fanNodes()}")
        }
    }

    // ---- 5. Stick LEDs --------------------------------------------------------------------------

    /** The nodes cannot be read (EIO). The time of the last write shows that a write reached the node. */
    private fun ledNodes() = sh(
        "for f in /sys/class/sn3112l/led/enable /sys/class/sn3112l/led/brightness " +
            "/sys/class/sn3112r/led/enable /sys/class/sn3112r/led/brightness; do " +
            "set -- \$(ls -l --full-time \$f); echo \$7 \${9#/sys/class/}; done; echo now \$(date +%T.%N)",
    )

    private fun putTimed(key: String, value: String) =
        sh("echo put-start \$(date +%T.%N); settings put system $key '$value'; echo put-end \$(date +%T.%N)")

    @Test
    fun stickLeds() {
        requireWrite()
        wake()
        val keys = listOf("joystick_light_enabled", "joystick_led_light_picker_color", "led_light_brightness_percent")
        val first = keys.associateWith { get(it) }
        log("5 first: $first nodes: ${ledNodes()}")
        log("5 app reads: ${read("/sys/class/sn3112l/led/enable")} | ${read("/sys/class/sn3112l/led/brightness")} | ${read("/sys/class/sn3112r/led/enable")}")
        log("5 node modes: ${sh("ls -lZ /sys/class/sn3112l/led/ /sys/class/sn3112r/led/ | head -20")}")
        try {
            for ((key, value) in listOf(
                "joystick_light_enabled" to "1,1",
                "joystick_led_light_picker_color" to "#ffff0000,#ffff0000",
                "led_light_brightness_percent" to "1.0",
                "led_light_brightness_percent" to "0.2",
                "joystick_light_enabled" to "1,0",
            )) {
                log("5 before $key=$value: ${ledNodes()}")
                log("5 write: ${putTimed(key, value)}")
                Thread.sleep(1000)
                log("5 after $key=$value at 1 s: ${ledNodes()}")
            }
        } finally {
            for (key in keys) restore(key, first[key])
            Thread.sleep(1000)
            log("5 restored nodes: ${ledNodes()}")
        }
    }

    // ---- 6. Charge limit and charge separation --------------------------------------------------

    private fun chargeNodes() = rootRead(
        "/sys/class/qcom-battery/limit_capacity_charge", "/sys/class/qcom-battery/usb_charge_now",
        "/sys/class/power_supply/battery/status", "/sys/class/power_supply/battery/capacity",
        "/sys/class/power_supply/battery/current_now",
    )

    @Test
    fun chargeControls() {
        requireWrite()
        wake()
        val firstLimit = get("percent_80_charge_limit")
        val firstSeparation = get("is_charging_separation")
        log("6 app reads: ${read("/sys/class/qcom-battery/limit_capacity_charge")} | ${read("/sys/class/qcom-battery/usb_charge_now")}")
        log("6 first: percent_80_charge_limit=$firstLimit is_charging_separation=$firstSeparation ${chargeNodes()}")
        try {
            put("percent_80_charge_limit", "0")
            Thread.sleep(1000)
            log("6 limit 0 at 1 s: ${chargeNodes()}")
            Thread.sleep(3000)
            log("6 limit 0 at 4 s: ${chargeNodes()}")
            put("percent_80_charge_limit", "1")
            Thread.sleep(1000)
            log("6 limit 1 at 1 s: ${chargeNodes()}")
            put("is_charging_separation", "1")
            Thread.sleep(1000)
            log("6 separation 1 at 1 s: ${chargeNodes()}")
            Thread.sleep(2000)
            log("6 separation 1 at 3 s: ${chargeNodes()}")
            put("is_charging_separation", "0")
            Thread.sleep(1000)
            log("6 separation 0 at 1 s: ${chargeNodes()}")
        } finally {
            restore("percent_80_charge_limit", firstLimit)
            restore("is_charging_separation", firstSeparation)
            Thread.sleep(1000)
            log("6 restored: ${chargeNodes()}")
        }
    }

    // ---- 7. Refresh rate ------------------------------------------------------------------------

    private fun displayMode() =
        sh(
            "dumpsys display | grep -E 'mActiveModeId|PRIORITY_USER_SETTING' | head -4; " +
                "dumpsys display | grep -oE 'modeId [0-9]+, defaultModeId' | head -1",
        )

    @Test
    fun refreshRate() {
        requireWrite()
        wake()
        val firstMin = get("min_refresh_rate")
        val firstPeak = get("peak_refresh_rate")
        val appopFirst = appopState()
        log("7 first: min=$firstMin peak=$firstPeak appop=$appopFirst mode: ${displayMode()}")
        try {
            put("min_refresh_rate", "60.0")
            put("peak_refresh_rate", "60.0")
            Thread.sleep(1000)
            log("7 helper 60.0 both at 1 s: ${displayMode()}")
            Thread.sleep(2000)
            log("7 helper 60.0 both at 3 s: ${displayMode()}")
            restore("min_refresh_rate", firstMin)
            restore("peak_refresh_rate", firstPeak)
            Thread.sleep(1000)
            log("7 helper restored at 1 s: ${displayMode()}")
            Thread.sleep(2000)
            log("7 helper restored at 3 s: ${displayMode()}")

            log("7 appop set: ${sh("appops set $pkg WRITE_SETTINGS allow; appops get $pkg WRITE_SETTINGS")}")
            val outcomePeak = try {
                "returned ${Settings.System.putFloat(resolver, "peak_refresh_rate", 60f)}"
            } catch (e: Throwable) {
                "threw ${e.javaClass.name}: ${e.message}"
            }
            Thread.sleep(1000)
            log("7 app putFloat peak 60f: $outcomePeak, peak now=${get("peak_refresh_rate")} min=${get("min_refresh_rate")} at 1 s: ${displayMode()}")
            val outcomeMin = try {
                "returned ${Settings.System.putFloat(resolver, "min_refresh_rate", 60f)}"
            } catch (e: Throwable) {
                "threw ${e.javaClass.name}: ${e.message}"
            }
            Thread.sleep(1000)
            log("7 app putFloat min 60f: $outcomeMin, peak=${get("peak_refresh_rate")} min=${get("min_refresh_rate")} at 1 s: ${displayMode()}")
            Thread.sleep(2000)
            log("7 app both at 3 s: ${displayMode()}")
        } finally {
            restore("min_refresh_rate", firstMin)
            restore("peak_refresh_rate", firstPeak)
            restoreAppop(appopFirst.substringAfter(": "))
            Thread.sleep(3000)
            log("7 restored: ${displayMode()}")
        }
    }

    // ---- 8. Controller style and trigger mode ---------------------------------------------------

    private fun inputSnapshot() = sh(
        "dumpsys input | grep -E '^  Device [0-9]+: |^    [0-9]+: Retroid|Generation:|Classes:.*GAMEPAD|    Sources:.*GAMEPAD|ControllerNum: [1-9]|KeyLayoutFile: .*(Generic|gpio)' | head -30; " +
            "echo props: \$(getprop | grep -i gamepad | tr '\\n' ' ')",
    )

    private fun styleKeys() =
        listOf("temp_abxy_layout_mode", "flip_button_layout", "no_create_gamepad_button_layout").joinToString(" ") { "$it=${get(it)}" }

    @Test
    fun controllerStyle() {
        requireWrite()
        wake()
        val keys = listOf("temp_abxy_layout_mode", "flip_button_layout", "no_create_gamepad_button_layout", "trigger_input_mode")
        val first = keys.associateWith { get(it) }
        log("8 first: $first")
        log("8 input snapshot first: ${inputSnapshot()}")
        try {
            val t0 = System.nanoTime()
            val out = sh("settings put system temp_abxy_layout_mode 0; settings put system flip_button_layout 1; settings put system no_create_gamepad_button_layout 0")
            log("8 style 0 written: '$out' in ${(System.nanoTime() - t0) / 1_000_000} ms, ${styleKeys()}")
            for (ms in listOf(500L, 1000L, 1500L)) {
                Thread.sleep(ms)
                log("8 style 0, +${(System.nanoTime() - t0) / 1_000_000} ms: ${inputSnapshot()}")
            }
            Thread.sleep(3000)
            log("8 style 0, 3 s after the write: ${inputSnapshot()}")

            val t1 = System.nanoTime()
            sh("settings put system temp_abxy_layout_mode 1; settings put system flip_button_layout 0; settings put system no_create_gamepad_button_layout 0")
            log("8 style 1 written, ${styleKeys()}")
            for (ms in listOf(500L, 1000L, 1500L)) {
                Thread.sleep(ms)
                log("8 style 1, +${(System.nanoTime() - t1) / 1_000_000} ms: ${inputSnapshot()}")
            }

            put("trigger_input_mode", "0")
            log("8 trigger_input_mode written 0, read back=${get("trigger_input_mode")}")
        } finally {
            for (key in keys) restore(key, first[key])
            Thread.sleep(1500)
            log("8 restored: ${styleKeys()} trigger_input_mode=${get("trigger_input_mode")} input: ${inputSnapshot()}")
        }
    }

    // ---- 9. Readings from the app process, no root ---------------------------------------------

    private class Series(val name: String) {
        val points = ArrayList<Pair<Long, String>>()
        fun add(t: Long, v: String) {
            if (points.lastOrNull()?.second != v) points += t to v
        }
        fun summary(): String {
            val values = points.map { it.second }
            val gaps = points.zipWithNext { a, b -> b.first - a.first }
            val numbers = values.mapNotNull { it.toDoubleOrNull() }
            val range = if (numbers.size == values.size && numbers.isNotEmpty()) " min=${numbers.min()} max=${numbers.max()}" else ""
            return "$name: first=${values.firstOrNull()} changes=${points.size - 1} distinct=${values.toSet().size}" +
                " meanGap=${if (gaps.isEmpty()) "n/a" else "${gaps.average().toLong()} ms"}$range" +
                " values=${values.take(8)}"
        }
    }

    @Test
    fun readings() {
        requireWrite()
        val bm = context.getSystemService(BatteryManager::class.java)
        val dir = File("/sys/class/power_supply/battery")
        log("9 battery dir list=${dir.list()?.sorted()}")
        log("9 power_supply list=${File("/sys/class/power_supply").list()?.sorted()}")
        val nodeNames = listOf(
            "current_now", "current_avg", "voltage_now", "voltage_avg", "power_now", "power_avg", "status", "capacity",
            "temp", "charge_counter", "charge_now", "charge_full", "health", "present", "type", "online",
            "constant_charge_current_max", "input_current_limit", "voltage_max",
        )
        log("9 node reads first: " + nodeNames.joinToString(" ") { "$it=${read("/sys/class/power_supply/battery/$it")}" })
        log("9 usb node reads: " + listOf("online", "current_now", "voltage_now", "type").joinToString(" ") { "$it=${read("/sys/class/power_supply/usb/$it")}" })
        log("9 fan speed first: ${read(FAN_SPEED)}")
        val series = LinkedHashMap<String, Series>()
        fun add(name: String, t: Long, v: String) = series.getOrPut(name) { Series(name) }.add(t, v)
        val begin = System.nanoTime()
        while ((System.nanoTime() - begin) / 1_000_000 < 20_000) {
            val t = (System.nanoTime() - begin) / 1_000_000
            add("fan speed node", t, read(FAN_SPEED))
            add("BM CURRENT_NOW", t, bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toString())
            add("BM CURRENT_AVERAGE", t, bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE).toString())
            add("BM CHARGE_COUNTER", t, bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).toString())
            add("BM CAPACITY", t, bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).toString())
            add("BM ENERGY_COUNTER", t, bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER).toString())
            val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            add("sticky voltage", t, sticky?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1).toString())
            add("sticky temperature", t, sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1).toString())
            add("sticky level", t, sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1).toString())
            add("sticky status", t, sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1).toString())
            add("sticky plugged", t, sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1).toString())
            for (node in listOf("current_now", "voltage_now", "power_now", "current_avg", "status")) {
                add("node $node", t, read("/sys/class/power_supply/battery/$node"))
            }
            Thread.sleep(200)
        }
        for (s in series.values) log("9 ${s.summary()}")
        log("9 sticky extras: ${context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.extras?.keySet()?.sorted()}")
    }

    // ---- 10. Volume -----------------------------------------------------------------------------

    @Test
    fun volume() {
        requireWrite()
        val audio = context.getSystemService(AudioManager::class.java)
        val first = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        val volumeKeys = sh("settings list system | grep -E '^volume'")
        log("10 first: volume=$first min=$min max=$max mode=${audio.mode} ringer=${audio.ringerMode} volume keys: $volumeKeys")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val extras = intent.extras?.keySet()?.sorted()?.joinToString(" ") { "$it=${intent.extras?.get(it)}" }
                log("10 EVENT +${sinceStart()} ms broadcast ${intent.action} $extras")
            }
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                log("10 EVENT +${sinceStart()} ms observer uri=$uri selfChange=$selfChange volume now=${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}")
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
            addAction("android.media.MASTER_MUTE_CHANGED_ACTION")
            addAction("android.media.STREAM_DEVICES_CHANGED_ACTION")
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        resolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        try {
            val target = if (first == 3) 4 else 3
            log("10 app setStreamVolume $target, +${sinceStart()} ms")
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            Thread.sleep(1500)
            log("10 app volume now=${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}; setStreamVolume $first")
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, first, 0)
            Thread.sleep(1500)
            log("10 app volume now=${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}")
            log("10 READY-EXTERNAL")
            Thread.sleep(14_000)
            log("10 end of the external window: volume=${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}")
        } finally {
            context.unregisterReceiver(receiver)
            resolver.unregisterContentObserver(observer)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, first, 0)
            Thread.sleep(800)
            log("10 restored: volume=${audio.getStreamVolume(AudioManager.STREAM_MUSIC)} keys: ${sh("settings list system | grep -E '^volume'")}")
            assertEquals(first, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        }
    }

    /** Runs the script file at the path of the argument `probeScript` as root and logs its output. */
    @Test
    fun probe() {
        requireWrite()
        val path = InstrumentationRegistry.getArguments().getString("probeScript")
        assumeTrue(path != null)
        val command = "s=' ## '; o=\$(sh $path 2>&1); printf '%s\\n' \"\${o//\$'\\n'/\$s}\""
        val (out, ms) = rootRaw(command)
        log("probe $path ($ms ms): ${out.trimEnd('\n')}")
    }

    private companion object {
        const val TAG = "AtrioWritePath"
        const val FAN_DUTY = "/sys/class/gpio5_pwm2/duty"
        const val FAN_STATE = "/sys/class/gpio5_pwm2/state"
        const val FAN_SPEED = "/sys/class/gpio5_pwm2/speed"
    }
}
