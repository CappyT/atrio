package sh.cappyt.atrio.store

data class HubState(
    val pinned: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val backdrop: String = "landscape",
    val iconPack: String = "",
    val sounds: Boolean = true,
    val haptics: Boolean = true,
    val opened: Map<String, Long> = emptyMap(),
    val setupDone: Boolean = false,
    val readingsOverApps: Boolean = false,
    /** Null until the service reads the vendor key for the first time. */
    val homeProtection: Boolean? = null,
    val overlaySetupDone: Boolean = false,
    /** Profile texts of `ProfileCodec` by package name. */
    val profiles: Map<String, String> = emptyMap(),
    /** State text of `ProfileCodec`, or null when no profile is applied. */
    val profileState: String? = null,
    /** Scheme texts of `SchemeJson` by package name. */
    val schemes: Map<String, String> = emptyMap(),
) {
    fun pin(component: String): HubState =
        if (component in pinned) this
        else copy(pinned = pinned + component, hidden = hidden - component)

    fun unpin(component: String): HubState = copy(pinned = pinned - component)

    fun hide(component: String): HubState =
        copy(pinned = pinned - component, hidden = hidden + component)

    fun unhide(component: String): HubState = copy(hidden = hidden - component)

    fun moveLeft(component: String): HubState = move(component, -1)

    fun moveRight(component: String): HubState = move(component, 1)

    fun opened(component: String, atMillis: Long): HubState =
        copy(opened = opened + (component to atMillis))

    /** Drops the entries of the apps of [packageName]. The system reported that the package was removed. */
    fun removePackage(packageName: String): HubState {
        fun mine(component: String) = component.substringBefore('/') == packageName
        return copy(
            pinned = pinned.filterNot(::mine),
            hidden = hidden.filterNotTo(linkedSetOf(), ::mine),
            opened = opened.filterKeys { !mine(it) },
        )
    }

    /**
     * For each stored component that is not in [installed]: the only launch activity of its package, when the
     * package is in [installed] and has exactly one. A component whose package has no or several launch
     * activities is not in the result.
     */
    fun launchRenames(installed: Set<String>): Map<String, String> {
        val byPackage = installed.groupBy { it.substringBefore('/') }
        return (pinned + hidden + opened.keys).distinct().mapNotNull { component ->
            if (component in installed) return@mapNotNull null
            byPackage[component.substringBefore('/')]?.singleOrNull()?.let { component to it }
        }.toMap()
    }

    /**
     * Moves each entry whose component is gone to the only launch activity of its package. When that activity
     * already has a level, the moved entry wins: an app has one level.
     */
    fun renameLaunch(installed: Set<String>): HubState {
        val renames = launchRenames(installed)
        fun target(component: String) = renames[component] ?: component
        val movedPinned = pinned.mapNotNullTo(hashSetOf(), renames::get)
        val movedHidden = hidden.mapNotNullTo(hashSetOf(), renames::get) - movedPinned
        val renamedOpened = linkedMapOf<String, Long>()
        for ((component, at) in opened) {
            val key = target(component)
            renamedOpened[key] = maxOf(at, renamedOpened[key] ?: at)
        }
        return copy(
            pinned = pinned.map(::target).distinct().filter { it !in movedHidden },
            hidden = hidden.map(::target).filterTo(linkedSetOf()) { it !in movedPinned },
            opened = renamedOpened,
        )
    }

    private fun move(component: String, delta: Int): HubState {
        val from = pinned.indexOf(component)
        val to = from + delta
        if (from < 0 || to !in pinned.indices) return this
        val moved = pinned.toMutableList()
        moved[from] = moved[to]
        moved[to] = component
        return copy(pinned = moved)
    }
}
