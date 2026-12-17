package sh.cappyt.atrio.apps

import java.text.Collator
import java.util.Locale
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

/**
 * The order of the lists: by label with the collation of [locale], so a name with an accent sits at its letter.
 * The case of a letter does not count, and equal labels go by component. A [Collator] is not thread safe, so each
 * order has its own.
 */
fun labelOrder(locale: Locale = Locale.getDefault()): Comparator<AppEntry> {
    val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
    return compareBy<AppEntry, String>(collator) { it.label }.thenBy { it.component }
}

/**
 * Pinned Apps keep the stored order. Library and Hidden Apps sort by label.
 * An app that is both pinned and hidden counts as pinned. A stored component with no app is ignored.
 */
fun joinLevels(apps: List<AppEntry>, state: HubState, locale: Locale = Locale.getDefault()): AppLists {
    val byComponent = apps.associateBy { it.component }
    val pinned = state.pinned.mapNotNull(byComponent::get)
    val pinnedKeys = pinned.mapTo(hashSetOf()) { it.component }
    val (hidden, library) = apps.filter { it.component !in pinnedKeys }
        .partition { it.component in state.hidden }
    val order = labelOrder(locale)
    return AppLists(pinned, library.sortedWith(order), hidden.sortedWith(order))
}

/**
 * The store after the app list [apps]: an entry of a renamed launch activity moves. An entry of an app that is
 * missing stays: only a removed package ([HubState.removePackage]) deletes entries.
 */
fun cleanStore(state: HubState, apps: List<AppEntry>): HubState =
    state.renameLaunch(apps.mapTo(hashSetOf()) { it.component })

/**
 * The launch activities that changed from [before] to [after] for a package that has exactly one in each list.
 * A Library app has no entry in the store, so its rename shows only here.
 */
fun listRenames(before: List<AppEntry>, after: List<AppEntry>): Map<String, String> {
    val old = before.groupBy { it.packageName }.mapValues { it.value.singleOrNull()?.component }
    val new = after.groupBy { it.packageName }.mapValues { it.value.singleOrNull()?.component }
    return buildMap {
        for ((packageName, from) in old) {
            val to = new[packageName]
            if (from != null && to != null && from != to) put(from, to)
        }
    }
}
