package sh.cappyt.atrio.store

import android.content.SharedPreferences
import java.lang.reflect.Proxy

/** An in-memory `SharedPreferences` that supports `all` and the editor calls that [HubStore] makes. */
class FakePreferences(val values: MutableMap<String, Any?> = mutableMapOf()) {
    val prefs: SharedPreferences = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(SharedPreferences::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getAll" -> synchronized(values) { HashMap(values) }
            "edit" -> editor()
            else -> error("unexpected call ${method.name}")
        }
    } as SharedPreferences

    private fun editor(): SharedPreferences.Editor {
        val pending = mutableListOf<(MutableMap<String, Any?>) -> Unit>()
        lateinit var self: SharedPreferences.Editor
        self = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
        ) { _, method, args ->
            when (method.name) {
                "clear" -> pending += { it.clear() }
                "apply", "commit" -> synchronized(values) { pending.forEach { it(values) } }
                else -> pending += { it[args[0] as String] = args[1] }
            }
            if (method.name == "commit") true else if (method.returnType == Void.TYPE) null else self
        } as SharedPreferences.Editor
        return self
    }
}
