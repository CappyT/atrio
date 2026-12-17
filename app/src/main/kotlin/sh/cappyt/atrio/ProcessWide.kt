package sh.cappyt.atrio

import java.util.concurrent.atomic.AtomicBoolean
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
    val root: RootShell by lazy { RootShell() }

    val homeSetupAtStart = Once()
}
