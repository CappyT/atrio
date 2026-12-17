package sh.cappyt.atrio.icons

import java.util.concurrent.ConcurrentHashMap

/** The sources of the `app-icons` spec, in the order that the resolver tries them. */
enum class IconSource { Owner, Monochrome, Pack, Silhouette }

/**
 * Masks in memory, by component and source. A missing mask is not cached. A compute that began before a [clear]
 * does not write its mask: it may come from a pack that no longer applies.
 */
class IconCache {
    private val masks = ConcurrentHashMap<Pair<String, IconSource>, ByteArray>()
    private val lock = Any()
    private var clears = 0

    fun getOrPut(component: String, source: IconSource, compute: () -> ByteArray?): ByteArray? {
        val key = component to source
        masks[key]?.let { return it }
        val began = synchronized(lock) { clears }
        val mask = compute() ?: return null
        synchronized(lock) { if (clears == began) masks[key] = mask }
        return mask
    }

    fun clear() = synchronized(lock) {
        clears++
        masks.clear()
    }
}
