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

    /** Drops the entries of apps that are not in [installed]. */
    fun removeGone(installed: Set<String>): HubState = copy(
        pinned = pinned.filter { it in installed },
        hidden = hidden.filterTo(linkedSetOf()) { it in installed },
        opened = opened.filterKeys { it in installed },
    )

    /**
     * Moves an entry whose component is gone to the only launch activity of its package.
     * An entry whose package has no or several launch activities stays as it is.
     */
    fun renameLaunch(installed: Set<String>): HubState {
        val byPackage = installed.groupBy { it.substringBefore('/') }
        fun target(component: String): String {
            if (component in installed) return component
            return byPackage[component.substringBefore('/')]?.singleOrNull() ?: component
        }
        val renamedOpened = linkedMapOf<String, Long>()
        for ((component, at) in opened) {
            val key = target(component)
            renamedOpened[key] = maxOf(at, renamedOpened[key] ?: at)
        }
        return copy(
            pinned = pinned.map(::target).distinct(),
            hidden = hidden.mapTo(linkedSetOf(), ::target),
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
