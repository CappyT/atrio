package sh.cappyt.atrio.apps

import sh.cappyt.atrio.store.HubState

/** A launchable app. [component] is `package/class`, the key that the store uses. */
data class AppEntry(val component: String, val label: String) {
    val packageName: String get() = component.substringBefore('/')
}

data class AppLists(
    val pinned: List<AppEntry> = emptyList(),
    val library: List<AppEntry> = emptyList(),
    val hidden: List<AppEntry> = emptyList(),
)

private val byLabel = compareBy<AppEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
    .thenBy { it.component }

/**
 * Pinned Apps keep the stored order. Library and Hidden Apps sort by label.
 * An app that is both pinned and hidden counts as pinned. A stored component with no app is ignored.
 */
fun joinLevels(apps: List<AppEntry>, state: HubState): AppLists {
    val byComponent = apps.associateBy { it.component }
    val pinned = state.pinned.mapNotNull(byComponent::get)
    val pinnedKeys = pinned.mapTo(hashSetOf()) { it.component }
    val (hidden, library) = apps.filter { it.component !in pinnedKeys }
        .partition { it.component in state.hidden }
    return AppLists(pinned, library.sortedWith(byLabel), hidden.sortedWith(byLabel))
}

/** Runs the store cleanup in the order that [HubState.renameLaunch] needs. */
fun cleanStore(state: HubState, apps: List<AppEntry>): HubState {
    val installed = apps.mapTo(hashSetOf()) { it.component }
    return state.renameLaunch(installed).removeGone(installed)
}
