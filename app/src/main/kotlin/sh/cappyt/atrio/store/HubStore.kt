package sh.cappyt.atrio.store

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class HubStore(private val prefs: SharedPreferences) {
    private val lock = Any()
    private val current = MutableStateFlow(read(prefs))

    val state: StateFlow<HubState> = current
    val pinned: Flow<List<String>> = field { it.pinned }
    val hidden: Flow<Set<String>> = field { it.hidden }
    val backdrop: Flow<String> = field { it.backdrop }
    val iconPack: Flow<String> = field { it.iconPack }
    val sounds: Flow<Boolean> = field { it.sounds }
    val haptics: Flow<Boolean> = field { it.haptics }
    val opened: Flow<Map<String, Long>> = field { it.opened }
    val setupDone: Flow<Boolean> = field { it.setupDone }

    fun update(transform: (HubState) -> HubState) {
        synchronized(lock) {
            val next = transform(current.value)
            if (next == current.value) return
            write(prefs, next).apply()
            current.value = next
        }
    }

    /** Like [update], but returns after the write is on disk. */
    fun updateNow(transform: (HubState) -> HubState) {
        synchronized(lock) {
            val next = transform(current.value)
            if (next == current.value) return
            write(prefs, next).commit()
            current.value = next
        }
    }

    private fun <T> field(select: (HubState) -> T): Flow<T> = current.map(select).distinctUntilChanged()

    companion object {
        fun open(context: Context): HubStore =
            HubStore(context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE))

        private const val FILE = "hub"
        private const val PINNED = "pinned"
        private const val HIDDEN = "hidden"
        private const val BACKDROP = "backdrop"
        private const val ICON_PACK = "icon_pack"
        private const val SOUNDS = "sounds"
        private const val HAPTICS = "haptics"
        private const val SETUP_DONE = "setup_done"
        private const val READINGS_OVER_APPS = "readings_over_apps"
        private const val HOME_PROTECTION = "home_protection"
        private const val OVERLAY_SETUP_DONE = "overlay_setup_done"
        private const val OPENED = "opened:"
        private const val PROFILE = "profile:"
        private const val PROFILE_STATE = "profile_state"
        private const val SCHEME = "scheme:"

        // A value of another type than the key's own counts as absent: a broken file must not stop the home screen.
        private fun read(prefs: SharedPreferences): HubState {
            val stored = prefs.all
            val defaults = HubState()
            fun text(key: String, default: String) = stored[key] as? String ?: default
            fun flag(key: String, default: Boolean) = stored[key] as? Boolean ?: default
            return HubState(
                pinned = text(PINNED, "").lines().filter { it.isNotEmpty() },
                hidden = (stored[HIDDEN] as? Set<*>).orEmpty().filterIsInstanceTo(linkedSetOf<String>()),
                backdrop = text(BACKDROP, defaults.backdrop),
                iconPack = text(ICON_PACK, defaults.iconPack),
                sounds = flag(SOUNDS, defaults.sounds),
                haptics = flag(HAPTICS, defaults.haptics),
                opened = stored.entries
                    .filter { it.key.startsWith(OPENED) && it.value is Long }
                    .associate { it.key.removePrefix(OPENED) to it.value as Long },
                setupDone = flag(SETUP_DONE, defaults.setupDone),
                readingsOverApps = flag(READINGS_OVER_APPS, defaults.readingsOverApps),
                homeProtection = stored[HOME_PROTECTION] as? Boolean,
                overlaySetupDone = flag(OVERLAY_SETUP_DONE, defaults.overlaySetupDone),
                profiles = stored.entries
                    .filter { it.key.startsWith(PROFILE) && it.value is String }
                    .associate { it.key.removePrefix(PROFILE) to it.value as String },
                profileState = stored[PROFILE_STATE] as? String,
                schemes = stored.entries
                    .filter { it.key.startsWith(SCHEME) && it.value is String }
                    .associate { it.key.removePrefix(SCHEME) to it.value as String },
            )
        }

        private fun write(prefs: SharedPreferences, state: HubState): SharedPreferences.Editor {
            val editor = prefs.edit().clear()
            editor.putString(PINNED, state.pinned.joinToString("\n"))
            editor.putStringSet(HIDDEN, state.hidden)
            editor.putString(BACKDROP, state.backdrop)
            editor.putString(ICON_PACK, state.iconPack)
            editor.putBoolean(SOUNDS, state.sounds)
            editor.putBoolean(HAPTICS, state.haptics)
            editor.putBoolean(SETUP_DONE, state.setupDone)
            editor.putBoolean(READINGS_OVER_APPS, state.readingsOverApps)
            state.homeProtection?.let { editor.putBoolean(HOME_PROTECTION, it) }
            editor.putBoolean(OVERLAY_SETUP_DONE, state.overlaySetupDone)
            for ((component, at) in state.opened) editor.putLong(OPENED + component, at)
            for ((name, text) in state.profiles) editor.putString(PROFILE + name, text)
            state.profileState?.let { editor.putString(PROFILE_STATE, it) }
            for ((name, text) in state.schemes) editor.putString(SCHEME + name, text)
            return editor
        }
    }
}
