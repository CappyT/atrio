package sh.cappyt.atrio.driver

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Runs the scripts of the assets with a real shell on a folder of fake nodes. The commands of the device are fakes too. */
class ScriptsTest {
    private val root: File = Files.createTempDirectory("atrio-scripts").toFile()
    private val bin = File(root, "bin").apply { mkdirs() }
    private val dir = File(root, "watchdog").apply { mkdirs() }
    private val state = node("sys/class/gpio5_pwm2/state", "0")
    private val duty = node("sys/class/gpio5_pwm2/duty", "0")
    private val panel = node("sys/class/backlight/panel0-backlight/bl_power", "1")
    private val dp = node("sys/class/drm/card0-DP-1/status", "disconnected")
    private val battery = node("sys/class/power_supply/battery/status", "Discharging")
    private val heat = node("sys/class/thermal/thermal_zone1/temp", "45000")

    init {
        node("sys/class/thermal/thermal_zone1/type", "cpu-0")
        node("sys/class/gpio5_pwm2/en_backlight", "0")
        node("proc/uptime", "1000.52 3000.10")
        node("proc/sys/kernel/random/boot_id", "boot-a")
        power("Awake")
        // Each sleep is one check of the loop. After the last one the vendor process shows up and ends the loop.
        command("sleep", "echo x >> $root/sleeps; if [ -x $root/on-sleep ]; then . $root/on-sleep; fi")
        checks(3)
    }

    @AfterTest
    fun clean() {
        root.deleteRecursively()
    }

    private fun node(path: String, text: String) = File(root, path).apply { parentFile.mkdirs(); writeText(text + "\n") }

    private fun command(name: String, body: String) =
        File(bin, name).apply { writeText("#!/bin/sh\n$body\n"); setExecutable(true) }

    private fun power(wakefulness: String) = command("dumpsys", "echo '  mWakefulness=$wakefulness'")

    private fun checks(count: Int) = command("pidof", "[ \$(wc -l < $root/sleeps) -gt $count ]")

    private fun beat(text: String) = File(dir, "heartbeat").writeText(text + "\n")

    private fun run(vararg command: String, environment: Map<String, String> = emptyMap()): Pair<Int, String> {
        val process = ProcessBuilder(*command).redirectErrorStream(true).apply {
            environment()["PATH"] = "$bin:${System.getenv("PATH")}"
            environment().putAll(environment)
        }.start()
        assertTrue(process.waitFor(20, TimeUnit.SECONDS), "the script did not end")
        return process.exitValue() to process.inputStream.bufferedReader().readText().trim()
    }

    private fun watch() = run("sh", "src/main/assets/driver/watchdog.sh", dir.path, root.path)

    private fun fan() = state.readText().trim() to duty.readText().trim()

    @Test
    fun aFreshHeartbeatLeavesTheFanAlone() {
        beat("985 boot-a")
        watch()
        assertEquals("0" to "0", fan())
        assertEquals("1", panel.readText().trim())
    }

    @Test
    fun anOldAMissingAndAForeignHeartbeatRunTheFan() {
        for (text in listOf("984 boot-a", null, "990 boot-b", "1500 boot-a", "junk")) {
            state.writeText("0\n"); duty.writeText("0\n"); File(root, "sleeps").delete(); File(dir, "heartbeat").delete()
            if (text != null) beat(text)
            watch()
            assertEquals("1" to "25000", fan(), "for $text")
            assertEquals("0", panel.readText().trim())
        }
    }

    @Test
    fun oneOldCheckIsNotEnough() {
        checks(1)
        watch()
        assertEquals("0" to "0", fan())
        // The console woke with an old heartbeat, and Atrio confirms the fan before the second check.
        File(root, "sleeps").delete()
        checks(3)
        beat("100 boot-a")
        File(root, "on-sleep").apply {
            writeText("[ \$(wc -l < $root/sleeps) -ge 2 ] && echo '999 boot-a' > $dir/heartbeat\n"); setExecutable(true)
        }
        watch()
        assertEquals("0" to "0", fan())
    }

    @Test
    fun aSleepingConsoleRestsUnlessItChargesOrHasADisplay() {
        power("Asleep")
        watch()
        assertEquals("0" to "0", fan())
        for (use in listOf({ battery.writeText("Charging\n") }, { battery.writeText("Discharging\n"); dp.writeText("connected\n") })) {
            state.writeText("0\n"); duty.writeText("0\n"); File(root, "sleeps").delete()
            use()
            watch()
            assertEquals("1" to "25000", fan())
            assertEquals("1", panel.readText().trim())
        }
    }

    @Test
    fun theTimeAsleepDoesNotCountAtAWake() {
        beat("100 boot-a")
        checks(4)
        // Asleep for three checks, then awake for one: Atrio still has time to confirm the fan.
        command("dumpsys", "[ \$(wc -l < $root/sleeps) -le 3 ] && echo mWakefulness=Asleep || echo mWakefulness=Awake")
        watch()
        assertEquals("0" to "0", fan())
    }

    @Test
    fun noAnswerOfTheSystemServerIsNotSleep() {
        command("dumpsys", "exit 1")
        watch()
        assertEquals("1" to "25000", fan())
    }

    @Test
    fun theFanThatTheLoopStartedStopsWhenTheConsoleSleeps() {
        checks(5)
        command("dumpsys", "[ \$(wc -l < $root/sleeps) -le 3 ] && echo mWakefulness=Awake || echo mWakefulness=Asleep")
        File(root, "on-sleep").apply { writeText("cat $duty >> $root/duties\n"); setExecutable(true) }
        watch()
        assertTrue("25000" in File(root, "duties").readLines())
        assertEquals("0" to "0", fan())
    }

    @Test
    fun aHotConsoleThatSleepsGetsTheFanUntilItIsCool() {
        power("Asleep")
        beat("990 boot-a")
        heat.writeText("95000\n")
        checks(4)
        File(root, "on-sleep").apply {
            writeText("[ \$(wc -l < $root/sleeps) -ge 3 ] && echo 50000 > $heat; cat $duty >> $root/duties\n"); setExecutable(true)
        }
        watch()
        assertTrue("25000" in File(root, "duties").readLines())
        assertEquals("0" to "0", fan())
    }

    @Test
    fun aHigherDutyStays() {
        duty.writeText("38000\n")
        watch()
        assertEquals("1" to "38000", fan())
    }

    @Test
    fun ninetyDegreesRunsTheFanWithAFreshHeartbeat() {
        beat("990 boot-a")
        power("Asleep")
        heat.writeText("90000\n")
        watch()
        assertEquals("1" to "25000", fan())
    }

    @Test
    fun aHotGpuRunsTheFanWithACoolCpu() {
        beat("990 boot-a")
        power("Asleep")
        node("sys/class/thermal/thermal_zone2/type", "gpuss-0")
        node("sys/class/thermal/thermal_zone2/temp", "91000")
        watch()
        assertEquals("1" to "25000", fan())
    }

    @Test
    fun theLoopHoldsTheLockAndLeavesWhenANewerOneTakesIt() {
        File(dir, "lock").writeText("1 boot-old 0\n")
        checks(50)
        File(root, "on-sleep").apply {
            writeText("cp $dir/lock $root/seen 2>/dev/null; echo '99999 boot-a 2' > $dir/lock\n"); setExecutable(true)
        }
        watch()
        assertTrue(File(root, "seen").readText().trim().endsWith(" boot-a 2"))
        assertEquals(1, File(root, "sleeps").readLines().size)
        assertEquals("99999 boot-a 2", File(dir, "lock").readText().trim())
    }

    @Test
    fun theLoopStaysWhenAtrioIsGone() {
        File(root, "on-sleep").apply { writeText("rm -rf $dir\n"); setExecutable(true) }
        watch()
        assertEquals("1" to "25000", fan())
    }

    private val swap = File(root, "data/swap.img").apply { parentFile.mkdirs() }
    private val swaps = node("swaps", "Filename\tType")

    private fun list() = swaps.writeText("Filename\tType\n${swap.path}\tfile\n")

    private fun swap(vararg arguments: String): Pair<Int, String> =
        run("sh", "src/main/assets/driver/swap.sh", *arguments, environment = mapOf("SWAPS" to swaps.path))

    private fun swapOn(free: String = "1") = swap("on", swap.path, "2", free, "2097152")

    private fun swapOff() = swap("off", swap.path)

    private fun swapCommands(swapon: String = "exit 0", swapoff: String = "exit 0") {
        command("mkswap", "echo mk >> $root/calls")
        command("swapon", "echo on >> $root/calls; $swapon")
        command("swapoff", "echo off >> $root/calls; $swapoff")
    }

    private fun calls() = File(root, "calls").let { if (it.exists()) it.readLines() else emptyList() }

    @Test
    fun aSwapFileOfTheRightSizeIsNotWrittenAgain() {
        swapCommands()
        swap.writeBytes(ByteArray(2 * 1048576) { 7 })
        assertEquals(0 to "done", swapOn())
        assertEquals(7, swap.readBytes()[0])
        assertEquals(listOf("on"), calls())
        list()
        assertEquals(0 to "done", swapOn())
        assertEquals(listOf("on"), calls())
    }

    @Test
    fun aMissingAWrongAndARefusedFileAreCreated() {
        swapCommands()
        assertEquals(0 to "created, before: size none\ndone", swapOn())
        assertEquals(2L * 1048576, swap.length())
        swap.writeText("short")
        assertEquals(0 to "created, before: size 5\ndone", swapOn())
        // The first call refuses the old file, and the second one takes the new file.
        swapCommands(swapon = "[ \$(grep -c on $root/calls) -gt 1 ] || { echo busy; exit 1; }")
        File(root, "calls").delete()
        assertEquals(0 to "created, before: busy\ndone", swapOn())
    }

    @Test
    fun noSpaceAndAFailureLeaveNoFile() {
        swapCommands(swapon = "exit 1")
        assertEquals(1 to "no space", swapOn(free = "999999999"))
        assertFalse(swap.exists())
        assertEquals(1 to "failed", swapOn())
        assertFalse(swap.exists())
    }

    @Test
    fun offRemovesTheFileOnlyWhenTheKernelLetsItGo() {
        swap.writeText("pages")
        list()
        swapCommands(swapoff = "exit 1")
        assertEquals(1 to "failed", swapOff())
        assertTrue(swap.exists())
        swapCommands(swapoff = "echo Filename > $swaps")
        assertEquals(0 to "done", swapOff())
        assertFalse(swap.exists())
    }

    /** A removal that stopped after `swapoff` left the file. */
    @Test
    fun offEndsARemovalThatStoppedHalfWay() {
        swap.writeText("pages")
        swapCommands()
        assertEquals(0 to "done", swapOff())
        assertFalse(swap.exists())
        assertEquals(0 to "done", swapOff())
        assertEquals(emptyList(), calls())
    }

    /** The shell of the console counts with 32 bits: a product over 2 GB is wrong there and right on a workstation. */
    @Test
    fun noScriptMultiplies() {
        for (name in listOf("swap.sh", "watchdog.sh")) {
            val text = File("src/main/assets/driver/$name").readText()
            assertEquals(emptyList(), Regex("\\$\\(\\([^)]*\\*[^)]*\\)\\)").findAll(text).map { it.value }.toList(), name)
        }
    }
}
