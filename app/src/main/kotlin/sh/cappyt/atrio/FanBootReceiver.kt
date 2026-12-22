package sh.cappyt.atrio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import sh.cappyt.atrio.driver.FanRules

/**
 * Runs the fan from the first moment of a start until [HardwareDriver] takes it. It works before the first unlock, so it
 * must not read the store or a file of the app.
 */
class FanBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        if (packageInfo(context.packageManager, HardwareDriver.HANDHELD_SETTINGS) != null) return
        val done = writeNode("${HardwareDriver.FAN}/state", "1") && writeNode("${HardwareDriver.FAN}/duty", FanRules.SportDuty.toString())
        Log.i(DRIVER_TAG, "fan at the start: $done")
    }
}
