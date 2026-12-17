package sh.cappyt.atrio.setup

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.util.Log
import sh.cappyt.atrio.BuildConfig
import sh.cappyt.atrio.root.RootShell
import sh.cappyt.atrio.store.HubStore

private const val TAG = "AtrioSetup"

fun homeSetup(context: Context, store: HubStore, shell: RootShell): HomeSetup<Intent> {
    val roles = context.getSystemService(RoleManager::class.java)
    return HomeSetup(
        roleHeld = { roles.isRoleHeld(RoleManager.ROLE_HOME) },
        runRoot = shell::run,
        setupDone = { store.state.value.setupDone },
        markSetupDone = { store.update { it.copy(setupDone = true) } },
        dialogRequest = { roles.createRequestRoleIntent(RoleManager.ROLE_HOME) },
        log = { if (BuildConfig.DEBUG) Log.d(TAG, it) },
    )
}
