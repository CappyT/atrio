package sh.cappyt.atrio.icons

/** One lookup per source. A source gives null when it has no mask for the app, and may throw when it fails. */
interface IconSources {
    fun owner(component: String): ByteArray?
    fun monochrome(component: String): ByteArray?
    fun pack(packageName: String, component: String): ByteArray?
    fun silhouette(component: String): ByteArray?
    fun packInstalled(packageName: String): Boolean
}

class ResolvedIcon(val mask: ByteArray, val source: IconSource)

/** Gives the mask of an app from the first source that has one, in the order of [IconSource]. */
class IconResolver(private val sources: IconSources, private val cache: IconCache = IconCache()) {
    private val lock = Any()
    private var cachedPack: String? = null

    /** The selected pack while it is installed, else null. */
    fun activePack(selectedPack: String?): String? =
        selectedPack?.takeIf { it.isNotEmpty() && sources.packInstalled(it) }

    /** [selectedPack] is the `icon_pack` setting. The cache is cleared when the pack that applies changes. */
    fun resolve(component: String, selectedPack: String?): ResolvedIcon? {
        val pack = activePack(selectedPack)
        synchronized(lock) {
            if (pack != cachedPack) {
                cache.clear()
                cachedPack = pack
            }
        }
        return attempt(component, IconSource.Owner) { sources.owner(component) }
            ?: attempt(component, IconSource.Monochrome) { sources.monochrome(component) }
            ?: pack?.let { attempt(component, IconSource.Pack) { sources.pack(it, component) } }
            ?: attempt(component, IconSource.Silhouette) { sources.silhouette(component) }
    }

    /** Clears the cache. Call it when an owner image changes. */
    fun invalidate() = cache.clear()

    private fun attempt(component: String, source: IconSource, compute: () -> ByteArray?): ResolvedIcon? {
        val mask = try {
            cache.getOrPut(component, source, compute)
        } catch (_: Exception) {
            null
        }
        return mask?.let { ResolvedIcon(it, source) }
    }
}
