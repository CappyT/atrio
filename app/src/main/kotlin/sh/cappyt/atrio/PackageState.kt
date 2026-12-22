package sh.cappyt.atrio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.PatternMatcher
import androidx.core.content.ContextCompat

/** The entry of [name], also while the app is disabled. Null when it is not installed for this user. */
internal fun packageInfo(packages: PackageManager, name: String): ApplicationInfo? = try {
    val flags = PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong())
    packages.getApplicationInfo(name, flags).takeIf { it.flags and ApplicationInfo.FLAG_INSTALLED != 0 }
} catch (_: PackageManager.NameNotFoundException) {
    null
}

/** Calls [onChange] at each change of the package [name], for the life of the process. */
internal fun followPackage(context: Context, name: String, onChange: () -> Unit) {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onChange()
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_CHANGED)
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addDataScheme("package")
        addDataSchemeSpecificPart(name, PatternMatcher.PATTERN_LITERAL)
    }
    ContextCompat.registerReceiver(context.applicationContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
}
