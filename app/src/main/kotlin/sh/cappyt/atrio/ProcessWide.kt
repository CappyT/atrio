package sh.cappyt.atrio

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import sh.cappyt.atrio.commands.CommandTiles
import sh.cappyt.atrio.root.RootFolders
import sh.cappyt.atrio.root.RootShell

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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var tiles: CommandTiles? = null

    /** The store and the runner of the Command Tiles. The first call builds them with [context]. */
    fun commandTiles(context: Context): CommandTiles = tiles ?: synchronized(this) {
        tiles ?: CommandTiles.open(context, scope, commandRoot::runScript).also { tiles = it }
    }

    val homeSetupAtStart = Once()
}
