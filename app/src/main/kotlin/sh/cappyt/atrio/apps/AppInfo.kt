package sh.cappyt.atrio.apps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** The package of [component], which is written as `package/class`. */
fun appInfoPackage(component: String): String = component.substringBefore('/')

/** Opens the app details page of the system for the app of [component]. False when the system refuses the start. */
fun startAppInfo(context: Context, component: String): Boolean = try {
    val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", appInfoPackage(component), null))
    context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
