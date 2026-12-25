package sh.cappyt.atrio.driver

import kotlin.math.abs

/** One direct write to a node that the app process can open. */
data class NodeWrite(val path: String, val value: String)

/** The charge nodes. Only root can write them, so each rule gives shell commands. */
object ChargeRules {
    private const val BATTERY = "/sys/class/qcom-battery"

    /** The commands for `percent_80_charge_limit` and `charging_limit_power_limit`. An unknown value writes nothing. */
    fun limit(limit: Int?, power: Int?): List<String> = buildList {
        val on = limit ?: 0
        if (on == 0 || on == 1) add("echo $on > $BATTERY/limit_capacity_charge")
        when (power ?: 0) {
            0 -> addAll(listOf("echo 0 > $BATTERY/force_5v", "echo 1 > $BATTERY/soh_protect"))
            1 -> addAll(listOf("echo 0 > $BATTERY/soh_protect", "echo 1 > $BATTERY/force_5v"))
        }
    }

    /** `is_charging_separation` cuts the charge only while the screen is on. */
    fun separation(key: Int?, screenOn: Boolean): String =
        "echo ${if (key == 1 && screenOn) 0 else 1} > $BATTERY/usb_charge_now"
}

object LedRules {
    private const val LEFT = "/sys/class/sn3112l/led"
    private const val RIGHT = "/sys/class/sn3112r/led"
    private const val DEFAULT_COLOUR = "#2BE0D8,#2BE0D8"
    private val Colour = Regex("#(?:[0-9a-fA-F]{2})?([0-9a-fA-F]{6})")

    val Dark = listOf(NodeWrite("$LEFT/enable", "0"), NodeWrite("$RIGHT/enable", "0"))

    /** The writes for the three keys, each `left,right`, or null when a text does not parse. */
    fun writes(enabled: String?, colours: String?, brightness: Float?): List<NodeWrite>? {
        val on = (enabled ?: "0,0").split(',').map { it.trim() }
        if (on.size != 2 || on.any { it != "0" && it != "1" }) return null
        val rgb = (colours ?: DEFAULT_COLOUR).split(',').map { Colour.matchEntire(it.trim())?.groupValues?.get(1)?.toInt(16) ?: return null }
        if (rgb.size != 2) return null
        val share = (brightness ?: 0.5f).takeUnless { it.isNaN() }?.coerceIn(0f, 1f) ?: return null
        fun text(colour: Int) = listOf(16, 8, 0).joinToString(":", prefix = "1-") { ((colour shr it and 0xFF) * share).toInt().toString() }
        return listOf(
            NodeWrite("$LEFT/enable", on[0]),
            NodeWrite("$RIGHT/enable", on[1]),
            NodeWrite("$LEFT/brightness", text(rgb[0])),
            NodeWrite("$RIGHT/brightness", text(rgb[1])),
        )
    }
}

object HapticRules {
    private val steps = listOf(0.2f to 700, 0.6f to 1000, 0.9f to 1300, 1.0f to 1600)

    /** The command for `vibrate_strength_value`. A value between two steps takes the nearest one. */
    fun command(strength: Float?): String {
        val value = strength?.takeUnless { it.isNaN() } ?: 0.6f
        return "echo ${steps.minBy { abs(it.first - value) }.second} > /d/haptics/user_vmax_mv"
    }
}

/** The external display on the USB-C port. */
object VideoRules {
    const val STATUS = "/sys/class/drm/card0-DP-1/status"
    private const val BACKLIGHT = "/sys/class/backlight/panel0-backlight/bl_power"
    private const val PANEL = "/sys/class/gpio5_pwm2/en_backlight"
    private const val DP = "/sys/class/dp_control/dp_state/state"

    /** Gives the DP audio to the display, or keeps it on the console. */
    fun audio(onDisplay: Boolean): String = "echo ${if (onDisplay) 0 else 1} > /sys/devices/platform/soc/soc:extcon-demo/state"

    /** [forced] is `force_landscape`, and [onVideo] is `force_landscape_when_output_video`. */
    fun landscape(forced: Int?, onVideo: Int?, connected: Boolean): Boolean = forced == 1 || (connected && onVideo != 0)

    fun connected(status: String?): Boolean = status?.trim() == "connected"

    /** [closeScreen] is `close_screen_when_output_video`. With no display the internal screen always goes on. */
    fun commands(connected: Boolean, closeScreen: Int?): List<String> = buildList {
        if (!connected) {
            addAll(listOf("echo 1 > $PANEL", "echo 0 > $BACKLIGHT"))
        } else if (closeScreen != 0) {
            addAll(listOf("echo 1 > $BACKLIGHT", "echo 0 > $PANEL"))
        }
        val flag = if (connected) 1 else 0
        add("setprop persist.sys.hdmiisconnect $flag")
        add("setprop sys.dp.isconnect $flag")
        add("setprop persist.prevent.hdmi.state.connecting.reboot $connected")
        add("settings put global lid_behavior ${1 - flag}")
    }

    fun power(on: Boolean): String = "echo ${if (on) 1 else 0} > $DP"
}

/** The mode of the vendor against uneven colours of the OLED at a very low brightness. */
object PanelRules {
    const val ULTRA_BLACK = "/sys/class/enhance_color_class/enhance_color_device/enhance_color"

    /** The command for `atrio_ultra_black`. A key that is absent leaves the panel as it is. */
    fun ultraBlack(key: Int?): String? = if (key == 0 || key == 1) "echo 0x$key > $ULTRA_BLACK" else null
}

object ProcessRules {
    private const val FLAG = "activity_manager max_cached_processes"

    /** The command for `process_limit`. A key that is absent changes nothing, and -1 gives the limit back to Android. */
    fun limit(key: Int?): String? = when (key) {
        -1 -> "device_config delete $FLAG"
        in 0..4 -> "device_config put $FLAG $key"
        else -> null
    }
}
