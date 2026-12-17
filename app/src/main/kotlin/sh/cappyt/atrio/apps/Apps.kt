package sh.cappyt.atrio.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import sh.cappyt.atrio.store.HubStore

/**
 * The apps that the system can launch, with their levels from [store].
 *
 * [onRenamed] gets each launch activity that an update renamed, and [onRemoved] the components that a removed
 * package had in the last app list. Both run on the thread of the callback or of the caller of [refresh].
 */
class Apps(
    context: Context,
    private val store: HubStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onRenamed: (from: String, to: String) -> Unit = { _, _ -> },
    private val onRemoved: (components: List<String>) -> Unit = {},
) : AutoCloseable {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val packageManager = context.packageManager
    private val ownPackage = context.packageName
    private val user = Process.myUserHandle()
    private val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    private val lock = Any()
    private val installed = MutableStateFlow<List<AppEntry>>(emptyList())
    private val changes = MutableStateFlow(0)
    private val lists: Flow<AppLists> = combine(installed, store.state) { apps, state -> joinLevels(apps, state) }

    /** Grows by one at each change of the app list. */
    val revision: StateFlow<Int> = changes

    val pinned: Flow<List<AppEntry>> = field { it.pinned }
    val library: Flow<List<AppEntry>> = field { it.library }
    val hidden: Flow<List<AppEntry>> = field { it.hidden }

    private val callback = object : LauncherApps.Callback() {
        // Only this callback deletes entries: an update comes as a change, and an app on a storage that is not
        // ready comes as unavailable. Both return.
        override fun onPackageRemoved(packageName: String, user: UserHandle) = removePackage(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    init {
        refresh()
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
    }

    /** Starts the app and writes its `opened` time. Returns false when the system refuses the start. */
    fun start(component: String): Boolean {
        val name = ComponentName(component.substringBefore('/'), component.substringAfter('/'))
        try {
            launcherApps.startMainActivity(name, user, null, null)
        } catch (_: SecurityException) {
            return false
        } catch (_: ActivityNotFoundException) {
            return false
        }
        store.update { it.opened(component, clock()) }
        return true
    }

    override fun close() = launcherApps.unregisterCallback(callback)

    /** True when the last app list holds [component]. */
    fun isListed(component: String): Boolean = installed.value.any { it.component == component }

    fun refresh() {
        val renamed = synchronized(lock) {
            val launchable = packageManager.queryIntentActivities(launcherIntent, 0)
                .mapTo(hashSetOf()) { it.activityInfo.packageName + "/" + it.activityInfo.name }
            val apps = launcherApps.getActivityList(null, user)
                .map { AppEntry(it.componentName.packageName + "/" + it.componentName.className, it.label.toString()) }
                .filter { it.component in launchable && it.packageName != ownPackage }
            val renames = listRenames(installed.value, apps).toMutableMap()
            if (apps != installed.value) {
                installed.value = apps
                changes.value++
            }
            val components = apps.mapTo(hashSetOf()) { it.component }
            store.update { renames += it.launchRenames(components); cleanStore(it, apps) }
            renames
        }
        renamed.forEach { (from, to) -> onRenamed(from, to) }
    }

    private fun removePackage(packageName: String) {
        val components = synchronized(lock) {
            installed.value.filter { it.packageName == packageName }.map { it.component }
        }
        store.update { it.removePackage(packageName) }
        refresh()
        onRemoved(components)
    }

    private fun <T> field(select: (AppLists) -> T): Flow<T> = lists.map(select).distinctUntilChanged()
}
