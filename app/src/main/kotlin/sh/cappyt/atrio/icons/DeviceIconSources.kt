package sh.cappyt.atrio.icons

import android.content.Context
import android.content.pm.PackageManager
import java.util.concurrent.ConcurrentHashMap

/** The sources of the app on the device. [owner] must call the resolver's `invalidate` on change. */
class DeviceIconSources(context: Context, private val owner: OwnerImages) : IconSources {
    private val packageManager = context.packageManager

    private class PackFilter(val updated: Long, val drawables: Map<String, String>)

    private val filters = ConcurrentHashMap<String, PackFilter>()

    override fun owner(component: String) = owner.mask(component)

    override fun monochrome(component: String) = monochromeMask(packageManager, component)

    override fun silhouette(component: String) = silhouetteMask(packageManager, component)

    override fun packInstalled(packageName: String) = updated(packageName) != null

    override fun pack(packageName: String, component: String): ByteArray? {
        val updated = updated(packageName) ?: return null
        val resources = packageManager.getResourcesForApplication(packageName)
        var filter = filters[packageName]
        if (filter == null || filter.updated != updated) {
            filter = PackFilter(updated, loadAppFilter(resources, packageName) ?: return null)
            filters[packageName] = filter
        }
        val name = filter.drawables[normalizeComponent(component) ?: return null] ?: return null
        val id = resources.getIdentifier(name, "drawable", packageName)
        if (id == 0) return null
        return silhouetteMask(resources.getDrawable(id, null))
    }

    private fun updated(packageName: String): Long? = try {
        packageManager.getPackageInfo(packageName, 0).lastUpdateTime
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
