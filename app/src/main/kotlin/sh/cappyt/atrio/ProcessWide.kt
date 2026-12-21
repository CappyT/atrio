package sh.cappyt.atrio

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import sh.cappyt.atrio.commands.CommandTiles
import sh.cappyt.atrio.root.RootFolders
import sh.cappyt.atrio.root.RootShell
import sh.cappyt.atrio.store.HubStore

/** An action that runs for the first caller only. */
class Once {
    private val claimed = AtomicBoolean(false)

    fun claim(): Boolean = claimed.compareAndSet(false, true)
}

/**
 * What lives as long as the process, while an activity instance does not: a recreation builds a new [Hub] but sends
 * no second command to the Root Helper and runs the home role steps at start no second time.
 */
internal object ProcessWide {
    /** The client of the Device Functions, the home role steps and the start of a vendor screen. */
    val root: RootShell by lazy { RootShell(folder = RootFolders.Functions) }

    /** The client of the Command Tiles. It has its own slot, so a tile that runs never delays a Device Function. */
    val commandRoot: RootShell by lazy { RootShell(folder = RootFolders.Commands) }

    /** The client of the readings of the bar. A call that hangs holds only its own slot. */
    val readRoot: RootShell by lazy { RootShell(folder = RootFolders.Readings) }

    /** True while the Overlay service is connected. The settings show it. */
    val overlayConnected = MutableStateFlow(false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var store: HubStore? = null

    /** The one store of the process. The Hub and the service read and write it. The first call opens it with [context]. */
    fun store(context: Context): HubStore = store ?: synchronized(this) {
        store ?: HubStore.open(context).also { store = it }
    }

    @Volatile
    private var tiles: CommandTiles? = null

    /** The store and the runner of the Command Tiles. The first call builds them with [context]. */
    fun commandTiles(context: Context): CommandTiles = tiles ?: synchronized(this) {
        tiles ?: CommandTiles.open(context, scope, commandRoot::runScript).also { tiles = it }
    }

    val homeSetupAtStart = Once()
}
