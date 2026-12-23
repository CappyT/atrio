package sh.cappyt.atrio.device

import android.content.Context
import sh.cappyt.atrio.R

/** The name of a CPU limit: the clock of the fastest core, or "none". */
fun cpuLimitText(context: Context, value: Int): String =
    ClockLimits.cpuGigahertz(value)?.let { context.getString(R.string.clock_gigahertz, it) } ?: context.getString(R.string.clock_no_limit)

fun gpuLimitText(context: Context, value: Int): String =
    ClockLimits.gpuMegahertz(value)?.let { context.getString(R.string.clock_megahertz, it) } ?: context.getString(R.string.clock_no_limit)
