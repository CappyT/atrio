package sh.cappyt.atrio.commands

import android.content.SharedPreferences
import java.lang.reflect.Proxy

/** A file in memory. The store uses `all`, `edit`, `clear`, `putString`, `putInt` and `apply` only. */
class FakePrefs(initial: Map<String, Any?> = emptyMap()) {
    val values = initial.toMutableMap()

    val prefs: SharedPreferences = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(SharedPreferences::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getAll" -> values.toMap()
            "edit" -> editor()
            else -> error("unexpected call ${method.name}")
        }
    } as SharedPreferences

    private fun editor(): SharedPreferences.Editor {
        val pending = mutableListOf<(MutableMap<String, Any?>) -> Unit>()
        lateinit var editor: SharedPreferences.Editor
        editor = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
        ) { _, method, args ->
            when (method.name) {
                "clear" -> pending += { it.clear() }
                "putString", "putInt" -> pending += { it[args[0] as String] = args[1] }
                "apply" -> pending.forEach { it(values) }
                else -> error("unexpected call ${method.name}")
            }
            editor
        } as SharedPreferences.Editor
        return editor
    }
}
