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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import sh.cappyt.atrio.store.HubStore

class Apps(
    context: Context,
    private val store: HubStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : AutoCloseable {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val packageManager = context.packageManager
    private val ownPackage = context.packageName
    private val user = Process.myUserHandle()
    private val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    private val lock = Any()
    private val installed = MutableStateFlow<List<AppEntry>>(emptyList())
    private val lists: Flow<AppLists> = combine(installed, store.state, ::joinLevels)

    val pinned: Flow<List<AppEntry>> = field { it.pinned }
    val library: Flow<List<AppEntry>> = field { it.library }
    val hidden: Flow<List<AppEntry>> = field { it.hidden }

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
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

    fun refresh() {
        synchronized(lock) {
            val launchable = packageManager.queryIntentActivities(launcherIntent, 0)
                .mapTo(hashSetOf()) { it.activityInfo.packageName + "/" + it.activityInfo.name }
            val apps = launcherApps.getActivityList(null, user)
                .map { AppEntry(it.componentName.packageName + "/" + it.componentName.className, it.label.toString()) }
                .filter { it.component in launchable && it.packageName != ownPackage }
            installed.value = apps
            store.update { cleanStore(it, apps) }
        }
    }

    private fun <T> field(select: (AppLists) -> T): Flow<T> = lists.map(select).distinctUntilChanged()
}
