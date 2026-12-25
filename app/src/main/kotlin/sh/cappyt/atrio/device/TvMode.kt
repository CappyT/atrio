package sh.cappyt.atrio.device

/** One mode of the video output. [rds] turns the picture as the vendor does for its mode RDS. */
data class TvMode(val width: Int, val height: Int, val hertz: Int, val rds: Boolean = false) {
    companion object {
        /** The list of the vendor, in its order. Null lets the console and the display choose. */
        val All: List<TvMode?> = listOf(
            null,
            TvMode(1920, 1080, 60, rds = true),
            TvMode(3840, 2160, 60),
            TvMode(2560, 1440, 120),
            TvMode(2560, 1440, 144),
            TvMode(1920, 1080, 60),
            TvMode(1920, 1080, 120),
            TvMode(1920, 1080, 240),
        )

        /** The console reads the properties when the cable goes in. */
        fun commands(mode: TvMode?): List<String> = buildList {
            if (mode != null) {
                add("setprop persist.vendor.dp.hdisplay ${mode.width}")
                add("setprop persist.vendor.dp.vdisplay ${mode.height}")
                add("setprop persist.vendor.dp.fps ${mode.hertz}")
            }
            add("setprop persist.panel.rds.orientation ${if (mode?.rds == true) 270 else 0}")
            add("setprop persist.vendor.dp.select ${if (mode == null) 0 else 1}")
        }
    }
}
