package sh.cappyt.atrio

import sh.cappyt.atrio.backdrop.BACKDROP_LANDSCAPE
import sh.cappyt.atrio.backdrop.BACKDROP_WALLPAPER
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.schemes.SchemeJson
import sh.cappyt.atrio.store.HubState

/**
 * The state after the setting `key=value` of the debug option `atrio.set`, or null when the key is unknown or
 * the value does not fit it. `pinned` and `hidden` take launch components with commas between them: a component with
 * no slash is ignored. `home_protection=null` returns the field to its default.
 * `profile:<package>=<codec text>` stores a valid profile, `profile:<package>=null` removes it, and `profile_state=null` clears the state.
 * `scheme:<package>=<json>` stores a Touch Scheme, and `scheme:<package>=null` removes it.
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
        "readings_over_apps" -> value.toBooleanStrictOrNull()?.let { copy(readingsOverApps = it) }
        "home_protection" ->
            if (value == "null") copy(homeProtection = null) else value.toBooleanStrictOrNull()?.let { copy(homeProtection = it) }
        "overlay_setup_done" -> value.toBooleanStrictOrNull()?.let { copy(overlaySetupDone = it) }
        "pinned" -> components(value)?.let { copy(pinned = it, hidden = hidden - it.toSet()) }
        "hidden" -> components(value)?.toSet()?.let { copy(hidden = it, pinned = pinned - it) }
        "profile_state" -> if (value == "null") copy(profileState = null) else null
        else -> profileSetting(key, value) ?: schemeSetting(key, value)
    }
}

private fun HubState.profileSetting(key: String, value: String): HubState? {
    val name = key.removePrefix("profile:")
    if (name == key || name.isEmpty()) return null
    if (value == "null") return copy(profiles = profiles - name)
    val profile = ProfileCodec.profile(value) ?: return null
    return copy(profiles = profiles + (name to ProfileCodec.text(profile)))
}

private fun HubState.schemeSetting(key: String, value: String): HubState? {
    val name = key.removePrefix("scheme:")
    if (name == key || name.isEmpty()) return null
    if (value == "null") return copy(schemes = schemes - name)
    val scheme = SchemeJson.scheme(value) ?: return null
    return copy(schemes = schemes + (name to SchemeJson.text(scheme)))
}

/** The components of a list, or null when the list names some and none of them has a slash. */
private fun components(value: String): List<String>? {
    val parts = value.split(',').map(String::trim).filter(String::isNotEmpty)
    val valid = parts.filter { '/' in it }
    return if (parts.isNotEmpty() && valid.isEmpty()) null else valid.map(::fullComponent).distinct()
}

/** `adb` prints a class of the app's own package in the short form `pkg/.Cls`: the store holds `pkg/pkg.Cls`. */
private fun fullComponent(component: String): String {
    val (pkg, cls) = component.split('/', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    return if (cls.startsWith(".")) "$pkg/$pkg$cls" else component
}
