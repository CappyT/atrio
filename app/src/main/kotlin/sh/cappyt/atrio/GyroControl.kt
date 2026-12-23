package sh.cappyt.atrio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.devicepage.GyroAccess
import sh.cappyt.atrio.driver.GyroConfig

/**
 * The gyroscope rows of the Device Page. The Controller Driver stores the config, so [read] and [write] go to it, on
 * [scope]. A new value replaces one that waits. [failed] says that a write did not arrive.
 */
class GyroControl(
    private val read: () -> GyroConfig?,
    private val write: (GyroConfig) -> Boolean,
    private val scope: CoroutineScope,
    private val failed: () -> Unit,
) : GyroAccess {
    private val current = MutableStateFlow<GyroConfig?>(null)
    private val writes = Channel<GyroConfig>(Channel.CONFLATED)

    override val state: StateFlow<GyroConfig?> = current

    init {
        scope.launch {
            for (config in writes) {
                if (write(config)) continue
                failed()
                // A newer value can wait in the queue.
                current.compareAndSet(config, read())
            }
        }
    }

    override fun refresh() {
        scope.launch {
            val before = current.value
            // A change of the owner that came during the read is newer.
            current.compareAndSet(before, read())
        }
    }

    /** The driver turns the stick the wrong way with some values that it can hold, so each write is a safe one. */
    override fun set(config: GyroConfig) {
        val safe = config.safe()
        current.value = safe
        writes.trySend(safe)
    }
}
