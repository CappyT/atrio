package sh.cappyt.atrio.driver

/** The root commands for the loop `watchdog.sh` in [folder]. */
class WatchdogCommands(private val folder: String, private val version: String) {
    /** Succeeds when a loop of this start of the console and of this version runs. */
    val check: String =
        "read -r p b v < $folder/lock && [ \"\$b\" = \"\$(cat /proc/sys/kernel/random/boot_id)\" ] && " +
            "[ \"\$v\" = $version ] && grep -q $folder/watchdog.sh /proc/\$p/cmdline"

    /** The loop gets a session of its own and no output of the caller, so it outlives the call. */
    val start: String = "setsid sh $folder/watchdog.sh $folder < /dev/null > /dev/null 2>&1 &"

    companion object {
        fun version(script: String): String = script.lineSequence().first { it.startsWith("VERSION=") }.removePrefix("VERSION=")
    }
}
