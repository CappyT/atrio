package sh.cappyt.atrio

import sh.cappyt.atrio.backdrop.BACKDROP_LANDSCAPE
import sh.cappyt.atrio.backdrop.BACKDROP_WALLPAPER
import sh.cappyt.atrio.store.HubState

/**
 * The state after the setting `key=value` of the debug option `atrio.set`, or null when the key is unknown or
 * the value does not fit it. `pinned` and `hidden` take launch components with commas between them.
 */
fun HubState.withSetting(entry: String): HubState? {
    if ('=' !in entry) return null
    val key = entry.substringBefore('=')
    val value = entry.substringAfter('=')
    return when (key) {
        "backdrop" -> if (value == BACKDROP_LANDSCAPE || value == BACKDROP_WALLPAPER) copy(backdrop = value) else null
        "icon_pack" -> copy(iconPack = value)
        "sounds" -> value.toBooleanStrictOrNull()?.let { copy(sounds = it) }
        "haptics" -> value.toBooleanStrictOrNull()?.let { copy(haptics = it) }
        "setup_done" -> value.toBooleanStrictOrNull()?.let { copy(setupDone = it) }
        "pinned" -> components(value).let { copy(pinned = it, hidden = hidden - it.toSet()) }
        "hidden" -> components(value).toSet().let { copy(hidden = it, pinned = pinned - it) }
        else -> null
    }
}

private fun components(value: String): List<String> = value.split(',').filter { it.isNotBlank() }.distinct()
